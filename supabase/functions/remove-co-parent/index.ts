import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { isValidUuid } from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`remove_cp:${claims.uid}`, 5, 3600);

  const familyId = body.familyId;
  if (!isValidUuid(familyId)) {
    throw new HttpError(400, "Invalid familyId.");
  }

  const admin = getSupabaseAdmin();
  const { data, error } = await admin.rpc("remove_co_parent_tx", {
    p_actor_uid: claims.uid,
    p_family_id: familyId,
  });
  if (error) throw new Error(error.message);
  return data as Record<string, unknown>;
});
