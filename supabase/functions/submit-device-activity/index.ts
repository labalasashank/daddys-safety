import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { isValidDateKey, isValidPackageName, sanitizeBoundedText } from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  // Max 10 batched activity uploads per hour per device.
  await enforceRateLimit(`activity:${claims.uid}`, 10, 3600);

  const dateKey = body.dateKey;
  if (!isValidDateKey(dateKey)) {
    throw new HttpError(400, "dateKey must use YYYY-MM-DD format.");
  }

  const rawEntries = Array.isArray(body.entries) ? body.entries : null;
  if (!rawEntries || rawEntries.length === 0) {
    throw new HttpError(400, "entries must be a non-empty array.");
  }

  const entries = rawEntries.slice(0, 150).map((item) => {
    const obj = item as Record<string, unknown>;
    if (!isValidPackageName(obj.packageName)) {
      throw new HttpError(400, `Invalid packageName: ${String(obj.packageName)}`);
    }
    const fg = Number(obj.foregroundMillis ?? 0);
    if (!Number.isFinite(fg) || fg < 0 || fg > 86_400_000) {
      throw new HttpError(400, "foregroundMillis must be between 0 and 86400000.");
    }
    return {
      packageName: obj.packageName,
      appLabel: sanitizeBoundedText(obj.appLabel, 80),
      foregroundMillis: Math.floor(fg),
    };
  });

  const admin = getSupabaseAdmin();
  const { data, error } = await admin.rpc("submit_device_activity_tx", {
    p_actor_uid: claims.uid,
    p_date_key: dateKey,
    p_entries: entries,
  });
  if (error) throw new Error(error.message);
  return data as Record<string, unknown>;
});
