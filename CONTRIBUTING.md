# Contributing to Daddy's Safety

Thank you for your interest in improving **Daddy's Safety** (*"Your Child's Safety. Daddy's Priority."*).

## Guiding Principles

Before opening a pull request, please make sure your change aligns with our core rules:

1. **Transparency first:** Never add covert surveillance, hidden app icons, silent camera/microphone activation, covert call recording, or encrypted-message interception.
2. **Honest capability reporting:** Never fake data, simulate successful backend calls, or claim an ordinary Android permission provides Device Owner capabilities.
3. **Free-tier compatibility:** Keep the default architecture compatible with **Firebase Spark** + **Supabase Free** (`osmdroid` for maps, no required paid APIs).
4. **Zero secrets in Git:** Never commit `google-services.json`, `local.properties`, `*.jks`/`*.keystore`, `SUPABASE_SERVICE_ROLE_KEY`, or `FIREBASE_SERVICE_ACCOUNT_JSON`.

## Development Workflow

1. Fork the repository and create a branch from `main`:
   ```bash
   git checkout -b feat/your-feature-name
   ```
2. Follow the existing module layout (`:core:model`, `:core:designsystem`, `:core:firebase`, `:core:data`, `:app-parent`, `:app-kids`).
3. Add or update unit tests for domain logic (`:core:model`, `:core:data`) and navigation/UI helpers.
4. Run verification before pushing:
   ```bash
   ./gradlew :core:model:test :core:data:testDebugUnitTest :app-parent:testDebugUnitTest :app-kids:testDebugUnitTest :app-parent:assembleDebug :app-kids:assembleDebug
   node --test supabase/tests/security.test.mjs
   ```
5. Open a Pull Request using the PR template and clearly distinguish what was tested locally vs. on physical devices.

## Commit Style

We use [Conventional Commits](https://www.conventionalcommits.org/):
- `feat:` — new user-facing capability
- `fix:` — bug fix
- `docs:` — documentation or README updates
- `sec:` — security or RLS hardening
- `test:` — unit or integration tests
- `chore:` — build/CI maintenance

## Reporting Security Issues

Do **not** open a public GitHub issue for security vulnerabilities. Please follow [SECURITY.md](SECURITY.md).
