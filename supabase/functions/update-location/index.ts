import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { detectGeofenceTransition } from "../_shared/security.ts";
import { getEnabledParentFcmTokens, sendFcmMessages } from "../_shared/fcm.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`loc:${claims.uid}`, 12, 600);

  const enabled = Boolean(body.enabled);
  const lat = body.latitude === null || body.latitude === undefined ? null : Number(body.latitude);
  const lon = body.longitude === null || body.longitude === undefined ? null : Number(body.longitude);
  const acc = body.accuracyMeters === null || body.accuracyMeters === undefined ? null : Number(body.accuracyMeters);

  if (enabled) {
    if (lat === null || !Number.isFinite(lat) || lat < -90 || lat > 90) {
      throw new HttpError(400, "Valid latitude (-90..90) is required when sharing is enabled.");
    }
    if (lon === null || !Number.isFinite(lon) || lon < -180 || lon > 180) {
      throw new HttpError(400, "Valid longitude (-180..180) is required when sharing is enabled.");
    }
  }

  const admin = getSupabaseAdmin();
  const { data: device, error: devErr } = await admin
    .from("devices")
    .select("id, family_id, child_id, revoked_at")
    .eq("child_auth_uid", claims.uid)
    .maybeSingle();

  if (devErr || !device || device.revoked_at) {
    throw new HttpError(403, "Caller is not an active enrolled child device.");
  }

  const { data: currentLoc } = await admin
    .from("location_sharing")
    .select("enabled, latitude, longitude, retention_days")
    .eq("device_id", device.id)
    .maybeSingle();

  const retentionDays =
    typeof body.retentionDays === "number" && body.retentionDays >= 1 && body.retentionDays <= 30
      ? Math.floor(body.retentionDays)
      : Number(currentLoc?.retention_days ?? 7);

  const { error: upErr } = await admin.from("location_sharing").upsert({
    device_id: device.id,
    family_id: device.family_id,
    child_id: device.child_id,
    enabled,
    latitude: enabled ? lat : null,
    longitude: enabled ? lon : null,
    accuracy_meters: enabled && acc !== null && Number.isFinite(acc) && acc >= 0 ? acc : null,
    retention_days: retentionDays,
    updated_at: new Date().toISOString(),
  });

  if (upErr) throw new HttpError(500, "Failed to update location sharing.");

  if (enabled && lat !== null && lon !== null) {
    await admin.from("location_history").insert({
      family_id: device.family_id,
      child_id: device.child_id,
      device_id: device.id,
      latitude: lat,
      longitude: lon,
      accuracy_meters: acc !== null && Number.isFinite(acc) && acc >= 0 ? acc : null,
    });
    const cutoffIso = new Date(Date.now() - retentionDays * 86_400_000).toISOString();
    await admin
      .from("location_history")
      .delete()
      .eq("device_id", device.id)
      .lt("recorded_at", cutoffIso);

    // Evaluate real geofence arrival / departure transitions against previous coordinates.
    if (
      currentLoc?.enabled === true &&
      typeof currentLoc.latitude === "number" &&
      typeof currentLoc.longitude === "number"
    ) {
      const { data: zones } = await admin
        .from("geofences")
        .select("id, name, latitude, longitude, radius_meters, notify_on_enter, notify_on_exit")
        .eq("family_id", device.family_id)
        .eq("child_id", device.child_id);

      const triggeredEvents: Array<{ name: string; type: "ENTER" | "EXIT" }> = [];
      for (const z of (zones ?? []) as Array<Record<string, unknown>>) {
        const transition = detectGeofenceTransition(
          currentLoc.latitude,
          currentLoc.longitude,
          lat,
          lon,
          Number(z.latitude),
          Number(z.longitude),
          Number(z.radius_meters)
        );
        if (transition === "ENTER" && z.notify_on_enter !== false) {
          triggeredEvents.push({ name: String(z.name), type: "ENTER" });
        } else if (transition === "EXIT" && z.notify_on_exit !== false) {
          triggeredEvents.push({ name: String(z.name), type: "EXIT" });
        }
      }

      if (triggeredEvents.length > 0) {
        const parentTokens = await getEnabledParentFcmTokens(admin, String(device.family_id), "geofence_enabled");
        for (const ev of triggeredEvents) {
          const title = ev.type === "ENTER" ? `Arrived at ${ev.name}` : `Left ${ev.name}`;
          const bodyText = `Child device ${ev.type === "ENTER" ? "entered" : "exited"} safe zone '${ev.name}'.`;
          const fcmRes = await sendFcmMessages(parentTokens, title, bodyText, {
            familyId: String(device.family_id),
            category: ev.type === "ENTER" ? "GEOFENCE_ENTER" : "GEOFENCE_EXIT",
            childId: String(device.child_id),
          });
          await admin.from("notifications").insert({
            family_id: device.family_id,
            child_id: device.child_id,
            category: ev.type === "ENTER" ? "GEOFENCE_ENTER" : "GEOFENCE_EXIT",
            priority: "HIGH",
            title,
            body: bodyText,
            delivery_status: fcmRes.sent > 0 ? "SENT" : fcmRes.skippedReason || "RECORDED",
          });
        }
      }
    }
  }
  return { ok: true, enabled, deviceId: device.id, retentionDays };
});
