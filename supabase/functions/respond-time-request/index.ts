import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { isValidUuid } from "../_shared/security.ts";
import { sendFcmMessages } from "../_shared/fcm.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`time_resp:${claims.uid}`, 20, 600);

  const requestId = body.requestId;
  const approve = Boolean(body.approve);
  if (!isValidUuid(requestId)) {
    throw new HttpError(400, "Invalid requestId.");
  }

  const admin = getSupabaseAdmin();
  const { data: userRow } = await admin
    .from("users")
    .select("family_id, role, revoked")
    .eq("firebase_uid", claims.uid)
    .maybeSingle();

  if (!userRow || userRow.revoked || !userRow.family_id || !["PRIMARY_PARENT", "CO_PARENT"].includes(String(userRow.role))) {
    throw new HttpError(403, "Only authorized parents can respond to time requests.");
  }

  const { data: reqRow } = await admin
    .from("time_requests")
    .select("id, family_id, child_id, requested_minutes, status")
    .eq("id", requestId)
    .maybeSingle();

  if (!reqRow || reqRow.family_id !== userRow.family_id) {
    throw new HttpError(404, "Time request not found.");
  }
  if (reqRow.status !== "PENDING") {
    throw new HttpError(409, "Time request has already been answered.");
  }

  const newStatus = approve ? "APPROVED" : "DENIED";
  const { error: updErr } = await admin
    .from("time_requests")
    .update({ status: newStatus, responded_by_uid: claims.uid, responded_at: new Date().toISOString() })
    .eq("id", requestId)
    .eq("status", "PENDING");
  if (updErr) throw new HttpError(500, "Failed to update time request.");

  if (approve) {
    const { data: policy } = await admin
      .from("screen_time_policies")
      .select("daily_limit_minutes")
      .eq("child_id", reqRow.child_id)
      .maybeSingle();
    const nextLimit = Math.min(1440, Number(policy?.daily_limit_minutes ?? 120) + Number(reqRow.requested_minutes));
    await admin.from("screen_time_policies").upsert({
      child_id: reqRow.child_id,
      family_id: reqRow.family_id,
      daily_limit_minutes: nextLimit,
      updated_by_uid: claims.uid,
      updated_at: new Date().toISOString(),
    });
  }

  await admin.from("audit_logs").insert({
    family_id: reqRow.family_id,
    actor_uid: claims.uid,
    actor_role: userRow.role,
    action: approve ? "TIME_REQUEST_APPROVED" : "TIME_REQUEST_DENIED",
    target_id: requestId,
    details: `${newStatus} +${reqRow.requested_minutes}m request.`,
  });

  const { data: childDevices } = await admin
    .from("devices")
    .select("fcm_token")
    .eq("family_id", reqRow.family_id)
    .eq("child_id", reqRow.child_id)
    .is("revoked_at", null);
  const childTokens = (childDevices ?? [])
    .map((d) => String(d.fcm_token ?? ""))
    .filter((t) => t.length > 20);
  if (childTokens.length > 0) {
    await sendFcmMessages(
      childTokens,
      approve ? "Extra Time Approved" : "Time Request Denied",
      approve
        ? `Your parent approved +${reqRow.requested_minutes} minutes.`
        : `Your parent declined the +${reqRow.requested_minutes}m request.`,
      { type: "SYNC_NOW", command: `TIME_REQUEST_${newStatus}`, requestId: String(requestId) }
    );
  }

  return { requestId, status: newStatus };
});
