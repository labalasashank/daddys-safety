import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { isValidUuid } from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`sos_cancel:${claims.uid}`, 10, 300);

  const eventId = body.eventId;
  if (!isValidUuid(eventId)) {
    throw new HttpError(400, "Invalid eventId.");
  }

  const admin = getSupabaseAdmin();
  const { data: device } = await admin
    .from("devices")
    .select("id, family_id, child_id, revoked_at")
    .eq("child_auth_uid", claims.uid)
    .maybeSingle();

  if (!device || device.revoked_at) {
    throw new HttpError(403, "Caller is not an active enrolled child device.");
  }

  const { error } = await admin
    .from("emergency_events")
    .update({ cancelled_at: new Date().toISOString(), delivery_status: "CANCELLED" })
    .eq("id", eventId)
    .eq("device_id", device.id);

  if (error) throw new HttpError(500, "Failed to cancel SOS event.");

  await admin.from("notifications").insert({
    family_id: device.family_id,
    child_id: device.child_id,
    category: "SOS_CANCELLED",
    title: "SOS Cancelled",
    body: "The child marked the Emergency SOS activation as accidental.",
    delivery_status: "RECORDED",
  });

  return { cancelled: true, eventId };
});
