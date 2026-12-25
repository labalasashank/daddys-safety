import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { isValidUuid } from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`accept_cp:${claims.uid}`, 5, 3600);

  const invitationId = body.invitationId;
  if (!isValidUuid(invitationId)) {
    throw new HttpError(400, "Invalid invitationId.");
  }
  if (!claims.email) {
    throw new HttpError(403, "An email-authenticated account is required to accept a co-parent invitation.");
  }
  if (!claims.emailVerified) {
    throw new HttpError(403, "Please verify your email address before accepting a co-parent invitation.");
  }

  const admin = getSupabaseAdmin();
  const { data, error } = await admin.rpc("accept_co_parent_invite_tx", {
    p_actor_uid: claims.uid,
    p_actor_email: claims.email,
    p_invitation_id: invitationId,
  });
  if (error) throw new Error(error.message);
  return data as Record<string, unknown>;
});
