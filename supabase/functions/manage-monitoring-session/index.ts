import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { isValidUuid } from "../_shared/security.ts";
import { sendFcmMessages } from "../_shared/fcm.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`session:${claims.uid}`, 20, 600);

  const action = String(body.action ?? "").toUpperCase();
  const admin = getSupabaseAdmin();
  const { data: userRow } = await admin
    .from("users")
    .select("family_id, role, child_id, device_id, revoked")
    .eq("firebase_uid", claims.uid)
    .maybeSingle();

  if (!userRow || userRow.revoked || !userRow.family_id) {
    throw new HttpError(403, "Caller is not an active family member.");
  }

  if (action === "REQUEST") {
    if (!["PRIMARY_PARENT", "CO_PARENT"].includes(String(userRow.role))) {
      throw new HttpError(403, "Only parents can send monitoring session requests.");
    }
    const childId = body.childId;
    const deviceId = body.deviceId;
    const type = body.type === "VIDEO_AUDIO_CALL" ? "VIDEO_AUDIO_CALL" : "SCREEN_SHARE";
    if (!isValidUuid(childId) || !isValidUuid(deviceId)) {
      throw new HttpError(400, "Invalid childId or deviceId.");
    }

    const { data: inserted, error } = await admin
      .from("monitoring_sessions")
      .insert({
        family_id: userRow.family_id,
        child_id: childId,
        device_id: deviceId,
        requested_by_uid: claims.uid,
        type,
        state: "REQUESTED",
      })
      .select("id, state")
      .single();
    if (error) throw new HttpError(500, "Failed to create session request.");

    await admin.from("audit_logs").insert({
      family_id: userRow.family_id,
      actor_uid: claims.uid,
      actor_role: userRow.role,
      action: "MONITORING_SESSION_REQUESTED",
      target_id: inserted.id,
      details: `Requested child-approved ${type} session.`,
    });

    const { data: dev } = await admin
      .from("devices")
      .select("fcm_token")
      .eq("id", deviceId)
      .eq("family_id", userRow.family_id)
      .maybeSingle();
    if (dev?.fcm_token) {
      await sendFcmMessages(
        [String(dev.fcm_token)],
        "Screen Share Request",
        "Your parent requested a visible session. Open Safety Status to Approve or Decline.",
        { type: "SESSION_REQUEST", sessionId: String(inserted.id) }
      );
    }

    return { sessionId: inserted.id, state: inserted.state };
  }

  const sessionId = body.sessionId;
  if (!isValidUuid(sessionId)) {
    throw new HttpError(400, "Invalid sessionId.");
  }

  const { data: session } = await admin
    .from("monitoring_sessions")
    .select("id, family_id, child_id, state")
    .eq("id", sessionId)
    .maybeSingle();

  if (!session || session.family_id !== userRow.family_id) {
    throw new HttpError(404, "Session not found.");
  }

  // Enforce explicit child approval: parents can NEVER accept or activate capture!
  if (["ACCEPT", "REJECT", "ACTIVATE"].includes(action)) {
    if (userRow.role !== "CHILD" || userRow.child_id !== session.child_id) {
      throw new HttpError(403, "Only the child device can approve, reject, or start a visible session.");
    }
  }

  let nextState: string | null = null;
  if (action === "ACCEPT" && session.state === "REQUESTED") nextState = "ACCEPTED";
  if (action === "REJECT" && session.state === "REQUESTED") nextState = "REJECTED";
  if (action === "ACTIVATE" && session.state === "ACCEPTED") nextState = "ACTIVE";
  if (action === "END" && ["REQUESTED", "ACCEPTED", "ACTIVE"].includes(String(session.state))) nextState = "ENDED";

  if (!nextState) {
    throw new HttpError(409, `Invalid session transition (${session.state} -> ${action}).`);
  }

  const updatePayload: Record<string, unknown> = { state: nextState };
  if (nextState === "ENDED" || nextState === "REJECTED") {
    updatePayload.ended_at = new Date().toISOString();
  }

  const { error: updErr } = await admin
    .from("monitoring_sessions")
    .update(updatePayload)
    .eq("id", sessionId);
  if (updErr) throw new HttpError(500, "Failed to update session.");

  await admin.from("audit_logs").insert({
    family_id: userRow.family_id,
    actor_uid: claims.uid,
    actor_role: userRow.role,
    action: `MONITORING_SESSION_${nextState}`,
    target_id: sessionId,
    details: `Session moved to ${nextState}.`,
  });

  if (userRow.role === "CHILD" && ["ACCEPTED", "REJECTED", "ENDED"].includes(nextState)) {
    const { data: parentTokens } = await admin
      .from("parent_fcm_tokens")
      .select("fcm_token")
      .eq("family_id", userRow.family_id);
    const tokens = (parentTokens ?? []).map((r) => String(r.fcm_token ?? "")).filter((t) => t.length > 20);
    if (tokens.length > 0) {
      await sendFcmMessages(
        tokens,
        "Monitoring Session Updated",
        `Child moved the visible session to ${nextState}.`,
        { type: "SESSION_UPDATED", sessionId: String(sessionId), state: nextState }
      );
    }
  }

  return { sessionId, state: nextState };
});
