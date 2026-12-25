import { serveAuthedPost } from "../_shared/handler.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { sanitizeBatteryPercent, sanitizeBoundedText } from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  // Max 6 heartbeats per 10 minutes per child device (conserves free-tier egress & invocations).
  await enforceRateLimit(`heartbeat:${claims.uid}`, 6, 600);

  const admin = getSupabaseAdmin();
  const { data, error } = await admin.rpc("record_device_heartbeat_tx", {
    p_actor_uid: claims.uid,
    p_battery_percent: sanitizeBatteryPercent(body.batteryPercent),
    p_fcm_token: sanitizeBoundedText(body.fcmToken, 4096),
    p_app_version: sanitizeBoundedText(body.appVersion, 40),
    p_is_device_owner: Boolean(body.isDeviceOwner),
  });
  if (error) throw new Error(error.message);
  return data as Record<string, unknown>;
});
