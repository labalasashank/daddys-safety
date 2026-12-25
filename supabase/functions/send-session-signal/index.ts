import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { isValidUuid } from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`signal:${claims.uid}`, 60, 60);
  const admin = getSupabaseAdmin();
  const { data: user } = await admin
    .from("users")
    .select("family_id, child_id, role, revoked")
    .eq("firebase_uid", claims.uid)
    .maybeSingle();

  if (!user || user.revoked || !user.family_id) {
    throw new HttpError(403, "Not authorized.");
  }

  const sessionId = body.sessionId;
  const signalType = String(body.signalType ?? "").toUpperCase();
  const payloadJson = typeof body.payloadJson === "string" ? body.payloadJson : "";
  if (!isValidUuid(sessionId) || !["OFFER", "ANSWER", "ICE"].includes(signalType) || !payloadJson || payloadJson.length > 16000) {
    throw new HttpError(400, "Invalid signaling payload.");
  }

  const { data: session } = await admin
    .from("monitoring_sessions")
    .select("id, family_id, child_id, state")
    .eq("id", sessionId)
    .eq("family_id", String(user.family_id))
    .maybeSingle();
  if (!session) throw new HttpError(404, "Session not found.");

  // Enforce sibling isolation for child accounts.
  if (user.role === "CHILD" && String(user.child_id ?? "") !== String(session.child_id)) {
    throw new HttpError(403, "Not authorized for this child's monitoring session.");
  }

  const { error } = await admin.from("session_signals").insert({
    session_id: sessionId,
    family_id: String(user.family_id),
    sender_uid: claims.uid,
    signal_type: signalType,
    payload_json: payloadJson,
  });
  if (error) throw new Error(error.message);
  return { ok: true };
});
