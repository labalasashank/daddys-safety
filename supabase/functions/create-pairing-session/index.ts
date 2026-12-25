import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import {
  isValidSha256Hex,
  isValidUuid,
  resolvePairingTtlSeconds,
  sanitizeBoundedText,
} from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`create_pair:${claims.uid}`, 10, 600);

  const familyId = body.familyId;
  const tokenHash = body.tokenHash;
  if (!isValidUuid(familyId)) {
    throw new HttpError(400, "Invalid familyId.");
  }
  if (!isValidSha256Hex(tokenHash)) {
    throw new HttpError(400, "Invalid SHA-256 token hash.");
  }

  const targetChildName = sanitizeBoundedText(body.targetChildName, 50, "Child Device");
  const ttlSeconds = resolvePairingTtlSeconds(body.ttlMs);

  const admin = getSupabaseAdmin();
  const { data, error } = await admin.rpc("create_pairing_session_tx", {
    p_actor_uid: claims.uid,
    p_family_id: familyId,
    p_token_hash: tokenHash,
    p_target_child_name: targetChildName,
    p_ttl_seconds: ttlSeconds,
  });
  if (error) throw new Error(error.message);
  return data as Record<string, unknown>;
});
