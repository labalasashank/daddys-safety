import { createClient, SupabaseClient } from "https://esm.sh/@supabase/supabase-js@2.49.1";
import { HttpError } from "./firebaseAuth.ts";

let cachedClient: SupabaseClient | null = null;

/**
 * Server-side Supabase client authenticated with SUPABASE_SERVICE_ROLE_KEY.
 * This secret MUST NEVER be shipped in Android APKs or committed to Git.
 */
export function getSupabaseAdmin(): SupabaseClient {
  if (cachedClient) {
    return cachedClient;
  }
  const url = Deno.env.get("SUPABASE_URL");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!url || !serviceRoleKey) {
    throw new HttpError(500, "Server Supabase credentials are not configured.");
  }
  cachedClient = createClient(url, serviceRoleKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });
  return cachedClient;
}

export async function enforceRateLimit(
  bucketKey: string,
  maxHits: number,
  windowSeconds: number
): Promise<void> {
  const admin = getSupabaseAdmin();
  const { data, error } = await admin.rpc("check_rate_limit_tx", {
    p_bucket_key: bucketKey,
    p_max_hits: maxHits,
    p_window_seconds: windowSeconds,
  });
  if (error) {
    throw new HttpError(500, "Rate limit check failed.");
  }
  if (data !== true) {
    throw new HttpError(429, "Too many requests. Please wait before trying again.");
  }
}

export function clientIpHash(req: Request): string {
  const raw = req.headers.get("x-forwarded-for")?.split(",")[0]?.trim() || "unknown";
  // Lightweight non-reversible bucket tag (keeps raw IPs out of rate_limits table).
  let h = 2166136261;
  for (let i = 0; i < raw.length; i++) {
    h ^= raw.charCodeAt(i);
    h = Math.imul(h, 16777619);
  }
  return (h >>> 0).toString(16);
}
