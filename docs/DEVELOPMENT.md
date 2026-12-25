# Development Setup

## Toolchain Requirements

| Tool | Recommended Version | Notes |
|---|---|---|
| **JDK** | OpenJDK 17, 21, or 25 (Temurin) | Verified locally with JDK 25 + Gradle 9.1.0 + AGP 9.0.1 |
| **Android SDK** | API 35 (`platforms;android-35`) | Matches `compileSdk = 35` / `targetSdk = 35` in `libs.versions.toml` |
| **Build Tools** | `35.0.0` / `36.0.0` | Installed automatically via Gradle or SDK Manager |
| **Node.js** | Node 22 LTS (or newer) | Used for `supabase/tests/security.test.mjs` |
| **Supabase CLI** | Via `npx supabase` | Optional — needed only for deploying Edge Functions |

## Local Configuration (Gitignored)

1. Ensure `local.properties` exists at the repository root:
   ```properties
   sdk.dir=/path/to/Android/Sdk
   SUPABASE_URL=https://<your-project-ref>.supabase.co
   SUPABASE_ANON_KEY=<your-publishable-anon-key>
   ```
   > **Never** place `SUPABASE_SERVICE_ROLE_KEY` or `FIREBASE_SERVICE_ACCOUNT_JSON` inside `local.properties`.

2. Place your Firebase Android configs at:
   - `app-parent/google-services.json` (must cover `com.daddyssafety.parent` and `com.daddyssafety.parent.debug`)
   - `app-kids/google-services.json` (must cover `com.daddyssafety.kids` and `com.daddyssafety.kids.debug`)

## Common Commands

### Windows (PowerShell)
```powershell
# Run all Kotlin unit tests
.\gradlew.bat :core:model:test :core:data:testDebugUnitTest :app-parent:testDebugUnitTest :app-kids:testDebugUnitTest

# Build both debug APKs
.\gradlew.bat :app-parent:assembleDebug :app-kids:assembleDebug

# Run Supabase security unit tests
node --test supabase/tests/security.test.mjs
```

### Linux / macOS
```bash
chmod +x gradlew

# Run all Kotlin unit tests
./gradlew :core:model:test :core:data:testDebugUnitTest :app-parent:testDebugUnitTest :app-kids:testDebugUnitTest

# Build both debug APKs
./gradlew :app-parent:assembleDebug :app-kids:assembleDebug

# Run Supabase security unit tests
node --test supabase/tests/security.test.mjs
```

## APK Output Locations

- **Parent:** `app-parent/build/outputs/apk/debug/app-parent-debug.apk`
- **Kids:** `app-kids/build/outputs/apk/debug/app-kids-debug.apk`

## Importing into Android Studio

Open the root folder (`d:\Daddy's Safety`) in Android Studio. Wait for Gradle sync to complete, then select run configuration **`app-parent`** or **`app-kids`**.
