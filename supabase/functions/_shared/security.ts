// Pure security & validation utilities shared by Supabase Edge Functions (Deno)
// and tested directly via Node.js built-in test runner.

export const FIREBASE_PROJECT_ID = "daddys-safety";
export const FIREBASE_ISSUER = `https://securetoken.google.com/${FIREBASE_PROJECT_ID}`;
export const FIREBASE_JWKS_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";

export const MAX_CO_PARENTS = 1;
export const MAX_CHILD_DEVICES = 3;
export const MIN_PAIRING_TTL_SECONDS = 60;
export const MAX_PAIRING_TTL_SECONDS = 600;

const UUID_REGEX =
  /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const SHA256_HEX_REGEX = /^[a-f0-9]{64}$/;
const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const DATE_KEY_REGEX = /^\d{4}-\d{2}-\d{2}$/;
const PACKAGE_REGEX = /^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z0-9_]+)+$/;

export function isValidUuid(value: unknown): value is string {
  return typeof value === "string" && UUID_REGEX.test(value);
}

export function isValidSha256Hex(value: unknown): value is string {
  return typeof value === "string" && SHA256_HEX_REGEX.test(value);
}

export function isValidEmail(value: unknown): value is string {
  return typeof value === "string" && value.length <= 254 && EMAIL_REGEX.test(value);
}

export function isValidDateKey(value: unknown): value is string {
  return typeof value === "string" && DATE_KEY_REGEX.test(value);
}

export function isValidPackageName(value: unknown): value is string {
  return typeof value === "string" && value.length <= 255 && PACKAGE_REGEX.test(value);
}

/**
 * Clamps pairing TTL (seconds) strictly; rejects NaN / Infinity / malformed input
 * so a client can never create a non-expiring pairing QR token.
 */
export function resolvePairingTtlSeconds(rawTtlMs: unknown): number {
  if (rawTtlMs === undefined || rawTtlMs === null || rawTtlMs === "") {
    return MAX_PAIRING_TTL_SECONDS;
  }
  const ms = typeof rawTtlMs === "number" ? rawTtlMs : Number(rawTtlMs);
  if (!Number.isFinite(ms)) {
    return MAX_PAIRING_TTL_SECONDS;
  }
  const seconds = Math.floor(ms / 1000);
  return Math.min(Math.max(seconds, MIN_PAIRING_TTL_SECONDS), MAX_PAIRING_TTL_SECONDS);
}

/**
 * Constant-time equality comparison for lowercase SHA-256 hex strings
 * (works in both Deno and Node without Node-only imports).
 */
export function timingSafeSha256Equals(expectedHex: string, providedHex: string): boolean {
  if (!isValidSha256Hex(expectedHex) || !isValidSha256Hex(providedHex)) {
    return false;
  }
  let diff = 0;
  for (let i = 0; i < 64; i++) {
    diff |= expectedHex.charCodeAt(i) ^ providedHex.charCodeAt(i);
  }
  return diff === 0;
}

export function sanitizeBoundedText(raw: unknown, maxLength: number, fallback = ""): string {
  if (typeof raw !== "string") {
    return fallback;
  }
  // Strip ASCII control characters while preserving printable text.
  const cleaned = raw.replace(/[\u0000-\u001F\u007F]/g, "").trim();
  if (!cleaned) {
    return fallback;
  }
  return cleaned.slice(0, maxLength);
}

export function sanitizeApiLevel(raw: unknown): number {
  const n = Number(raw);
  if (!Number.isInteger(n) || n < 21 || n > 40) {
    return 0;
  }
  return n;
}

export function sanitizeBatteryPercent(raw: unknown): number | null {
  if (raw === undefined || raw === null || raw === "") {
    return null;
  }
  const n = Number(raw);
  if (!Number.isInteger(n) || n < 0 || n > 100) {
    return null;
  }
  return n;
}

export function sanitizeMinuteOfDay(raw: unknown): number | null {
  if (raw === undefined || raw === null || raw === "") {
    return null;
  }
  const n = Number(raw);
  if (!Number.isInteger(n) || n < 0 || n > 1439) {
    return null;
  }
  return n;
}

export interface VerifiedFirebaseClaims {
  uid: string;
  email: string;
  emailVerified: boolean;
  displayName: string;
  signInProvider: string;
}

