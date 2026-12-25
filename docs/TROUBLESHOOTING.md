# Troubleshooting Guide

## Build Issues

### `Missing google-services.json`
Both app modules apply the Google Services plugin. Place real configs at `app-parent/google-services.json` and `app-kids/google-services.json` (gitignored).

### `SDK location not found`
Set `ANDROID_HOME` / `ANDROID_SDK_ROOT` or add `sdk.dir=<path>` in `local.properties`.

### `Unsupported Java toolchain` / JDK version mismatch
This project targets `VERSION_17` bytecode on **Gradle 9.1.0 + AGP 9.0.1**, which supports JDK 17, 21, and 25 cleanly.

## Runtime & Pairing Issues

### `CONFIGURATION_NOT_FOUND` on Parent Sign-Up
Enable **Email/Password** sign-in in **Firebase Console → Authentication → Sign-in method**.

### `This operation is restricted to administrators only.` on Kids QR Pairing
Enable **Anonymous** sign-in in **Firebase Console → Authentication → Sign-in method**.

### `QR code not recognized`
Ensure good lighting and hold the QR centered inside the cyan targeting frame. If camera decoding struggles, tap **Copy Pairing Code** on the Parent app and use the manual paste fallback on the Kids app.

### `Rate limit check failed.` or `HTTP 401` from Edge Functions
1. Confirm migration [004_fix_service_role_grants.sql](../supabase/migrations/004_fix_service_role_grants.sql) and [005_master_platform.sql](../supabase/migrations/005_master_platform.sql) were applied in **Supabase SQL Editor**.
2. Confirm your Firebase ID token is valid and your device clock is set automatically.
3. Supabase Free auto-pauses projects after **7 days of inactivity** — unpause from the Supabase Dashboard if needed.

### Push Notifications Not Arriving (SOS / Geofence / Lock Wake)
1. Confirm `FIREBASE_SERVICE_ACCOUNT_JSON` is saved under **Supabase Dashboard → Edge Functions → Secrets**.
2. Verify **Notifications** permission is granted on Android 13+ devices.
3. Check that the parent hasn't disabled the corresponding alert category in **Alerts → Notification Preferences**.

### Web Filter (`VpnService`) Not Blocking Domains
Ensure the child tapped **Enable Transparent Web Filter** and accepted Android's VPN dialog. Note that DNS filtering operates on IPv4 UDP port 53 lookups only (apps using encrypted DoH/DoT bypass local DNS filtering).
