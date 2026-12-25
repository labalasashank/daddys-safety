import { createRemoteJWKSet, jwtVerify } from "https://deno.land/x/jose@v5.9.6/index.ts";
import {
  FIREBASE_ISSUER,
  FIREBASE_JWKS_URL,
  FIREBASE_PROJECT_ID,
  VerifiedFirebaseClaims,
  extractBearerToken,
  validateFirebaseClaims,
} from "./security.ts";

const jwks = createRemoteJWKSet(new URL(FIREBASE_JWKS_URL));

export class HttpError extends Error {
  constructor(
    public readonly status: number,
    message: string
  ) {
    super(message);
  }
}

/**
 * Cryptographically verifies a Firebase ID token using Google's official JWKS
 * and enforces exact issuer, audience, expiry, issued-at, and subject claims.
 * Never trusts any user ID supplied in the request body.
 */
export async function verifyFirebaseRequest(req: Request): Promise<VerifiedFirebaseClaims> {
  const token = extractBearerToken(req.headers.get("Authorization"));
  if (!token) {
    throw new HttpError(401, "Missing Authorization: Bearer <Firebase ID token> header.");
  }

  const expectedProjectId = Deno.env.get("FIREBASE_PROJECT_ID") || FIREBASE_PROJECT_ID;
  const expectedIssuer =
    expectedProjectId === FIREBASE_PROJECT_ID
      ? FIREBASE_ISSUER
      : `https://securetoken.google.com/${expectedProjectId}`;

  let payload: Record<string, unknown>;
  try {
    const verified = await jwtVerify(token, jwks, {
      algorithms: ["RS256"],
      issuer: expectedIssuer,
      audience: expectedProjectId,
    });
    payload = verified.payload as Record<string, unknown>;
  } catch {
    throw new HttpError(401, "Invalid or expired Firebase ID token.");
  }

  const nowEpochSec = Math.floor(Date.now() / 1000);
  const check = validateFirebaseClaims(payload, nowEpochSec, expectedProjectId);
  if (!check.ok) {
    throw new HttpError(401, check.reason);
  }
  return check.claims;
}
