import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`notif_prefs:${claims.uid}`, 20, 3600);
  const admin = getSupabaseAdmin();
  const { data: user } = await admin
    .from("users")
    .select("family_id, role, revoked")
    .eq("firebase_uid", claims.uid)
    .maybeSingle();

  if (!user || user.revoked || !user.family_id || (user.role !== "PRIMARY_PARENT" && user.role !== "CO_PARENT")) {
    throw new HttpError(403, "Only authorized parents can update notification preferences.");
  }

  const { error } = await admin.from("notification_preferences").upsert(
    {
      family_id: String(user.family_id),
      parent_uid: claims.uid,
      sos_enabled: body.sosEnabled !== false,
      geofence_enabled: body.geofenceEnabled !== false,
      screen_time_enabled: body.screenTimeEnabled !== false,
      device_status_enabled: body.deviceStatusEnabled !== false,
      requests_enabled: body.requestsEnabled !== false,
      updated_at: new Date().toISOString(),
    },
    { onConflict: "family_id,parent_uid" }
  );
  if (error) throw new Error(error.message);
  return { ok: true };
});
