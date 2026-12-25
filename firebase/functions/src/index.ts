import { initializeApp } from "firebase-admin/app";
import { getFirestore, FieldValue, Transaction } from "firebase-admin/firestore";
import { getAuth } from "firebase-admin/auth";
import { onCall, HttpsError, CallableOptions } from "firebase-functions/v2/https";
import {
  CO_PARENT_INVITE_TTL_MS,
  MAX_CHILD_DEVICES,
  MAX_CO_PARENTS,
  isValidDocId,
  isValidEmail,
  isValidSha256Hex,
  resolvePairingTtlMs,
  sanitizeApiLevel,
  sanitizeBoundedText,
  validateCoParentAccept,
  validateCoParentAuthorize,
  validatePairingConsumption,
} from "./security";

initializeApp();
const db = getFirestore();
const auth = getAuth();

// Enforce App Check in production by setting ENFORCE_APP_CHECK=true once SHA-256 + Play Integrity are configured.
const ENFORCE_APP_CHECK = process.env.ENFORCE_APP_CHECK === "true";
const callableOptions: CallableOptions = {
  enforceAppCheck: ENFORCE_APP_CHECK,
};

interface UserDoc {
  uid?: string;
  familyId?: string | null;
  role?: string;
  email?: string;
  displayName?: string;
  revoked?: boolean;
}

function writeAuditLogInTx(
  tx: Transaction,
  familyId: string,
  actorUid: string,
  actorRole: string,
  action: string,
  targetId: string | null,
  details: string
): void {
  const logRef = db.collection("auditLogs").doc();
  tx.set(logRef, {
    familyId,
    actorUid,
    actorRole,
    action,
    targetId,
    details,
    createdAtEpochMs: Date.now(),
    serverTimestamp: FieldValue.serverTimestamp(),
  });
}

async function requireActivePrimaryParentInTx(
  tx: Transaction,
  uid: string,
  familyId: string
): Promise<UserDoc> {
  const userSnap = await tx.get(db.collection("users").doc(uid));
  if (!userSnap.exists) {
    throw new HttpsError("permission-denied", "User profile not found.");
  }
  const user = userSnap.data() as UserDoc;
  if (user.revoked === true) {
    throw new HttpsError("permission-denied", "Account access has been revoked.");
  }
  if (user.familyId !== familyId || user.role !== "PRIMARY_PARENT") {
    throw new HttpsError("permission-denied", "Only the primary parent can perform this action.");
  }
  return user;
}

/**
 * Creates a family record and assigns the authenticated caller as PRIMARY_PARENT.
 * Fully transactional to prevent concurrent duplicate-family creation.
 */
export const createFamilyAndPrimaryParent = onCall(callableOptions, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in required.");
  }
  const familyName = sanitizeBoundedText(request.data?.familyName, 60);
  if (familyName.length < 2) {
    throw new HttpsError("invalid-argument", "Family name must be 2–60 characters.");
  }

  const uid = request.auth.uid;
  const userRecord = await auth.getUser(uid);
  const userRef = db.collection("users").doc(uid);
  const familyRef = db.collection("families").doc();
  const now = Date.now();

  await db.runTransaction(async (tx) => {
    const existing = await tx.get(userRef);
    if (existing.exists) {
      const data = existing.data() as UserDoc;
      if (data.revoked === true) {
        throw new HttpsError("permission-denied", "Account access has been revoked.");
      }
      if (data.familyId) {
        throw new HttpsError("already-exists", "Account already belongs to a family.");
      }
    }

    tx.set(familyRef, {
      name: familyName,
      primaryParentUid: uid,
      coParentUid: null,
      childDeviceIds: [],
      createdAtEpochMs: now,
      constraints: {
        maxParents: 2,
        maxCoParents: MAX_CO_PARENTS,
        maxChildDevices: MAX_CHILD_DEVICES,
      },
    });
    tx.set(userRef, {
      uid,
      familyId: familyRef.id,
      email: (userRecord.email ?? "").toLowerCase(),
      displayName: sanitizeBoundedText(userRecord.displayName, 80),
      role: "PRIMARY_PARENT",
      revoked: false,
      createdAtEpochMs: now,
      coParentAuthorizedByUid: null,
    });
    writeAuditLogInTx(
      tx,
      familyRef.id,
      uid,
      "PRIMARY_PARENT",
      "FAMILY_CREATED",
      familyRef.id,
      `Created family '${familyName}'.`
    );
  });

  return { familyId: familyRef.id };
});

