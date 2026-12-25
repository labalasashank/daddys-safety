import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { getEnabledParentFcmTokens, ParentPrefColumn, sendFcmMessages } from "../_shared/fcm.ts";
import { sanitizeBoundedText } from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`notify:${claims.uid}`, 20, 600);

  const category = sanitizeBoundedText(body.category, 40, "SAFETY_ALERT");
  const title = sanitizeBoundedText(body.title, 100);
  const messageBody = sanitizeBoundedText(body.body, 300);
  if (!title || !messageBody) {
    throw new HttpError(400, "title and body are required.");
  }

  const admin = getSupabaseAdmin();
  // Resolve caller's family strictly from server-side users table (never from request body).
  const { data: userRow, error: userErr } = await admin
    .from("users")
    .select("family_id, role, child_id, revoked")
    .eq("firebase_uid", claims.uid)
    .maybeSingle();

  if (userErr || !userRow || userRow.revoked || !userRow.family_id) {
    throw new HttpError(403, "Caller is not an active family member.");
  }

  const familyId = userRow.family_id as string;
  const childId = (userRow.child_id as string | null) ?? null;

  const prefColumn: ParentPrefColumn =
    category.includes("SOS") ? "sos_enabled"
    : category.includes("GEOFENCE") ? "geofence_enabled"
    : category.includes("SCREEN") || category.includes("BEDTIME") ? "screen_time_enabled"
    : category.includes("REQUEST") ? "requests_enabled"
    : "device_status_enabled";

  const tokens = await getEnabledParentFcmTokens(admin, familyId, prefColumn);

  const fcmResult = await sendFcmMessages(tokens, title, messageBody, {
    familyId,
    category,
    senderRole: String(userRow.role),
  });

  const deliveryStatus = fcmResult.sent > 0
    ? "SENT"
    : fcmResult.skippedReason || (fcmResult.failed > 0 ? "FAILED" : "STORED");

  const { data: inserted, error: insErr } = await admin
    .from("notifications")
    .insert({
      family_id: familyId,
      child_id: childId,
      category,
      title,
      body: messageBody,
      delivery_status: deliveryStatus,
    })
    .select("id")
    .single();

  if (insErr) throw new HttpError(500, "Failed to record notification.");

  return {
    notificationId: inserted.id,
    deliveryStatus,
    sentCount: fcmResult.sent,
    failedCount: fcmResult.failed,
  };
});
