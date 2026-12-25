import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { isValidUuid } from "../_shared/security.ts";
import { sendFcmMessages } from "../_shared/fcm.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`lock:${claims.uid}`, 10, 600);

  const familyId = body.familyId;
  const deviceId = body.deviceId;
  if (!isValidUuid(familyId) || !isValidUuid(deviceId)) {
    throw new HttpError(400, "Invalid familyId or deviceId.");
  }

  const admin = getSupabaseAdmin();
  const { data: userRow } = await admin
    .from("users")
    .select("family_id, role, revoked")
    .eq("firebase_uid", claims.uid)
    .maybeSingle();

  if (!userRow || userRow.revoked || userRow.family_id !== familyId || !["PRIMARY_PARENT", "CO_PARENT"].includes(String(userRow.role))) {
    throw new HttpError(403, "Only authorized parents can issue lock commands.");
  }

  const { data: device } = await admin
    .from("devices")
    .select("id, family_id, is_device_owner, revoked_at, fcm_token")
    .eq("id", deviceId)
    .maybeSingle();

  if (!device || device.family_id !== familyId || device.revoked_at) {
    throw new HttpError(404, "Active child device not found.");
  }

  const status = device.is_device_owner ? "PENDING" : "UNSUPPORTED";
  const { data: cmd, error } = await admin
    .from("device_commands")
    .insert({
      family_id: familyId,
      device_id: deviceId,
      issued_by_uid: claims.uid,
      command: "LOCK_NOW",
      status,
    })
    .select("id, status")
    .single();

  if (error) throw new HttpError(500, "Failed to record lock command.");

  // Wake the child device transparently so Device Owner LOCK_NOW runs immediately instead of waiting up to 1 hour.
  if (status === "PENDING" && device.fcm_token) {
    await sendFcmMessages(
      [String(device.fcm_token)],
      "Device Lock Requested",
      "Your parent issued an authorized device lock.",
      { type: "SYNC_NOW", command: "LOCK_NOW", commandId: String(cmd.id) }
    );
  }

  await admin.from("audit_logs").insert({
    family_id: familyId,
    actor_uid: claims.uid,
    actor_role: userRow.role,
    action: "DEVICE_LOCK_COMMAND",
    target_id: cmd.id,
    details: `LOCK_NOW queued with status ${status}.`,
  });

  return { commandId: cmd.id, status };
});
