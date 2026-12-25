import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { clientIpHash, enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import {
  isValidSha256Hex,
  isValidUuid,
  sanitizeApiLevel,
  sanitizeBoundedText,
  timingSafeSha256Equals,
} from "../_shared/security.ts";

serveAuthedPost(async (req, claims, body) => {
  // Dual rate limit by caller UID and hashed client IP to stop pairing token brute-force.
  await enforceRateLimit(`pair_uid:${claims.uid}`, 5, 600);
  await enforceRateLimit(`pair_ip:${clientIpHash(req)}`, 15, 600);

  const sessionId = body.sessionId;
  const familyId = body.familyId;
  const tokenHash = body.tokenHash;
  if (!isValidUuid(sessionId) || !isValidUuid(familyId) || !isValidSha256Hex(tokenHash)) {
    throw new HttpError(400, "Invalid or incomplete pairing credentials.");
  }

  const admin = getSupabaseAdmin();
  // Pre-verify token hash in constant time before calling transactional RPC.
  const { data: sessionRow, error: fetchErr } = await admin
    .from("pairing_sessions")
    .select("token_hash, family_id")
    .eq("id", sessionId)
    .maybeSingle();

  if (fetchErr) throw new HttpError(500, "Failed to verify pairing session.");
  if (!sessionRow || sessionRow.family_id !== familyId) {
    throw new HttpError(404, "Pairing session not found.");
  }
  if (!timingSafeSha256Equals(String(sessionRow.token_hash), tokenHash)) {
    throw new HttpError(403, "Invalid pairing token.");
  }

  const { data, error } = await admin.rpc("consume_pairing_token_tx", {
    p_actor_uid: claims.uid,
    p_session_id: sessionId,
    p_family_id: familyId,
    p_token_hash: tokenHash,
    p_device_name: sanitizeBoundedText(body.deviceName, 80, "Android Device"),
    p_manufacturer: sanitizeBoundedText(body.manufacturer, 60),
    p_model: sanitizeBoundedText(body.model, 80),
    p_android_api_level: sanitizeApiLevel(body.androidApiLevel),
    p_app_version: sanitizeBoundedText(body.appVersion, 40),
    p_is_device_owner: Boolean(body.isDeviceOwner),
  });
  if (error) throw new Error(error.message);
  return data as Record<string, unknown>;
});
