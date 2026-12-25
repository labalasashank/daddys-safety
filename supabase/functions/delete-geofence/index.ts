import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { isValidUuid } from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`geo_del:${claims.uid}`, 20, 600);

  const familyId = body.familyId;
  const geofenceId = body.geofenceId;
  if (!isValidUuid(familyId) || !isValidUuid(geofenceId)) {
    throw new HttpError(400, "Invalid familyId or geofenceId.");
  }

  const admin = getSupabaseAdmin();
  const { data: userRow } = await admin
    .from("users")
    .select("family_id, role, revoked")
    .eq("firebase_uid", claims.uid)
    .maybeSingle();

  if (!userRow || userRow.revoked || userRow.family_id !== familyId || !["PRIMARY_PARENT", "CO_PARENT"].includes(String(userRow.role))) {
    throw new HttpError(403, "Only authorized parents can delete geofences.");
  }

  const { error } = await admin
    .from("geofences")
    .delete()
    .eq("id", geofenceId)
    .eq("family_id", familyId);

  if (error) throw new HttpError(500, "Failed to delete geofence.");
  return { deleted: true };
});
