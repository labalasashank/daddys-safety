import { timingSafeEqual } from "node:crypto";

export const MAX_CO_PARENTS = 1;
export const MAX_CHILD_DEVICES = 3;
export const MIN_PAIRING_TTL_MS = 60_000; // 1 minute
export const MAX_PAIRING_TTL_MS = 10 * 60 * 1000; // 10 minutes
export const CO_PARENT_INVITE_TTL_MS = 7 * 24 * 60 * 60 * 1000; // 7 days

export interface CoParentAcceptValidationInput {
  invitationStatus: string;
  invitationEmail: string;
  callerEmail: string;
  expiresAtEpochMs: number;
  nowEpochMs: number;
  existingCoParentUid: string | null | undefined;
  callerFamilyId: string | null | undefined;
}

export type CoParentValidationResult =
  | { ok: true }
  | {
      ok: false;
      code: "permission-denied" | "failed-precondition" | "deadline-exceeded" | "already-exists";
      message: string;
    };

export function validateCoParentAccept(
  input: CoParentAcceptValidationInput
): CoParentValidationResult {
  if (input.callerFamilyId) {
    return {
      ok: false,
      code: "already-exists",
      message: "Account already belongs to a family.",
    };
  }
  if (input.invitationStatus !== "PENDING") {
    return {
      ok: false,
      code: "failed-precondition",
      message: "This invitation is no longer pending.",
    };
  }
  if (!Number.isFinite(input.expiresAtEpochMs) || input.nowEpochMs >= input.expiresAtEpochMs) {
    return {
      ok: false,
      code: "deadline-exceeded",
      message: "This co-parent invitation has expired.",
    };
  }
  if (
    !input.callerEmail ||
    input.invitationEmail.trim().toLowerCase() !== input.callerEmail.trim().toLowerCase()
  ) {
    return {
      ok: false,
      code: "permission-denied",
      message: "Signed-in email does not match this invitation.",
    };
  }
  if (input.existingCoParentUid) {
    return {
      ok: false,
      code: "failed-precondition",
      message: `Family already has an authorized co-parent (max ${MAX_CO_PARENTS}).`,
    };
  }
  return { ok: true };
}

export function validateCoParentAuthorize(
  invitationStatus: string,
  acceptedByUid: string | null | undefined,
  existingCoParentUid: string | null | undefined,
  candidateFamilyId: string | null | undefined
): CoParentValidationResult {
  if (invitationStatus !== "AWAITING_AUTHORIZATION" || !acceptedByUid) {
    return {
      ok: false,
      code: "failed-precondition",
      message: "Invitation must be accepted by the co-parent before authorization.",
    };
  }
  if (existingCoParentUid) {
    return {
      ok: false,
      code: "failed-precondition",
      message: `Family already has an authorized co-parent (max ${MAX_CO_PARENTS}).`,
    };
  }
  if (candidateFamilyId) {
    return {
      ok: false,
      code: "already-exists",
      message: "Candidate user already belongs to a family.",
    };
  }
  return { ok: true };
}

const DOC_ID_REGEX = /^[A-Za-z0-9_-]{1,128}$/;
const SHA256_HEX_REGEX = /^[a-f0-9]{64}$/;
const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function isValidDocId(value: unknown): value is string {
  return typeof value === "string" && DOC_ID_REGEX.test(value);
}

export function isValidSha256Hex(value: unknown): value is string {
  return typeof value === "string" && SHA256_HEX_REGEX.test(value);
}

export function isValidEmail(value: unknown): value is string {
  return typeof value === "string" && value.length <= 254 && EMAIL_REGEX.test(value);
}

/**
 * Normalizes and clamps pairing TTL strictly; rejects NaN/Infinity/non-numbers
 * so malformed input can never produce a non-expiring pairing QR token.
 */
export function resolvePairingTtlMs(rawTtl: unknown): number {
  if (rawTtl === undefined || rawTtl === null || rawTtl === "") {
    return MAX_PAIRING_TTL_MS;
  }
  const parsed = typeof rawTtl === "number" ? rawTtl : Number(rawTtl);
  if (!Number.isFinite(parsed)) {
    return MAX_PAIRING_TTL_MS;
  }
  return Math.min(Math.max(Math.floor(parsed), MIN_PAIRING_TTL_MS), MAX_PAIRING_TTL_MS);
}

/**
 * Constant-time comparison of two lowercase SHA-256 hex strings.
 */
export function timingSafeSha256Equals(expectedHex: string, providedHex: string): boolean {
  if (!isValidSha256Hex(expectedHex) || !isValidSha256Hex(providedHex)) {
    return false;
  }
  const a = Buffer.from(expectedHex, "hex");
  const b = Buffer.from(providedHex, "hex");
  if (a.length !== b.length) {
    return false;
  }
  return timingSafeEqual(a, b);
}

export function sanitizeBoundedText(raw: unknown, maxLength: number, fallback = ""): string {
  if (typeof raw !== "string") {
    return fallback;
  }
  const cleaned = raw.replace(/[\u0000-\u001F\u007F]/g, "").trim();
  if (!cleaned) {
    return fallback;
  }
  return cleaned.slice(0, maxLength);
}

export function sanitizeApiLevel(raw: unknown): number {
  const num = Number(raw);
  if (!Number.isInteger(num) || num < 21 || num > 40) {
    return 0;
  }
  return num;
}

export interface PairingValidationInput {
  sessionFamilyId: string;
  requestFamilyId: string;
  consumedAtEpochMs: number | null | undefined;
  expiresAtEpochMs: number;
  expectedTokenHash: string;
  providedTokenHash: string;
  activeChildDeviceCount: number;
  nowEpochMs: number;
}

export type PairingValidationResult =
  | { ok: true }
  | {
      ok: false;
      code: "permission-denied" | "failed-precondition" | "deadline-exceeded";
      message: string;
    };

export function validatePairingConsumption(input: PairingValidationInput): PairingValidationResult {
  if (input.sessionFamilyId !== input.requestFamilyId) {
    return {
      ok: false,
      code: "permission-denied",
      message: "Session does not belong to this family.",
    };
  }
  if (input.consumedAtEpochMs !== null && input.consumedAtEpochMs !== undefined) {
    return {
      ok: false,
      code: "failed-precondition",
      message: "Pairing QR code has already been used.",
    };
  }
  if (!Number.isFinite(input.expiresAtEpochMs) || input.nowEpochMs >= input.expiresAtEpochMs) {
    return {
      ok: false,
      code: "deadline-exceeded",
      message: "Pairing QR code has expired.",
    };
  }
  if (!timingSafeSha256Equals(input.expectedTokenHash, input.providedTokenHash)) {
    return {
      ok: false,
      code: "permission-denied",
      message: "Invalid pairing token.",
    };
  }
  if (input.activeChildDeviceCount >= MAX_CHILD_DEVICES) {
    return {
      ok: false,
      code: "failed-precondition",
      message: `Family already has the maximum of ${MAX_CHILD_DEVICES} child devices.`,
    };
  }
  return { ok: true };
}
