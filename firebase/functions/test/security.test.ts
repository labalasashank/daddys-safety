import { describe, it } from "node:test";
import assert from "node:assert/strict";
import {
  MAX_PAIRING_TTL_MS,
  MIN_PAIRING_TTL_MS,
  isValidDocId,
  isValidEmail,
  isValidSha256Hex,
  resolvePairingTtlMs,
  sanitizeApiLevel,
  sanitizeBoundedText,
  timingSafeSha256Equals,
  validateCoParentAccept,
  validateCoParentAuthorize,
  validatePairingConsumption,
} from "../src/security";

const VALID_HASH_A = "a".repeat(64);
const VALID_HASH_B = "b".repeat(64);

describe("Pairing TTL hardening (regression for NaN non-expiring QR bug)", () => {
  it("falls back to MAX_PAIRING_TTL_MS for NaN, Infinity, or garbage input", () => {
    assert.equal(resolvePairingTtlMs(Number.NaN), MAX_PAIRING_TTL_MS);
    assert.equal(resolvePairingTtlMs("not-a-number"), MAX_PAIRING_TTL_MS);
    assert.equal(resolvePairingTtlMs(Number.POSITIVE_INFINITY), MAX_PAIRING_TTL_MS);
    assert.equal(resolvePairingTtlMs(undefined), MAX_PAIRING_TTL_MS);
  });

  it("clamps valid TTLs to [MIN_PAIRING_TTL_MS, MAX_PAIRING_TTL_MS]", () => {
    assert.equal(resolvePairingTtlMs(1000), MIN_PAIRING_TTL_MS);
    assert.equal(resolvePairingTtlMs(999_999_999), MAX_PAIRING_TTL_MS);
    assert.equal(resolvePairingTtlMs(300_000), 300_000);
  });
});

describe("Input validation & constant-time hashing", () => {
  it("validates Firestore document IDs and blocks path traversal", () => {
    assert.equal(isValidDocId("fam_123-abc"), true);
    assert.equal(isValidDocId("a/b"), false);
    assert.equal(isValidDocId(""), false);
    assert.equal(isValidDocId("a".repeat(129)), false);
  });

  it("validates emails strictly", () => {
    assert.equal(isValidEmail("parent@example.com"), true);
    assert.equal(isValidEmail("not-an-email"), false);
    assert.equal(isValidEmail("@example.com"), false);
  });

  it("validates SHA-256 hashes in constant time", () => {
    assert.equal(isValidSha256Hex(VALID_HASH_A), true);
    assert.equal(isValidSha256Hex(VALID_HASH_A.toUpperCase()), false);
    assert.equal(timingSafeSha256Equals(VALID_HASH_A, VALID_HASH_A), true);
    assert.equal(timingSafeSha256Equals(VALID_HASH_A, VALID_HASH_B), false);
    assert.equal(timingSafeSha256Equals(VALID_HASH_A, "short"), false);
  });

  it("sanitizes bounded strings and API levels", () => {
    assert.equal(sanitizeBoundedText("  Hello\u0000World  ", 5), "Hello");
    assert.equal(sanitizeBoundedText("", 10, "Default"), "Default");
    assert.equal(sanitizeApiLevel(35), 35);
    assert.equal(sanitizeApiLevel(999), 0);
    assert.equal(sanitizeApiLevel(Number.NaN), 0);
  });
});

describe("validatePairingConsumption", () => {
  const base = {
    sessionFamilyId: "fam_1",
    requestFamilyId: "fam_1",
    consumedAtEpochMs: null as number | null,
    expiresAtEpochMs: 10_000,
    expectedTokenHash: VALID_HASH_A,
    providedTokenHash: VALID_HASH_A,
    activeChildDeviceCount: 1,
    nowEpochMs: 5_000,
  };

  it("accepts a valid single-use non-expired pairing token", () => {
    assert.deepEqual(validatePairingConsumption(base), { ok: true });
  });

  it("rejects mismatched family ID", () => {
    const res = validatePairingConsumption({ ...base, requestFamilyId: "fam_other" });
    assert.equal(res.ok, false);
    if (!res.ok) assert.equal(res.code, "permission-denied");
  });

  it("rejects replayed (already consumed) token", () => {
    const res = validatePairingConsumption({ ...base, consumedAtEpochMs: 4_000 });
    assert.equal(res.ok, false);
    if (!res.ok) assert.equal(res.code, "failed-precondition");
  });

  it("rejects expired and NaN-expiry tokens", () => {
    const expired = validatePairingConsumption({ ...base, nowEpochMs: 10_000 });
    assert.equal(expired.ok, false);
    if (!expired.ok) assert.equal(expired.code, "deadline-exceeded");

    const nanExpiry = validatePairingConsumption({ ...base, expiresAtEpochMs: Number.NaN });
    assert.equal(nanExpiry.ok, false);
    if (!nanExpiry.ok) assert.equal(nanExpiry.code, "deadline-exceeded");
  });

  it("rejects invalid hash and enforces max 3 child devices", () => {
    const badHash = validatePairingConsumption({ ...base, providedTokenHash: VALID_HASH_B });
    assert.equal(badHash.ok, false);
    if (!badHash.ok) assert.equal(badHash.code, "permission-denied");

    const full = validatePairingConsumption({ ...base, activeChildDeviceCount: 3 });
    assert.equal(full.ok, false);
    if (!full.ok) assert.equal(full.code, "failed-precondition");
  });
});

describe("Co-parent lifecycle validation", () => {
  const baseAccept = {
    invitationStatus: "PENDING",
    invitationEmail: "coparent@example.com",
    callerEmail: "coparent@example.com",
    expiresAtEpochMs: 100_000,
    nowEpochMs: 50_000,
    existingCoParentUid: null as string | null,
    callerFamilyId: null as string | null,
  };

  it("allows matching invited email to accept pending unexpired invitation", () => {
    assert.deepEqual(validateCoParentAccept(baseAccept), { ok: true });
  });

  it("rejects mismatched email, expired invite, already-accepted, or linked user", () => {
    assert.equal(validateCoParentAccept({ ...baseAccept, callerEmail: "wrong@example.com" }).ok, false);
    assert.equal(validateCoParentAccept({ ...baseAccept, nowEpochMs: 100_000 }).ok, false);
    assert.equal(validateCoParentAccept({ ...baseAccept, invitationStatus: "AWAITING_AUTHORIZATION" }).ok, false);
    assert.equal(validateCoParentAccept({ ...baseAccept, callerFamilyId: "other_fam" }).ok, false);
    assert.equal(validateCoParentAccept({ ...baseAccept, existingCoParentUid: "existing_cp" }).ok, false);
  });

  it("requires AWAITING_AUTHORIZATION and empty co-parent slot before authorization", () => {
    assert.deepEqual(validateCoParentAuthorize("AWAITING_AUTHORIZATION", "cp_uid", null, null), { ok: true });
    assert.equal(validateCoParentAuthorize("PENDING", null, null, null).ok, false);
    assert.equal(validateCoParentAuthorize("AWAITING_AUTHORIZATION", "cp_uid", "already_cp", null).ok, false);
    assert.equal(validateCoParentAuthorize("AWAITING_AUTHORIZATION", "cp_uid", null, "other_fam").ok, false);
  });
});
