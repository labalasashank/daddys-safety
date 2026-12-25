import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { isValidUuid } from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`revoke_dev:${claims.uid}`, 10, 3600);

  const familyId = body.familyId;
  const deviceId = body.deviceId;
  if (!isValidUuid(familyId) || !isValidUuid(deviceId)) {
    throw new HttpError(400, "Invalid familyId or deviceId.");
  }

  const admin = getSupabaseAdmin();
  const { data, error } = await admin.rpc("revoke_device_tx", {
    p_actor_uid: claims.uid,
    p_family_id: familyId,
    p_device_id: deviceId,
  });
  if (error) throw new Error(error.message);
  return data as Record<string, unknown>;
});
