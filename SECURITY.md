# Security Policy

Daddy's Safety treats child privacy, family data isolation, and transparent device supervision as first-class engineering requirements.

## Supported Versions

| Version | Status |
|---|---|
| `main` (debug pre-release builds) | Active development |

## Reporting a Vulnerability

**Please do not report security vulnerabilities through public GitHub issues.**

Instead, contact the maintainer privately (`labalasashank@gmail.com`) or use **GitHub Security Advisories** (private vulnerability reporting) if enabled on this repository.

Please include:
- A clear description of the issue and affected component (`:app-parent`, `:app-kids`, `supabase/functions/*`, SQL migrations, or `firebase/firestore.rules`)
- Steps to reproduce or proof-of-concept
- Potential impact (cross-family access, auth bypass, privilege escalation, secret leak)

## Core Security Guarantees

- **Zero secrets in APKs or Git:** `SUPABASE_SERVICE_ROLE_KEY`, `FIREBASE_SERVICE_ACCOUNT_JSON`, signing keystores, and `google-services.json` are excluded via `.gitignore` and never shipped in either Android APK.
- **Hybrid auth pinning:** Every Supabase Edge Function verifies Firebase RS256 ID tokens via Google JWKS, pinning exact `iss`, `aud` (`daddys-safety`), `exp`, `iat`, and `sub`.
- **Database isolation:** Row Level Security (RLS) is enabled across all PostgreSQL tables, direct client writes are revoked, and Firestore is locked default-deny (`allow read, write: if false`).
- **Role & family limits:** Server-side transactions enforce 1 primary parent, max 1 authorized co-parent (`email_verified === true` required on acceptance), and max 3 active child devices.
- **No covert surveillance:** Covert call recording, secret camera/mic activation, hidden screenshots, and reading end-to-end encrypted chats are strictly prohibited.
- **Local backup protection:** `android:allowBackup="false"` is set on both apps.

See [docs/SECURITY.md](docs/SECURITY.md) for the deeper technical security model.
