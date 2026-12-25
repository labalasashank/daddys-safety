import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { isValidUuid } from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`notif_read:${claims.uid}`, 60, 600);
  const admin = getSupabaseAdmin();
  const { data: user } = await admin
    .from("users")
    .select("family_id, role, revoked")
    .eq("firebase_uid", claims.uid)
    .maybeSingle();

  if (!user || user.revoked || !user.family_id || (user.role !== "PRIMARY_PARENT" && user.role !== "CO_PARENT")) {
    throw new HttpError(403, "Only authorized parents can mark alerts read.");
  }
  const familyId = String(user.family_id);

  if (body.markAll === true) {
    const { error } = await admin
      .from("notifications")
      .update({ read: true })
      .eq("family_id", familyId)
      .eq("read", false);
    if (error) throw new Error(error.message);
    return { ok: true };
  }

  const notificationId = body.notificationId;
  if (!isValidUuid(notificationId)) throw new HttpError(400, "Invalid notificationId.");

  const { error } = await admin
    .from("notifications")
    .update({ read: true })
    .eq("id", notificationId)
    .eq("family_id", familyId);
  if (error) throw new Error(error.message);
  return { ok: true };
});