/**
 * Primary parent creates a single-use, expiring SHA-256 hashed pairing session.
 */
export const createPairingSession = onCall(callableOptions, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in required.");
  }
  const uid = request.auth.uid;
  const familyId = request.data?.familyId;
  const tokenHash = request.data?.tokenHash;

  if (!isValidDocId(familyId)) {
    throw new HttpsError("invalid-argument", "Invalid familyId.");
  }
  if (!isValidSha256Hex(tokenHash)) {
    throw new HttpsError("invalid-argument", "Invalid SHA-256 token hash.");
  }

  const targetChildName = sanitizeBoundedText(request.data?.targetChildName, 50, "Child Device");
  const ttlMs = resolvePairingTtlMs(request.data?.ttlMs);
  const now = Date.now();
  const expiresAtEpochMs = now + ttlMs;
  const sessionRef = db.collection("pairingSessions").doc();

  await db.runTransaction(async (tx) => {
    await requireActivePrimaryParentInTx(tx, uid, familyId);

    const familySnap = await tx.get(db.collection("families").doc(familyId));
    if (!familySnap.exists) {
      throw new HttpsError("not-found", "Family not found.");
    }
    const activeDevices: string[] = familySnap.data()?.childDeviceIds ?? [];
    if (activeDevices.length >= MAX_CHILD_DEVICES) {
      throw new HttpsError(
        "failed-precondition",
        `Maximum of ${MAX_CHILD_DEVICES} child devices reached.`
      );
    }

    // Reject duplicate token hashes (replay / collision guard).
    const dupSnap = await tx.get(
      db.collection("pairingSessions").where("tokenHash", "==", tokenHash).limit(1)
    );
    if (!dupSnap.empty) {
      throw new HttpsError("already-exists", "Pairing token hash has already been issued.");
    }

    tx.set(sessionRef, {
      familyId,
      createdByUid: uid,
      tokenHash,
      targetChildName,
      createdAtEpochMs: now,
      expiresAtEpochMs,
      consumedAtEpochMs: null,
      consumedByDeviceId: null,
      consumedByAuthUid: null,
    });
    writeAuditLogInTx(
      tx,
      familyId,
      uid,
      "PRIMARY_PARENT",
      "PAIRING_SESSION_CREATED",
      sessionRef.id,
      `Created single-use QR pairing session for '${targetChildName}'.`
    );
  });

  return { sessionId: sessionRef.id, expiresAtEpochMs };
});

/**
 * Child app atomically consumes a single-use pairing QR session and enrolls its device.
 * Blocks overwriting any existing parent/child account, enforces expiry, replay protection,
 * constant-time hash verification, and the 3-device family limit.
 */
