import { describe, it } from "node:test";
import assert from "node:assert/strict";
import {
  FIREBASE_ISSUER,
  FIREBASE_PROJECT_ID,
  MAX_PAIRING_TTL_SECONDS,
  MIN_PAIRING_TTL_SECONDS,
  detectGeofenceTransition,
  extractBearerToken,
  geofenceDistanceMeters,
  isValidDateKey,
  isValidEmail,
  isValidPackageName,
  isValidSha256Hex,
  isValidUuid,
  mapRpcErrorToHttpStatus,
  resolvePairingTtlSeconds,
  sanitizeApiLevel,
  sanitizeBatteryPercent,
  sanitizeBoundedText,
  sanitizeMinuteOfDay,
  timingSafeSha256Equals,
  validateFirebaseClaims,
} from "../functions/_shared/security.ts";

describe("Firebase JWT claims verification (strict project pinning)", () => {
  const nowSec = 1_800_000_000;
  const validPayload = {
    iss: FIREBASE_ISSUER,
    aud: FIREBASE_PROJECT_ID,
    sub: "uid_parent_123",
    email: "Parent@Example.com",
    email_verified: true,
    name: "Daddy",
    exp: nowSec + 3600,
    iat: nowSec - 10,
    firebase: { sign_in_provider: "password" },
  };

  it("accepts a valid daddys-safety Firebase ID token payload", () => {
    const res = validateFirebaseClaims(validPayload, nowSec);
    assert.equal(res.ok, true);
    if (res.ok) {
      assert.equal(res.claims.uid, "uid_parent_123");
      assert.equal(res.claims.email, "parent@example.com");
      assert.equal(res.claims.emailVerified, true);
      assert.equal(res.claims.signInProvider, "password");
    }
  });

  it("rejects tokens from another Firebase project (iss/aud spoofing)", () => {
    assert.equal(
      validateFirebaseClaims({ ...validPayload, iss: "https://securetoken.google.com/evil-project" }, nowSec).ok,
      false
    );
    assert.equal(
      validateFirebaseClaims({ ...validPayload, aud: "evil-project" }, nowSec).ok,
      false
    );
  });

  it("rejects expired, future-iat, and empty-sub tokens", () => {
    assert.equal(validateFirebaseClaims({ ...validPayload, exp: nowSec }, nowSec).ok, false);
    assert.equal(validateFirebaseClaims({ ...validPayload, iat: nowSec + 120 }, nowSec).ok, false);
    assert.equal(validateFirebaseClaims({ ...validPayload, sub: "" }, nowSec).ok, false);
  });

  it("extracts Bearer tokens strictly", () => {
    assert.equal(extractBearerToken("Bearer " + "x".repeat(40)), "x".repeat(40));
    assert.equal(extractBearerToken("Basic abc"), null);
    assert.equal(extractBearerToken("Bearer short"), null);
    assert.equal(extractBearerToken(null), null);
  });
});

describe("Pairing, input validation & constant-time hashing", () => {
  it("guards TTL against NaN / Infinity / malformed values", () => {
    assert.equal(resolvePairingTtlSeconds(Number.NaN), MAX_PAIRING_TTL_SECONDS);
    assert.equal(resolvePairingTtlSeconds(Number.POSITIVE_INFINITY), MAX_PAIRING_TTL_SECONDS);
    assert.equal(resolvePairingTtlSeconds("abc"), MAX_PAIRING_TTL_SECONDS);
    assert.equal(resolvePairingTtlSeconds(1_000), MIN_PAIRING_TTL_SECONDS);
    assert.equal(resolvePairingTtlSeconds(9_999_999), MAX_PAIRING_TTL_SECONDS);
    assert.equal(resolvePairingTtlSeconds(300_000), 300);
  });

  it("validates UUIDs, emails, SHA-256 hex, dates, and Android package names", () => {
    assert.equal(isValidUuid("550e8400-e29b-41d4-a716-446655440000"), true);
    assert.equal(isValidUuid("not-a-uuid"), false);
    assert.equal(isValidEmail("user@domain.com"), true);
    assert.equal(isValidEmail("bad@"), false);
    assert.equal(isValidSha256Hex("a".repeat(64)), true);
    assert.equal(isValidSha256Hex("A".repeat(64)), false);
    assert.equal(isValidDateKey("2026-12-23"), true);
    assert.equal(isValidDateKey("23-12-2026"), false);
    assert.equal(isValidPackageName("com.daddyssafety.kids"), true);
    assert.equal(isValidPackageName("bad package!"), false);
  });

  it("compares SHA-256 hex in constant time", () => {
    assert.equal(timingSafeSha256Equals("a".repeat(64), "a".repeat(64)), true);
    assert.equal(timingSafeSha256Equals("a".repeat(64), "b".repeat(64)), false);
    assert.equal(timingSafeSha256Equals("a".repeat(64), "short"), false);
  });

  it("sanitizes text, API levels, battery, and minute-of-day", () => {
    assert.equal(sanitizeBoundedText("  Hi\u0000There  ", 5), "HiThe");
    assert.equal(sanitizeApiLevel(35), 35);
    assert.equal(sanitizeApiLevel(99), 0);
    assert.equal(sanitizeBatteryPercent(85), 85);
    assert.equal(sanitizeBatteryPercent(150), null);
    assert.equal(sanitizeMinuteOfDay(1439), 1439);
    assert.equal(sanitizeMinuteOfDay(1440), null);
  });

  it("maps PostgreSQL RPC error codes to proper HTTP statuses", () => {
    assert.equal(mapRpcErrorToHttpStatus("FORBIDDEN_PRIMARY_PARENT_ONLY"), 403);
    assert.equal(mapRpcErrorToHttpStatus("PAIRING_SESSION_NOT_FOUND"), 404);
    assert.equal(mapRpcErrorToHttpStatus("PAIRING_TOKEN_EXPIRED"), 410);
    assert.equal(mapRpcErrorToHttpStatus("MAX_CHILD_DEVICES_REACHED"), 409);
    assert.equal(mapRpcErrorToHttpStatus("PAIRING_TOKEN_ALREADY_USED"), 409);
  });

  it("computes geofence distance and ENTER/EXIT transitions accurately", () => {
    const centerLat = 17.385;
    const centerLon = 78.4867;
    assert.equal(Math.round(geofenceDistanceMeters(centerLat, centerLon, centerLat, centerLon)), 0);
    // ~1.1km north -> outside 200m radius
    assert.equal(detectGeofenceTransition(centerLat + 0.01, centerLon, centerLat, centerLon, centerLat, centerLon, 200), "ENTER");
    assert.equal(detectGeofenceTransition(centerLat, centerLon, centerLat + 0.01, centerLon, centerLat, centerLon, 200), "EXIT");
    assert.equal(detectGeofenceTransition(centerLat, centerLon, centerLat + 0.0005, centerLon, centerLat, centerLon, 200), null);
  });
});
