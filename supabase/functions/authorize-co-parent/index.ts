import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { isValidUuid, sanitizeBoundedText } from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`auth_cp:${claims.uid}`, 10, 3600);

  const familyId = body.familyId;
  const invitationId = body.invitationId;
  if (!isValidUuid(familyId) || !isValidUuid(invitationId)) {
    throw new HttpError(400, "Invalid familyId or invitationId.");
  }

  const admin = getSupabaseAdmin();
  const { data, error } = await admin.rpc("authorize_co_parent_tx", {
    p_actor_uid: claims.uid,
    p_family_id: familyId,
    p_invitation_id: invitationId,
    p_candidate_display_name: sanitizeBoundedText(body.displayName, 80),
  });
  if (error) throw new Error(error.message);
  return data as Record<string, unknown>;
});
