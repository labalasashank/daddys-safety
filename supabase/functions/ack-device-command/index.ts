import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { isValidUuid } from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`ack_cmd:${claims.uid}`, 30, 600);
  const admin = getSupabaseAdmin();
  const { data: user } = await admin
    .from("users")
    .select("family_id, device_id, role, revoked")
    .eq("firebase_uid", claims.uid)
    .maybeSingle();

  if (!user || user.revoked || !user.family_id || user.role !== "CHILD" || !user.device_id) {
    throw new HttpError(403, "Only enrolled child devices can acknowledge commands.");
  }
  const commandId = body.commandId;
  const status = String(body.status ?? "EXECUTED").toUpperCase();
  if (!isValidUuid(commandId) || !["EXECUTED", "UNSUPPORTED", "FAILED"].includes(status)) {
    throw new HttpError(400, "Invalid command acknowledgement.");
  }

  const { error } = await admin
    .from("device_commands")
    .update({ status, executed_at: new Date().toISOString() })
    .eq("id", commandId)
    .eq("family_id", String(user.family_id))
    .eq("device_id", String(user.device_id))
    .eq("status", "PENDING");
  if (error) throw new Error(error.message);
  return { ok: true };
});
