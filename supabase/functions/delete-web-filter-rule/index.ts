import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { isValidUuid } from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`del_web:${claims.uid}`, 40, 3600);
  const admin = getSupabaseAdmin();
  const { data: user } = await admin
    .from("users")
    .select("family_id, role, revoked")
    .eq("firebase_uid", claims.uid)
    .maybeSingle();

  if (!user || user.revoked || !user.family_id || (user.role !== "PRIMARY_PARENT" && user.role !== "CO_PARENT")) {
    throw new HttpError(403, "Only authorized parents can delete web filter rules.");
  }
  const ruleId = body.ruleId;
  if (!isValidUuid(ruleId)) throw new HttpError(400, "Invalid ruleId.");

  const { error } = await admin
    .from("web_filter_rules")
    .delete()
    .eq("id", ruleId)
    .eq("family_id", String(user.family_id));
  if (error) throw new Error(error.message);

  return { ok: true };
});
