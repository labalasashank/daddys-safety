import { SignJWT, importPKCS8 } from "https://deno.land/x/jose@v5.9.6/index.ts";

interface ServiceAccount {
  project_id: string;
  client_email: string;
  private_key: string;
}

export interface FcmSendResult {
  sent: number;
  failed: number;
  skippedReason?: string;
}

/**
 * Sends FCM HTTP v1 push notifications using a Google Service Account stored
 * strictly in Supabase Edge Function Secret `FIREBASE_SERVICE_ACCOUNT_JSON`.
 * Works 100% free on Firebase Spark + Supabase Free (no Cloud Functions/Blaze).
 */
export async function sendFcmMessages(
  tokens: string[],
  title: string,
  body: string,
  data: Record<string, string>
): Promise<FcmSendResult> {
  const cleanTokens = tokens.filter((t) => typeof t === "string" && t.length > 20);
  if (cleanTokens.length === 0) {
    return { sent: 0, failed: 0, skippedReason: "NO_DEVICE_TOKENS" };
  }

  const rawJson = Deno.env.get("FIREBASE_SERVICE_ACCOUNT_JSON");
  if (!rawJson) {
    return {
      sent: 0,
      failed: 0,
      skippedReason: "FIREBASE_SERVICE_ACCOUNT_JSON_NOT_CONFIGURED",
    };
  }

  const sa = JSON.parse(rawJson) as ServiceAccount;
  const nowSec = Math.floor(Date.now() / 1000);
  const privateKey = await importPKCS8(sa.private_key, "RS256");

  const assertion = await new SignJWT({
    scope: "https://www.googleapis.com/auth/firebase.messaging",
  })
    .setProtectedHeader({ alg: "RS256", typ: "JWT" })
    .setIssuer(sa.client_email)
    .setSubject(sa.client_email)
    .setAudience("https://oauth2.googleapis.com/token")
    .setIssuedAt(nowSec)
    .setExpirationTime(nowSec + 3600)
    .sign(privateKey);

  const tokenResp = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  });
  if (!tokenResp.ok) {
    return { sent: 0, failed: cleanTokens.length, skippedReason: "OAUTH_TOKEN_EXCHANGE_FAILED" };
  }
  const { access_token: accessToken } = (await tokenResp.json()) as { access_token: string };

  let sent = 0;
  let failed = 0;
  const endpoint = `https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`;

  for (const token of cleanTokens) {
    const resp = await fetch(endpoint, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        message: {
          token,
          notification: { title, body },
          data,
        },
      }),
    });
    if (resp.ok) sent++;
    else failed++;
  }

  return { sent, failed };
}

export type ParentPrefColumn =
  | "sos_enabled"
  | "geofence_enabled"
  | "screen_time_enabled"
  | "device_status_enabled"
  | "requests_enabled";

/**
 * Returns parent FCM tokens filtered by each parent's notification_preferences.
 * Defaults to enabled when a parent has not customized preferences yet.
 */
export async function getEnabledParentFcmTokens(
  // deno-lint-ignore no-explicit-any
  admin: any,
  familyId: string,
  prefColumn: ParentPrefColumn
): Promise<string[]> {
  const { data: tokenRows } = await admin
    .from("parent_fcm_tokens")
    .select("firebase_uid, fcm_token")
    .eq("family_id", familyId);

  const tokens = (tokenRows ?? []) as Array<{ firebase_uid: string; fcm_token: string }>;
  if (tokens.length === 0) return [];

  const { data: prefRows } = await admin
    .from("notification_preferences")
    .select(`parent_uid, ${prefColumn}`)
    .eq("family_id", familyId);

  const disabledSet = new Set<string>();
  for (const row of (prefRows ?? []) as Array<Record<string, unknown>>) {
    if (row[prefColumn] === false && typeof row.parent_uid === "string") {
      disabledSet.add(row.parent_uid);
    }
  }

  return tokens
    .filter((r) => !disabledSet.has(String(r.firebase_uid)) && typeof r.fcm_token === "string" && r.fcm_token.length > 20)
    .map((r) => r.fcm_token);
}
