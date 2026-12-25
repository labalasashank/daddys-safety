import { HttpError, verifyFirebaseRequest } from "./firebaseAuth.ts";
import { VerifiedFirebaseClaims, mapRpcErrorToHttpStatus } from "./security.ts";

const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};

export function jsonResponse(status: number, body: Record<string, unknown>): Response {
  return new Response(JSON.stringify(body), { status, headers: CORS_HEADERS });
}

export function serveAuthedPost(
  handler: (
    req: Request,
    claims: VerifiedFirebaseClaims,
    body: Record<string, unknown>
  ) => Promise<Record<string, unknown>>
): void {
  Deno.serve(async (req: Request) => {
    if (req.method === "OPTIONS") {
      return new Response("ok", { headers: CORS_HEADERS });
    }
    if (req.method !== "POST") {
      return jsonResponse(405, { error: "Method not allowed. Use POST." });
    }

    try {
      const claims = await verifyFirebaseRequest(req);
      let body: Record<string, unknown> = {};
      try {
        const parsed = await req.json();
        if (parsed && typeof parsed === "object" && !Array.isArray(parsed)) {
          body = parsed as Record<string, unknown>;
        }
      } catch {
        throw new HttpError(400, "Invalid JSON request body.");
      }

      const result = await handler(req, claims, body);
      return jsonResponse(200, result);
    } catch (err) {
      if (err instanceof HttpError) {
        return jsonResponse(err.status, { error: err.message });
      }
      const message = err instanceof Error ? err.message : "Internal server error.";
      const status = mapRpcErrorToHttpStatus(message);
      return jsonResponse(status, { error: message });
    }
  });
}