export const consumePairingTokenAndEnrollDevice = onCall(callableOptions, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Device authentication session required.");
  }
  const uid = request.auth.uid;
  const sessionId = request.data?.sessionId;
  const familyId = request.data?.familyId;
  const tokenHash = request.data?.tokenHash;

  if (!isValidDocId(sessionId) || !isValidDocId(familyId) || !isValidSha256Hex(tokenHash)) {
    throw new HttpsError("invalid-argument", "Incomplete or invalid pairing credentials.");
  }

  const deviceName = sanitizeBoundedText(request.data?.deviceName, 80, "Android Device");
  const manufacturer = sanitizeBoundedText(request.data?.manufacturer, 60);
  const model = sanitizeBoundedText(request.data?.model, 80);
  const appVersion = sanitizeBoundedText(request.data?.appVersion, 40);
  const androidApiLevel = sanitizeApiLevel(request.data?.androidApiLevel);
  // Client-reported until server-side Device Owner / Play Integrity attestation is enabled.
  const reportedDeviceOwner = Boolean(request.data?.isDeviceOwner);
  const enrollmentMode = reportedDeviceOwner ? "ADVANCED_SUPERVISION" : "STANDARD_SUPERVISION";

  const sessionRef = db.collection("pairingSessions").doc(sessionId);
  const familyRef = db.collection("families").doc(familyId);
  const userRef = db.collection("users").doc(uid);
  const childRef = db.collection("children").doc();
  const deviceRef = db.collection("devices").doc();
  const now = Date.now();
  let childName = "Child Device";

  await db.runTransaction(async (tx) => {
    const [sessionSnap, familySnap, callerUserSnap] = await Promise.all([
      tx.get(sessionRef),
      tx.get(familyRef),
      tx.get(userRef),
    ]);

    if (!sessionSnap.exists || !familySnap.exists) {
      throw new HttpsError("not-found", "Pairing session or family not found.");
    }

    // Prevent parents or already-enrolled devices from overwriting their role/family.
    if (callerUserSnap.exists) {
      const existingUser = callerUserSnap.data() as UserDoc;
      if (existingUser.familyId) {
        throw new HttpsError(
          "already-exists",
          "This account is already linked to a family and cannot be re-enrolled via QR."
        );
      }
    }

    const session = sessionSnap.data()!;
    const family = familySnap.data()!;
    const activeDevices: string[] = Array.isArray(family.childDeviceIds)
      ? family.childDeviceIds
      : [];

    const check = validatePairingConsumption({
      sessionFamilyId: String(session.familyId ?? ""),
      requestFamilyId: familyId,
      consumedAtEpochMs: session.consumedAtEpochMs,
      expiresAtEpochMs: Number(session.expiresAtEpochMs),
      expectedTokenHash: String(session.tokenHash ?? ""),
      providedTokenHash: tokenHash,
      activeChildDeviceCount: activeDevices.length,
      nowEpochMs: now,
    });
    if (!check.ok) {
      throw new HttpsError(check.code, check.message);
    }

    childName = sanitizeBoundedText(session.targetChildName, 50, "Child Device");

    tx.update(sessionRef, {
      consumedAtEpochMs: now,
      consumedByDeviceId: deviceRef.id,
      consumedByAuthUid: uid,
    });
    tx.set(childRef, {
      familyId,
      displayName: childName,
      ageGroup: "",
      deviceId: deviceRef.id,
      enrollmentMode,
      active: true,
      createdAtEpochMs: now,
    });
    tx.set(deviceRef, {
      familyId,
      childId: childRef.id,
      childAuthUid: uid,
      deviceName,
      manufacturer,
      model,
      androidApiLevel,
      appVersion,
      enrollmentMode,
      isDeviceOwner: reportedDeviceOwner,
      deviceOwnerAttested: false,
      online: true,
      lastSeenEpochMs: now,
      revokedAtEpochMs: null,
    });
    tx.update(familyRef, {
      childDeviceIds: [...activeDevices, deviceRef.id],
    });
    tx.set(userRef, {
      uid,
      familyId,
      email: "",
      displayName: childName,
      role: "CHILD",
      revoked: false,
      deviceId: deviceRef.id,
      childId: childRef.id,
      createdAtEpochMs: now,
    });
    writeAuditLogInTx(
      tx,
      familyId,
      uid,
      "CHILD",
      "DEVICE_ENROLLED",
      deviceRef.id,
      `Enrolled device '${childName}' via single-use QR pairing.`
    );
  });

  return {
    childId: childRef.id,
    deviceId: deviceRef.id,
    childName,
    enrolledAtEpochMs: now,
  };
});

/**
 * Primary parent invites a single authorized co-parent (max 1).
 */
