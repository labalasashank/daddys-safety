# Security Architecture

For vulnerability disclosure instructions, see the root [SECURITY.md](../SECURITY.md).

## Hybrid Trust Model (Firebase Spark + Supabase Free)

```
Android App (Parent or Kids)
   │  Authorization: Bearer <Firebase RS256 ID Token>
   ▼
Supabase Edge Functions (verify_jwt = false at gateway; custom JWKS verification)
   │  1. Cryptographically verifies RS256 signature via Google JWKS
   │  2. Pins exact iss, aud ("daddys-safety"), exp, iat, and sub
   │  3. Enforces rate limits (check_rate_limit_tx)
   │  4. Loads caller role & family_id strictly from PostgreSQL `users` table
   ▼
Supabase PostgreSQL (RLS enabled; direct client writes revoked)
```

## Key Safeguards

- **Single source of truth:** All authoritative records live in Supabase PostgreSQL. Cloud Firestore is locked default-deny (`allow read, write: if false`).
- **Role-based access control:** Transactions enforce 1 `PRIMARY_PARENT`, max 1 `CO_PARENT` (`email_verified === true` enforced on invitation acceptance), and max 3 active `CHILD` devices.
- **Sibling isolation:** Child accounts can only access their own `child_id` and `device_id` records across `get-family-state`, `ack-device-command`, and `send-session-signal`.
- **QR pairing security:** CSPRNG token → SHA-256 hash stored server-side, 10-minute TTL (clamped 60–600s), single-use atomic consumption, constant-time hash comparison.
- **No secrets in APKs:** `SupabaseConfigValidator` actively rejects `service_role` / `sb_secret_` keys at runtime in Android clients.
- **No covert surveillance:** Covert camera, mic, call recording, hidden SMS interception, and encrypted-chat scraping are strictly excluded.

## Known Hardening Items

- `record-device-heartbeat` accepts client-reported `isDeviceOwner` (Play Integrity attestation is not yet integrated; Android OS still enforces `DevicePolicyManager` locally).
- `ACCESS_BACKGROUND_LOCATION` is declared in `app-kids/src/main/AndroidManifest.xml` without continuous background polling enabled yet — remove or complete prominent Play disclosure prior to Play Store submission.
