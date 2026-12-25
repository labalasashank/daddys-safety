import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import {
  isValidPackageName,
  isValidUuid,
  sanitizeBoundedText,
  sanitizeMinuteOfDay,
} from "../_shared/security.ts";
import { sendFcmMessages } from "../_shared/fcm.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`policy:${claims.uid}`, 30, 600);

  const familyId = body.familyId;
  const childId = body.childId;
  if (!isValidUuid(familyId) || !isValidUuid(childId)) {
    throw new HttpError(400, "Invalid familyId or childId.");
  }

  const dailyLimit = Number(body.dailyLimitMinutes ?? 120);
  const warningThreshold = Number(body.warningThresholdMinutes ?? 15);
  if (!Number.isInteger(dailyLimit) || dailyLimit < 15 || dailyLimit > 1440) {
    throw new HttpError(400, "dailyLimitMinutes must be an integer between 15 and 1440.");
  }
  if (!Number.isInteger(warningThreshold) || warningThreshold < 0 || warningThreshold > 120) {
    throw new HttpError(400, "warningThresholdMinutes must be an integer between 0 and 120.");
  }

  const rawRestrictions = Array.isArray(body.appRestrictions) ? body.appRestrictions : [];
  const restrictions = rawRestrictions.slice(0, 100).map((item) => {
    const obj = item as Record<string, unknown>;
    if (!isValidPackageName(obj.packageName)) {
      throw new HttpError(400, `Invalid packageName: ${String(obj.packageName)}`);
    }
    const perAppLimit =
      obj.dailyLimitMinutes === null || obj.dailyLimitMinutes === undefined
        ? null
        : Number(obj.dailyLimitMinutes);
    if (perAppLimit !== null && (!Number.isInteger(perAppLimit) || perAppLimit < 1 || perAppLimit > 1440)) {
      throw new HttpError(400, "App dailyLimitMinutes must be 1–1440.");
    }
    return {
      packageName: obj.packageName,
      allowed: obj.allowed !== false,
      dailyLimitMinutes: perAppLimit,
      scheduleLabel: sanitizeBoundedText(obj.scheduleLabel, 60) || null,
    };
  });

  const admin = getSupabaseAdmin();
  const { data, error } = await admin.rpc("update_device_policy_tx", {
    p_actor_uid: claims.uid,
    p_family_id: familyId,
    p_child_id: childId,
    p_daily_limit_minutes: dailyLimit,
    p_warning_threshold_minutes: warningThreshold,
    p_study_start_minute: sanitizeMinuteOfDay(body.studyStartMinute),
    p_study_end_minute: sanitizeMinuteOfDay(body.studyEndMinute),
    p_bedtime_start_minute: sanitizeMinuteOfDay(body.bedtimeStartMinute),
    p_bedtime_end_minute: sanitizeMinuteOfDay(body.bedtimeEndMinute),
    p_app_restrictions: restrictions,
  });
  if (error) throw new Error(error.message);

  // Persist optional M3 break reminder & parent override fields when supplied.
  const breakInterval =
    typeof body.breakIntervalMinutes === "number" && body.breakIntervalMinutes >= 0 && body.breakIntervalMinutes <= 240
      ? Math.floor(body.breakIntervalMinutes)
      : undefined;
  const breakDuration =
    typeof body.breakDurationMinutes === "number" && body.breakDurationMinutes >= 0 && body.breakDurationMinutes <= 60
      ? Math.floor(body.breakDurationMinutes)
      : undefined;
  const overrideActive = typeof body.overrideActive === "boolean" ? body.overrideActive : undefined;

  if (breakInterval !== undefined || breakDuration !== undefined || overrideActive !== undefined) {
    const patch: Record<string, unknown> = {};
    if (breakInterval !== undefined) patch.break_interval_minutes = breakInterval;
    if (breakDuration !== undefined) patch.break_duration_minutes = breakDuration;
    if (overrideActive !== undefined) patch.override_active = overrideActive;
    const { error: patchErr } = await admin
      .from("screen_time_policies")
      .update(patch)
      .eq("child_id", childId)
      .eq("family_id", familyId);
    if (patchErr) throw new HttpError(500, "Failed to update break/override policy settings.");
  }

  // Notify active child devices immediately so updated limits/suspensions sync without waiting up to 1 hour.
  const { data: childDevices } = await admin
    .from("devices")
    .select("fcm_token")
    .eq("family_id", familyId)
    .eq("child_id", childId)
    .is("revoked_at", null);
  const childTokens = (childDevices ?? [])
    .map((d) => String(d.fcm_token ?? ""))
    .filter((t) => t.length > 20);
  if (childTokens.length > 0) {
    await sendFcmMessages(
      childTokens,
      "Safety Policy Updated",
      `Daily limit is now ${dailyLimit} min. Syncing rules now.`,
      { type: "SYNC_NOW", command: "POLICY_UPDATED", childId: String(childId) }
    );
  }

  return data as Record<string, unknown>;
});