export const inviteCoParent = onCall(callableOptions, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in required.");
  }
  const uid = request.auth.uid;
  const familyId = request.data?.familyId;
  const rawEmail = typeof request.data?.email === "string"
    ? request.data.email.trim().toLowerCase()
    : "";

  if (!isValidDocId(familyId)) {
    throw new HttpsError("invalid-argument", "Invalid familyId.");
  }
  if (!isValidEmail(rawEmail)) {
    throw new HttpsError("invalid-argument", "Provide a valid co-parent email address.");
  }

  const inviteRef = db.collection("coParentInvitations").doc();
  const now = Date.now();

  await db.runTransaction(async (tx) => {
    const caller = await requireActivePrimaryParentInTx(tx, uid, familyId);
    if (caller.email && caller.email.toLowerCase() === rawEmail) {
      throw new HttpsError("invalid-argument", "You cannot invite yourself as co-parent.");
    }

    const familySnap = await tx.get(db.collection("families").doc(familyId));
    if (!familySnap.exists) {
      throw new HttpsError("not-found", "Family not found.");
    }
    if (familySnap.data()?.coParentUid) {
      throw new HttpsError("failed-precondition", "Family already has an authorized co-parent (max 1).");
    }

    const pendingSnap = await tx.get(
      db.collection("coParentInvitations")
        .where("familyId", "==", familyId)
        .where("status", "in", ["PENDING", "AWAITING_AUTHORIZATION"])
        .limit(1)
    );
    if (!pendingSnap.empty) {
      throw new HttpsError(
        "already-exists",
        "An active co-parent invitation already exists for this family."
      );
    }

    tx.set(inviteRef, {
      familyId,
      email: rawEmail,
      invitedByUid: uid,
      status: "PENDING",
      createdAtEpochMs: now,
      expiresAtEpochMs: now + CO_PARENT_INVITE_TTL_MS,
      acceptedByUid: null,
      acceptedAtEpochMs: null,
      authorizedByUid: null,
      authorizedAtEpochMs: null,
    });
    writeAuditLogInTx(
      tx,
      familyId,
      uid,
      "PRIMARY_PARENT",
      "CO_PARENT_INVITED",
      inviteRef.id,
      `Invited co-parent '${rawEmail}'.`
    );
  });

  return { invitationId: inviteRef.id };
});

/**
 * Invited user accepts a pending co-parent invitation.
 * Access is NOT granted until the primary parent explicitly calls authorizeCoParent.
 */
export const acceptCoParentInvitation = onCall(callableOptions, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in required.");
  }
  const uid = request.auth.uid;
  const invitationId = request.data?.invitationId;
  if (!isValidDocId(invitationId)) {
    throw new HttpsError("invalid-argument", "Invalid invitationId.");
  }

  const userRecord = await auth.getUser(uid);
  const callerEmail = (userRecord.email ?? "").trim().toLowerCase();
  const inviteRef = db.collection("coParentInvitations").doc(invitationId);
  const userRef = db.collection("users").doc(uid);
  const now = Date.now();
  let familyId = "";

  await db.runTransaction(async (tx) => {
    const [inviteSnap, userSnap] = await Promise.all([
      tx.get(inviteRef),
      tx.get(userRef),
    ]);
    if (!inviteSnap.exists) {
      throw new HttpsError("not-found", "Co-parent invitation not found.");
    }
    const invite = inviteSnap.data()!;
    familyId = String(invite.familyId ?? "");
    const familySnap = await tx.get(db.collection("families").doc(familyId));
    if (!familySnap.exists) {
      throw new HttpsError("not-found", "Family not found.");
    }

    const existingUser = userSnap.exists ? (userSnap.data() as UserDoc) : null;
    if (existingUser?.revoked === true) {
      throw new HttpsError("permission-denied", "Account access has been revoked.");
    }

    const check = validateCoParentAccept({
      invitationStatus: String(invite.status ?? ""),
      invitationEmail: String(invite.email ?? ""),
      callerEmail,
      expiresAtEpochMs: Number(invite.expiresAtEpochMs),
      nowEpochMs: now,
      existingCoParentUid: familySnap.data()?.coParentUid ?? null,
      callerFamilyId: existingUser?.familyId ?? null,
    });
    if (!check.ok) {
      throw new HttpsError(check.code, check.message);
    }

    tx.update(inviteRef, {
      status: "AWAITING_AUTHORIZATION",
      acceptedByUid: uid,
      acceptedAtEpochMs: now,
    });
    writeAuditLogInTx(
      tx,
      familyId,
      uid,
      "CO_PARENT",
      "CO_PARENT_INVITE_ACCEPTED",
      invitationId,
      `Co-parent candidate '${callerEmail}' accepted invitation (awaiting primary parent authorization).`
    );
  });

  return { invitationId, familyId, status: "AWAITING_AUTHORIZATION" };
});

/**
 * Primary parent explicitly authorizes an accepted co-parent invitation (max 1 co-parent).
 */
