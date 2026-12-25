import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { isValidEmail, isValidUuid } from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`invite_cp:${claims.uid}`, 5, 3600);

  const familyId = body.familyId;
  const email = typeof body.email === "string" ? body.email.trim().toLowerCase() : "";
  if (!isValidUuid(familyId)) {
    throw new HttpError(400, "Invalid familyId.");
  }
  if (!isValidEmail(email)) {
    throw new HttpError(400, "Provide a valid co-parent email address.");
  }

  const admin = getSupabaseAdmin();
  const { data, error } = await admin.rpc("invite_co_parent_tx", {
    p_actor_uid: claims.uid,
    p_family_id: familyId,
    p_email: email,
  });
  if (error) throw new Error(error.message);
  return data as Record<string, unknown>;
});