/**
 * Validates Firebase ID token claims against the exact configured project.
 * Called AFTER cryptographic RS256 signature verification via Google JWKS.
 */
export function validateFirebaseClaims(
  payload: Record<string, unknown>,
  nowEpochSec: number,
  expectedProjectId = FIREBASE_PROJECT_ID
): { ok: true; claims: VerifiedFirebaseClaims } | { ok: false; reason: string } {
  const expectedIssuer = `https://securetoken.google.com/${expectedProjectId}`;
  const iss = typeof payload.iss === "string" ? payload.iss : "";
  const aud = typeof payload.aud === "string" ? payload.aud : "";
  const sub = typeof payload.sub === "string" ? payload.sub : "";
  const exp = typeof payload.exp === "number" ? payload.exp : Number.NaN;
  const iat = typeof payload.iat === "number" ? payload.iat : Number.NaN;

  if (iss !== expectedIssuer) {
    return { ok: false, reason: "Invalid token issuer." };
  }
  if (aud !== expectedProjectId) {
    return { ok: false, reason: "Invalid token audience." };
  }
  if (!sub || sub.length > 128) {
    return { ok: false, reason: "Invalid token subject." };
  }
  if (!Number.isFinite(exp) || exp <= nowEpochSec) {
    return { ok: false, reason: "Token has expired." };
  }
  if (!Number.isFinite(iat) || iat > nowEpochSec + 60) {
    return { ok: false, reason: "Token issued-at timestamp is invalid." };
  }

  const firebaseBlock =
    payload.firebase && typeof payload.firebase === "object"
      ? (payload.firebase as Record<string, unknown>)
      : {};

  return {
    ok: true,
    claims: {
      uid: sub,
      email: typeof payload.email === "string" ? payload.email.trim().toLowerCase() : "",
      emailVerified: payload.email_verified === true,
      displayName: typeof payload.name === "string" ? payload.name.trim().slice(0, 80) : "",
      signInProvider:
        typeof firebaseBlock.sign_in_provider === "string"
          ? firebaseBlock.sign_in_provider
          : "unknown",
    },
  };
}

export function mapRpcErrorToHttpStatus(errorMessage: string): number {
  const msg = errorMessage.toUpperCase();
  if (msg.includes("FORBIDDEN") || msg.includes("INVALID") || msg.includes("MISMATCH") || msg.includes("REVOKED")) {
    return 403;
  }
  if (msg.includes("NOT_FOUND")) {
    return 404;
  }
  if (msg.includes("EXPIRED")) {
    return 410;
  }
  if (msg.includes("ALREADY") || msg.includes("REACHED") || msg.includes("NOT_PENDING") || msg.includes("NOT_READY") || msg.includes("NOT_CANCELLABLE") || msg.includes("NO_CO_PARENT")) {
    return 409;
  }
  if (msg.includes("SELF_INVITE") || msg.includes("22023")) {
    return 400;
  }
  return 400;
}

export function extractBearerToken(authHeader: string | null): string | null {
  if (!authHeader || !authHeader.startsWith("Bearer ")) {
    return null;
  }
  const token = authHeader.slice(7).trim();
  return token.length > 20 ? token : null;
}

const EARTH_RADIUS_METERS = 6_371_000;

/** Haversine distance in meters between two WGS84 coordinates. */
export function geofenceDistanceMeters(
  lat1: number,
  lon1: number,
  lat2: number,
  lon2: number
): number {
  const toRad = (deg: number) => (deg * Math.PI) / 180;
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
  return 2 * EARTH_RADIUS_METERS * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
}

export function detectGeofenceTransition(
  prevLat: number,
  prevLon: number,
  newLat: number,
  newLon: number,
  centerLat: number,
  centerLon: number,
  radiusMeters: number
): "ENTER" | "EXIT" | null {
  const wasInside = geofenceDistanceMeters(prevLat, prevLon, centerLat, centerLon) <= radiusMeters;
  const isInside = geofenceDistanceMeters(newLat, newLon, centerLat, centerLon) <= radiusMeters;
  if (!wasInside && isInside) return "ENTER";
  if (wasInside && !isInside) return "EXIT";
  return null;
}