export const authorizeCoParent = onCall(callableOptions, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in required.");
  }
  const uid = request.auth.uid;
  const familyId = request.data?.familyId;
  const invitationId = request.data?.invitationId;

  if (!isValidDocId(familyId) || !isValidDocId(invitationId)) {
    throw new HttpsError("invalid-argument", "Invalid familyId or invitationId.");
  }

  const familyRef = db.collection("families").doc(familyId);
  const inviteRef = db.collection("coParentInvitations").doc(invitationId);
  const now = Date.now();
  let coParentUid = "";

  await db.runTransaction(async (tx) => {
    await requireActivePrimaryParentInTx(tx, uid, familyId);

    const [familySnap, inviteSnap] = await Promise.all([
      tx.get(familyRef),
      tx.get(inviteRef),
    ]);
    if (!familySnap.exists || !inviteSnap.exists) {
      throw new HttpsError("not-found", "Family or invitation not found.");
    }
    const invite = inviteSnap.data()!;
    if (invite.familyId !== familyId) {
      throw new HttpsError("permission-denied", "Invitation does not belong to this family.");
    }

    const acceptedByUid = typeof invite.acceptedByUid === "string" ? invite.acceptedByUid : null;
    const candidateRef = acceptedByUid ? db.collection("users").doc(acceptedByUid) : null;
    const candidateSnap = candidateRef ? await tx.get(candidateRef) : null;
    const candidateData = candidateSnap?.exists ? (candidateSnap.data() as UserDoc) : null;

    const check = validateCoParentAuthorize(
      String(invite.status ?? ""),
      acceptedByUid,
      familySnap.data()?.coParentUid ?? null,
      candidateData?.familyId ?? null
    );
    if (!check.ok) {
      throw new HttpsError(check.code, check.message);
    }

    coParentUid = acceptedByUid!;
    const candidateRecord = await auth.getUser(coParentUid);

    tx.update(familyRef, { coParentUid });
    tx.update(inviteRef, {
      status: "AUTHORIZED",
      authorizedByUid: uid,
      authorizedAtEpochMs: now,
    });
    tx.set(db.collection("users").doc(coParentUid), {
      uid: coParentUid,
      familyId,
      email: (candidateRecord.email ?? "").toLowerCase(),
      displayName: sanitizeBoundedText(candidateRecord.displayName, 80),
      role: "CO_PARENT",
      revoked: false,
      coParentAuthorizedByUid: uid,
      createdAtEpochMs: now,
    });
    writeAuditLogInTx(
      tx,
      familyId,
      uid,
      "PRIMARY_PARENT",
      "CO_PARENT_AUTHORIZED",
      coParentUid,
      `Authorized co-parent '${candidateRecord.email ?? coParentUid}'.`
    );
  });

  return { familyId, coParentUid, status: "AUTHORIZED" };
});

/**
 * Primary parent cancels a pending or awaiting-authorization co-parent invitation.
 */
export const revokeCoParentInvitation = onCall(callableOptions, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in required.");
  }
  const uid = request.auth.uid;
  const familyId = request.data?.familyId;
  const invitationId = request.data?.invitationId;

  if (!isValidDocId(familyId) || !isValidDocId(invitationId)) {
    throw new HttpsError("invalid-argument", "Invalid familyId or invitationId.");
  }

  const inviteRef = db.collection("coParentInvitations").doc(invitationId);
  const now = Date.now();

  await db.runTransaction(async (tx) => {
    await requireActivePrimaryParentInTx(tx, uid, familyId);
    const inviteSnap = await tx.get(inviteRef);
    if (!inviteSnap.exists) {
      throw new HttpsError("not-found", "Invitation not found.");
    }
    const invite = inviteSnap.data()!;
    if (invite.familyId !== familyId) {
      throw new HttpsError("permission-denied", "Invitation does not belong to this family.");
    }
    if (invite.status !== "PENDING" && invite.status !== "AWAITING_AUTHORIZATION") {
      throw new HttpsError("failed-precondition", "Only pending invitations can be cancelled.");
    }

    tx.update(inviteRef, { status: "CANCELLED", cancelledAtEpochMs: now, cancelledByUid: uid });
    writeAuditLogInTx(
      tx,
      familyId,
      uid,
      "PRIMARY_PARENT",
      "CO_PARENT_INVITE_CANCELLED",
      invitationId,
      `Cancelled co-parent invitation '${invitationId}'.`
    );
  });

  return { cancelled: true };
});

/**
 * Primary parent removes the authorized co-parent and revokes their family access + refresh tokens.
 */
