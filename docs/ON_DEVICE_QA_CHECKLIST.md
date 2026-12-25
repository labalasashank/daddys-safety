# On-Device QA Verification Checklist

Run these manual tests on two physical Android devices (or one emulator + one device) before distributing Daddy's Safety.

## Pre-flight
- [ ] SQL migrations `001`, `002`, and `003` applied on Supabase project `ibjtljxmanzkfjyigwpa`.
- [ ] All 18 Edge Functions deployed with `--no-verify-jwt` (each verified returning `401` when unauthenticated).
- [ ] Firebase Auth Email/Password and Anonymous Sign-In enabled in `daddys-safety`.
- [ ] Default-deny `firestore.rules` live on `daddys-safety`.
- [ ] Install `app-parent-debug.apk` on Parent phone and `app-kids-debug.apk` on Child phone.

## Milestone 2 — Auth, Family, Co-Parent & QR Pairing
- [ ] Parent registers account with Email/Password; verification email requested.
- [ ] Parent creates Family (`create-family`); Dashboard shows `Parents 1 / 2`, `Child Devices 0 / 3`.
- [ ] Parent invites Co-Parent (`invite-co-parent`); verify second invite is rejected (`409`).
- [ ] Co-Parent accepts invite → status becomes `AWAITING_AUTHORIZATION` (no data visible yet).
- [ ] Primary Parent explicitly approves co-parent (`authorize-co-parent`) → Co-Parent sees family.
- [ ] Parent generates QR code; verify 10-minute countdown runs.
- [ ] Child scans QR via CameraX → device enrolls; Parent sees `1 / 3` child devices.
- [ ] Re-scanning the **same** QR fails (`409` already used).
- [ ] Attempting to enroll a **4th** child device fails (`409` max 3).
- [ ] Parent revokes device → revoked child immediately loses Supabase read access.

## Milestone 3 — App Management & Screen Time
- [ ] Child opens `Privacy & Permissions` → live OS grants match Android Settings.
- [ ] Grant `Usage Access` → `My Screen Time` shows real today's total (matches Digital Wellbeing).
- [ ] Tap **Sync Usage Now** → `app_usage` populates on Supabase; Parent sees real bar chart & app list.
- [ ] Parent adjusts daily limit / Study / Bedtime → saves to Supabase; Child reflects updated limit on refresh.
- [ ] In **Standard Supervision**, verify app suspension is honestly labeled `DEVICE_OWNER_REQUIRED`.

## Milestone 4 — Location, Geofences, SOS & Alerts
- [ ] Child toggles **Consent-Based Location** ON → grants permission → Parent sees lat/lng & **Open in Map App** opens map at correct pin.
- [ ] Child toggles Location OFF → coordinates cleared (`Sharing Off`).
- [ ] Parent adds & deletes a Geofence (`save-geofence` / `delete-geofence`).
- [ ] Child presses **Emergency SOS** → verify 5-second cancel countdown aborts accidental tap.
- [ ] Let countdown complete → SOS appears in Parent `Alerts` (`emergency_events`).
- [ ] Tap **Mark SOS as Accidental / Cancel** → updates status to `CANCELLED`.
- [ ] Optional (with `FIREBASE_SERVICE_ACCOUNT_JSON` secret): confirm FCM push notification arrives on Parent phone.

## Milestone 5 & 6 — Requests, Device Owner & Account Deletion
- [ ] Child sends `+15m` request with reason → Parent taps **Approve** → daily limit increases by 15 min.
- [ ] Parent taps **Lock** on Standard Supervision child device → honestly returns `UNSUPPORTED`.
- [ ] Optional ADB Device Owner test on clean test device:
  `adb shell dpm set-device-owner com.daddyssafety.kids.debug/com.daddyssafety.kids.admin.DaddySafetyDeviceAdminReceiver`
  → confirm `Device Owner` badge turns green and **Remove Device Owner Safely** works.
- [ ] Parent taps **Account Deletion** → confirms dialog → Supabase family rows & Firebase Auth user removed.
