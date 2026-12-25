import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { sanitizeBoundedText } from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`create_family:${claims.uid}`, 5, 3600);

  const familyName = sanitizeBoundedText(body.familyName, 60);
  if (familyName.length < 2) {
    throw new HttpError(400, "Family name must be 2–60 characters.");
  }

  const admin = getSupabaseAdmin();
  const { data, error } = await admin.rpc("create_family_tx", {
    p_actor_uid: claims.uid,
    p_email: claims.email,
    p_display_name: claims.displayName,
    p_family_name: familyName,
  });
  if (error) throw new Error(error.message);
  return data as Record<string, unknown>;
});
