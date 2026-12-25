# Installation Guide

> **Pre-release notice:** The current APK binaries are **debug builds** signed with the Android debug keystore. Cloud features require configured Firebase Spark and Supabase Free credentials.

## System Requirements

- **OS:** Android 8.0 (API 26) or newer (tested against API 35/36 targets)
- **Storage:** ~60 MB free per device
- **Network:** Active internet connection for auth, pairing, sync, and map tiles (`osmdroid`)

## Daddy's Safety Parent

1. Download `app-parent-debug.apk` from the latest GitHub Release (or local `release/parent/app-parent-debug.apk`).
2. Verify SHA-256 checksum against [release/SHA256SUMS.txt](../release/SHA256SUMS.txt).
3. On the parent's Android phone, open the APK and allow **Install unknown apps** if prompted.
4. Launch **Daddy's Safety Parent**, register/sign in with Email/Password, and verify your email.
5. Open **Children → Create Family**, then generate a **single-use QR pairing code** (valid for 10 minutes).
6. *(Optional)* Enable **App Lock (Biometric / PIN)** in **Settings** to protect parent controls.

## Daddy's Safety Kids

1. Download `app-kids-debug.apk` from the latest GitHub Release (or local `release/kids/app-kids-debug.apk`).
2. Verify SHA-256 checksum against [release/SHA256SUMS.txt](../release/SHA256SUMS.txt).
3. Install it on the child's Android phone and open **Daddy's Safety Kids**.
4. Open **Safety Status → Scan Parent Pairing QR** and scan the QR displayed in the Parent app (or paste the fallback Pairing Code).
5. Open **Privacy & Permissions** and grant **only** the permissions you want active:
   - **Usage Access** — for daily screen time and app usage stats
   - **Notifications** — for reminders, warnings, and session requests
   - **Location (While Using App)** — optional consent-based sharing & SOS coordinates
   - **VPN consent** — only if enabling the opt-in Transparent Web Filter
   - **Camera / Microphone** — only when approving a visible family call or scanning QR

## Advanced Supervision (Optional — Device Owner)

Ordinary installation runs in **Standard Supervision** mode. Enterprise `DevicePolicyManager` capabilities (`setPackagesSuspended`, `lockNow()`) require explicit **Device Owner** provisioning on a factory-reset or account-free test device via ADB:

```bash
adb shell dpm set-device-owner com.daddyssafety.kids.debug/com.daddyssafety.kids.admin.DaddySafetyDeviceAdminReceiver
```

Never claim ordinary permissions provide Device Owner capabilities.
