import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { sanitizeBoundedText } from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`fcm:${claims.uid}`, 10, 600);

  const fcmToken = sanitizeBoundedText(body.fcmToken, 4096);
  if (fcmToken.length < 20) {
    throw new HttpError(400, "Valid FCM token is required.");
  }

  const admin = getSupabaseAdmin();
  const { data: userRow } = await admin
    .from("users")
    .select("family_id, role, revoked")
    .eq("firebase_uid", claims.uid)
    .maybeSingle();

  if (!userRow || userRow.revoked || !userRow.family_id || !["PRIMARY_PARENT", "CO_PARENT"].includes(String(userRow.role))) {
    throw new HttpError(403, "Only active parents can register parent FCM tokens.");
  }

  const { error } = await admin.from("parent_fcm_tokens").upsert({
    firebase_uid: claims.uid,
    family_id: userRow.family_id,
    fcm_token: fcmToken,
    updated_at: new Date().toISOString(),
  });
  if (error) throw new HttpError(500, "Failed to register FCM token.");
  return { ok: true };
});
