import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { isValidUuid, sanitizeBoundedText } from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`geo:${claims.uid}`, 20, 600);

  const familyId = body.familyId;
  const childId = body.childId;
  const name = sanitizeBoundedText(body.name, 60);
  const lat = Number(body.latitude);
  const lon = Number(body.longitude);
  const radius = Number(body.radiusMeters ?? 200);

  if (!isValidUuid(familyId) || !isValidUuid(childId) || !name) {
    throw new HttpError(400, "familyId, childId, and name are required.");
  }
  if (!Number.isFinite(lat) || lat < -90 || lat > 90 || !Number.isFinite(lon) || lon < -180 || lon > 180) {
    throw new HttpError(400, "Invalid geofence coordinates.");
  }
  if (!Number.isFinite(radius) || radius < 50 || radius > 5000) {
    throw new HttpError(400, "radiusMeters must be between 50 and 5000.");
  }

  const admin = getSupabaseAdmin();
  const { data: userRow } = await admin
    .from("users")
    .select("family_id, role, revoked")
    .eq("firebase_uid", claims.uid)
    .maybeSingle();

  if (!userRow || userRow.revoked || userRow.family_id !== familyId || !["PRIMARY_PARENT", "CO_PARENT"].includes(String(userRow.role))) {
    throw new HttpError(403, "Only authorized parents can manage geofences.");
  }

  const { data: childRow } = await admin
    .from("children")
    .select("id")
    .eq("id", childId)
    .eq("family_id", familyId)
    .maybeSingle();
  if (!childRow) {
    throw new HttpError(404, "Child not found in family.");
  }

  const placeType = ["HOME", "SCHOOL", "CUSTOM"].includes(String(body.placeType ?? "CUSTOM").toUpperCase())
    ? String(body.placeType ?? "CUSTOM").toUpperCase()
    : "CUSTOM";

  const { data: inserted, error } = await admin
    .from("geofences")
    .insert({
      family_id: familyId,
      child_id: childId,
      name,
      latitude: lat,
      longitude: lon,
      radius_meters: radius,
      place_type: placeType,
      notify_on_enter: body.notifyOnEnter !== false,
      notify_on_exit: body.notifyOnExit !== false,
      created_by_uid: claims.uid,
    })
    .select("id")
    .single();

  if (error) throw new HttpError(500, "Failed to save geofence.");

  await admin.from("audit_logs").insert({
    family_id: familyId,
    actor_uid: claims.uid,
    actor_role: userRow.role,
    action: "GEOFENCE_CREATED",
    target_id: inserted.id,
    details: `Created geofence '${name}' (${radius}m).`,
  });

  return { geofenceId: inserted.id };
});
