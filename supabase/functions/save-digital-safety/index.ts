import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { isValidUuid, sanitizeBoundedText } from "../_shared/security.ts";

const ALLOWED_PLATFORMS = new Set([
  "youtube",
  "instagram",
  "facebook",
  "whatsapp",
  "snapchat",
  "tiktok",
  "telegram",
  "browsers",
]);
const ALLOWED_MODES = new Set(["OFF", "STANDARD", "STRICT"]);
const DOMAIN_REGEX = /^(?!-)[a-z0-9-]+(\.[a-z0-9-]+)+$/i;

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`digital_safety:${claims.uid}`, 40, 3600);
  const admin = getSupabaseAdmin();

  const { data: user } = await admin
    .from("users")
    .select("family_id, role, revoked")
    .eq("firebase_uid", claims.uid)
    .maybeSingle();

  if (!user || user.revoked || !user.family_id || (user.role !== "PRIMARY_PARENT" && user.role !== "CO_PARENT")) {
    throw new HttpError(403, "Only authorized parents can manage digital safety policies.");
  }
  const familyId = String(user.family_id);
  const childId = body.childId;
  if (!isValidUuid(childId)) {
    throw new HttpError(400, "Invalid childId.");
  }

  const { data: child } = await admin
    .from("children")
    .select("id")
    .eq("id", childId)
    .eq("family_id", familyId)
    .maybeSingle();
  if (!child) throw new HttpError(404, "Child not found in family.");

  if (body.platformKey !== undefined) {
    const platformKey = String(body.platformKey).toLowerCase();
    if (!ALLOWED_PLATFORMS.has(platformKey)) {
      throw new HttpError(400, "Unsupported platformKey.");
    }
    const mode = ALLOWED_MODES.has(String(body.safeBrowsingMode ?? "STANDARD").toUpperCase())
      ? String(body.safeBrowsingMode ?? "STANDARD").toUpperCase()
      : "STANDARD";
    const dailyLimit =
      typeof body.dailyLimitMinutes === "number" && body.dailyLimitMinutes >= 0 && body.dailyLimitMinutes <= 1440
        ? Math.floor(body.dailyLimitMinutes)
        : null;

    const { error } = await admin.from("digital_safety_policies").upsert(
      {
        family_id: familyId,
        child_id: childId,
        platform_key: platformKey,
        enabled: body.enabled !== false,
        safe_browsing_mode: mode,
        daily_limit_minutes: dailyLimit,
        notes: sanitizeBoundedText(body.notes, 200, ""),
        updated_at: new Date().toISOString(),
      },
      { onConflict: "child_id,platform_key" }
    );
    if (error) throw new Error(error.message);
  }

  if (body.domain !== undefined) {
    const rawDomain = String(body.domain).trim().toLowerCase().replace(/^https?:\/\//, "").split("/")[0];
    if (!rawDomain || rawDomain.length > 253 || !DOMAIN_REGEX.test(rawDomain)) {
      throw new HttpError(400, "Enter a valid domain name (e.g., example.com).");
    }
    const action = String(body.action ?? "BLOCK").toUpperCase();
    if (action !== "ALLOW" && action !== "BLOCK") {
      throw new HttpError(400, "action must be ALLOW or BLOCK.");
    }
    const { error } = await admin.from("web_filter_rules").upsert(
      {
        family_id: familyId,
        child_id: childId,
        domain: rawDomain,
        action,
      },
      { onConflict: "child_id,domain" }
    );
    if (error) throw new Error(error.message);
  }

  await admin.from("audit_logs").insert({
    family_id: familyId,
    actor_uid: claims.uid,
    actor_role: user.role,
    action: "DIGITAL_SAFETY_UPDATED",
    target_id: childId,
    details: body.domain ? `Web rule ${body.action ?? "BLOCK"}: ${body.domain}` : `Platform policy: ${body.platformKey}`,
  });

  return { ok: true };
});