export const removeCoParent = onCall(callableOptions, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in required.");
  }
  const uid = request.auth.uid;
  const familyId = request.data?.familyId;

  if (!isValidDocId(familyId)) {
    throw new HttpsError("invalid-argument", "Invalid familyId.");
  }

  const familyRef = db.collection("families").doc(familyId);
  const now = Date.now();
  let removedCoParentUid: string | null = null;

  await db.runTransaction(async (tx) => {
    await requireActivePrimaryParentInTx(tx, uid, familyId);
    const familySnap = await tx.get(familyRef);
    if (!familySnap.exists) {
      throw new HttpsError("not-found", "Family not found.");
    }
    const coParentUid = familySnap.data()?.coParentUid;
    if (typeof coParentUid !== "string" || !coParentUid) {
      throw new HttpsError("failed-precondition", "No co-parent is currently linked to this family.");
    }

    removedCoParentUid = coParentUid;
    tx.update(familyRef, { coParentUid: null });
    tx.update(db.collection("users").doc(coParentUid), {
      revoked: true,
      familyId: null,
      revokedAtEpochMs: now,
    });
    writeAuditLogInTx(
      tx,
      familyId,
      uid,
      "PRIMARY_PARENT",
      "CO_PARENT_REMOVED",
      coParentUid,
      `Removed authorized co-parent '${coParentUid}' and invalidated access.`
    );
  });

  if (removedCoParentUid) {
    await auth.revokeRefreshTokens(removedCoParentUid).catch(() => {
      // Best-effort token revocation; Firestore rules deny access via revoked=true & familyId=null.
    });
  }

  return { removed: true, coParentUid: removedCoParentUid };
});

/**
 * Primary parent revokes an enrolled child device and revokes its family access + refresh tokens.
 */
export const revokeDevice = onCall(callableOptions, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in required.");
  }
  const uid = request.auth.uid;
  const familyId = request.data?.familyId;
  const deviceId = request.data?.deviceId;

  if (!isValidDocId(familyId) || !isValidDocId(deviceId)) {
    throw new HttpsError("invalid-argument", "Invalid familyId or deviceId.");
  }

  const familyRef = db.collection("families").doc(familyId);
  const deviceRef = db.collection("devices").doc(deviceId);
  const now = Date.now();
  let childAuthUid: string | null = null;

  await db.runTransaction(async (tx) => {
    await requireActivePrimaryParentInTx(tx, uid, familyId);

    const [familySnap, deviceSnap] = await Promise.all([
      tx.get(familyRef),
      tx.get(deviceRef),
    ]);
    if (!familySnap.exists || !deviceSnap.exists) {
      throw new HttpsError("not-found", "Family or device not found.");
    }
    const deviceData = deviceSnap.data()!;
    if (deviceData.familyId !== familyId) {
      throw new HttpsError("permission-denied", "Device does not belong to this family.");
    }
    if (deviceData.revokedAtEpochMs !== null && deviceData.revokedAtEpochMs !== undefined) {
      throw new HttpsError("failed-precondition", "Device has already been revoked.");
    }

    childAuthUid = typeof deviceData.childAuthUid === "string" ? deviceData.childAuthUid : null;
    const childId = typeof deviceData.childId === "string" ? deviceData.childId : null;
    const activeDevices: string[] = Array.isArray(familySnap.data()?.childDeviceIds)
      ? familySnap.data()!.childDeviceIds
      : [];

    tx.update(deviceRef, { revokedAtEpochMs: now, online: false });
    tx.update(familyRef, {
      childDeviceIds: activeDevices.filter((id) => id !== deviceId),
    });
    if (childId) {
      tx.update(db.collection("children").doc(childId), { active: false, deviceId: null });
    }
    if (childAuthUid) {
      tx.update(db.collection("users").doc(childAuthUid), {
        revoked: true,
        familyId: null,
        deviceId: null,
        childId: null,
        revokedAtEpochMs: now,
      });
    }
    writeAuditLogInTx(
      tx,
      familyId,
      uid,
      "PRIMARY_PARENT",
      "DEVICE_REVOKED",
      deviceId,
      `Revoked child device '${deviceId}' and invalidated access.`
    );
  });

  if (childAuthUid) {
    await auth.revokeRefreshTokens(childAuthUid).catch(() => {
      // Best-effort token revocation; Firestore rules already deny access via revoked=true & familyId=null.
    });
  }

  return { revoked: true };
});
