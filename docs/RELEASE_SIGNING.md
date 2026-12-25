# Release Signing & Production Deployment Guide

Debug APKs use the default Android debug keystore and `.debug` application IDs. Production releases must be signed separately with a private upload keystore kept **outside Git**.

## 1. Generate a Private Release Keystore

```powershell
keytool -genkeypair -v `
  -keystore "$env:USERPROFILE\keys\daddys-safety-release.jks" `
  -alias daddys-safety `
  -keyalg RSA -keysize 4096 -validity 10000
```

Back up the keystore and passwords securely in a password manager. Never commit `.jks` or `.keystore` files (already ignored in `.gitignore`).

## 2. Register Release SHA-1 & SHA-256 Fingerprints

```powershell
keytool -list -v -keystore "$env:USERPROFILE\keys\daddys-safety-release.jks" -alias daddys-safety
```

Add both SHA-1 and SHA-256 fingerprints in **Firebase Console → Project Settings** for:
- `com.daddyssafety.parent`
- `com.daddyssafety.kids`

## 3. Configure Release Signing Outside Git

Supply keystore properties via environment variables or a gitignored `signing.properties` file when creating release builds:

```properties
RELEASE_STORE_FILE=C:/path/to/daddys-safety-release.jks
RELEASE_STORE_PASSWORD=...
RELEASE_KEY_ALIAS=daddys-safety
RELEASE_KEY_PASSWORD=...
```

Wire `signingConfigs.create("release")` in `app-parent/build.gradle.kts` and `app-kids/build.gradle.kts` reading only from `signing.properties` / env vars.

## 4. Build Release Bundles

```powershell
.\gradlew.bat :app-parent:bundleRelease :app-kids:bundleRelease
```

R8 minification and resource shrinking are already enabled (`isMinifyEnabled = true`, `isShrinkResources = true`).

## 5. Production Readiness Checklist

- [ ] Upgrade Supabase beyond Free tier if 24/7 uptime (no 7-day auto-pause) and automated backups are required.
- [ ] Configure `FIREBASE_SERVICE_ACCOUNT_JSON` inside Supabase Edge Function Secrets for FCM HTTP v1 push notifications.
- [ ] Confirm `firebase/firestore.rules` remains deployed as default-deny.
- [ ] Verify Play Store policy compliance for UsageStats, background location, and Device Owner disclosure screens.
- [ ] Never embed `SUPABASE_SERVICE_ROLE_KEY` or service-account JSON inside either APK.
