import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { sanitizeBoundedText } from "../_shared/security.ts";
import { getEnabledParentFcmTokens, sendFcmMessages } from "../_shared/fcm.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`time_req:${claims.uid}`, 6, 3600);

  const requestedMinutes = Number(body.requestedMinutes ?? 15);
  if (!Number.isInteger(requestedMinutes) || requestedMinutes < 5 || requestedMinutes > 120) {
    throw new HttpError(400, "requestedMinutes must be an integer between 5 and 120.");
  }
  const reason = sanitizeBoundedText(body.reason, 200);

  const admin = getSupabaseAdmin();
  const { data: device } = await admin
    .from("devices")
    .select("id, family_id, child_id, device_name, revoked_at")
    .eq("child_auth_uid", claims.uid)
    .maybeSingle();

  if (!device || device.revoked_at) {
    throw new HttpError(403, "Caller is not an active enrolled child device.");
  }

  const { data: row, error } = await admin
    .from("time_requests")
    .insert({
      family_id: device.family_id,
      child_id: device.child_id,
      device_id: device.id,
      requested_minutes: requestedMinutes,
      reason,
      status: "PENDING",
    })
    .select("id")
    .single();

  if (error) throw new HttpError(500, "Failed to submit time request.");

  const bodyText = `${device.device_name} requested +${requestedMinutes}m${reason ? `: ${reason}` : "."}`;
  const tokens = await getEnabledParentFcmTokens(admin, String(device.family_id), "requests_enabled");
  const fcmRes = await sendFcmMessages(tokens, "Extra Screen Time Requested", bodyText, {
    familyId: String(device.family_id),
    category: "TIME_REQUEST",
    requestId: String(row.id),
  });

  await admin.from("notifications").insert({
    family_id: device.family_id,
    child_id: device.child_id,
    category: "TIME_REQUEST",
    priority: "HIGH",
    title: "Extra Screen Time Requested",
    body: bodyText,
    delivery_status: fcmRes.sent > 0 ? "SENT" : fcmRes.skippedReason || "RECORDED",
  });

  return { requestId: row.id, status: "PENDING" };
});
