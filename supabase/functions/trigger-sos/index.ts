import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { getEnabledParentFcmTokens, sendFcmMessages } from "../_shared/fcm.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`sos:${claims.uid}`, 6, 300);

  const admin = getSupabaseAdmin();
  const { data: device } = await admin
    .from("devices")
    .select("id, family_id, child_id, device_name, revoked_at")
    .eq("child_auth_uid", claims.uid)
    .maybeSingle();

  if (!device || device.revoked_at) {
    throw new HttpError(403, "Caller is not an active enrolled child device.");
  }

  const lat = body.latitude === null || body.latitude === undefined ? null : Number(body.latitude);
  const lon = body.longitude === null || body.longitude === undefined ? null : Number(body.longitude);
  const safeLat = lat !== null && Number.isFinite(lat) && lat >= -90 && lat <= 90 ? lat : null;
  const safeLon = lon !== null && Number.isFinite(lon) && lon >= -180 && lon <= 180 ? lon : null;

  const tokens = await getEnabledParentFcmTokens(admin, String(device.family_id), "sos_enabled");

  const locText = safeLat !== null && safeLon !== null
    ? ` Shared location: ${safeLat.toFixed(5)}, ${safeLon.toFixed(5)}.`
    : " Location not attached.";

  const fcmRes = await sendFcmMessages(
    tokens,
    "Emergency SOS Activated",
    `SOS from ${device.device_name}.${locText}`,
    {
      familyId: String(device.family_id),
      category: "SOS_ACTIVATED",
      childId: String(device.child_id),
    }
  );

  const deliveryStatus = fcmRes.sent > 0
    ? "SENT"
    : fcmRes.skippedReason || (fcmRes.failed > 0 ? "FAILED" : "RECORDED");

  const { data: sosRow, error } = await admin
    .from("emergency_events")
    .insert({
      family_id: device.family_id,
      child_id: device.child_id,
      device_id: device.id,
      latitude: safeLat,
      longitude: safeLon,
      delivery_status: deliveryStatus,
    })
    .select("id, triggered_at")
    .single();

  if (error) throw new HttpError(500, "Failed to record SOS event.");

  await admin.from("notifications").insert({
    family_id: device.family_id,
    child_id: device.child_id,
    category: "SOS_ACTIVATED",
    priority: "CRITICAL",
    title: "Emergency SOS Activated",
    body: `SOS from ${device.device_name}.${locText}`,
    delivery_status: deliveryStatus,
  });

  return {
    eventId: sosRow.id,
    triggeredAt: sosRow.triggered_at,
    deliveryStatus,
  };
});
