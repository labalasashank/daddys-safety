# Daddy's Safety vs. FlashGet Kids — Final Feature-Parity Audit

**Audit Date:** 2026-12-23  
**Reference Benchmark:** FlashGet Kids: Parental Control (`com.flashget.parentalcontrol`)  
**Audited Codebase:** `d:\Daddy's Safety` (`:app-parent`, `:app-kids`, `:core:*`, `firebase/`, `supabase/`)  
**Live Backend:** Firebase Spark (`daddys-safety`) + Supabase Free (`ibjtljxmanzkfjyigwpa`)

> **Verdict upfront:** Daddy's Safety does **NOT** claim 100% feature parity with FlashGet Kids. Core architecture, family account limits, QR device pairing, Firebase/Supabase hybrid security, and policy CRUD are real and verified. However, several flagship FlashGet Kids capabilities (continuous background geofence alerts, DNS/VPN web enforcement, live WebRTC screen mirroring/calls, immediate push-triggered command execution, un-suspending allowed apps, and physical-device QA for M1–M9) remain **partial or not yet implemented**, while covert surveillance features (silent camera/audio, hidden screenshots, reading private encrypted chats) are **intentionally excluded** for legal, child-safety, and Android/Play-policy compliance.

---

## Classification Legend

1. **FULLY IMPLEMENTED AND VERIFIED** — Real code, backend wired, and verified on real devices/live probes.
2. **IMPLEMENTED BUT NOT TESTED ON REAL DEVICES** — Complete code path exists and compiles/unit-tests cleanly, but M1–M9 features have not yet been verified on physical phones.
3. **PARTIALLY IMPLEMENTED** — UI/schema/backend or scaffolding exists, but key runtime execution, enforcement, or end-to-end wiring is missing.
4. **NOT IMPLEMENTED** — No working runtime implementation exists yet.
5. **NOT POSSIBLE / EXCLUDED UNDER FREE-TIER OR ANDROID/LEGAL RESTRICTIONS** — Blocked by Android OS, Google Play policy, encryption, privacy/ethics rules, or strictly \$0 free-tier limits.

---

## Master Feature-Parity Matrix

| # | FlashGet Kids Feature | Daddy's Safety Classification | Evidence & Actual Code Reality |
|---|---|---|---|
| **1** | **Account Creation & Family Binding** | **1. FULLY IMPLEMENTED AND VERIFIED** | Firebase Auth (Email/Pass + Anonymous for Kids) verified live; `create-family` & `get-family-state` deployed and verified on real phones (`Sashank Family`). Max 1 primary parent, 1 co-parent, 3 child devices enforced transactionally in `001_initial_schema.sql`. |
| **2** | **QR Device Pairing & Enrollment** | **1. FULLY IMPLEMENTED AND VERIFIED** | Parent ZXing QR generator (`720px`, `ECL M`, 10-min TTL, Copy Code fallback, 5s auto-poll) + Kids CameraX/ZXing scanner verified on physical Motorola Edge 50 Fusion. SHA-256 hashed, single-use, replay-protected tokens. Unpair removed from Kids (parent-only `revoke-device`). |
| **3** | **Co-Parent Invitation & RBAC** | **2. IMPLEMENTED BUT NOT TESTED ON REAL DEVICES** *(with email-delivery limitation)* | Full lifecycle RPCs (`invite`, `accept`, `authorize`, `revoke`, `remove`), `email_verified === true` enforcement (HTTP `403`), and Parent Settings UI built & aligned to `email` / `AWAITING_AUTHORIZATION`. **Gap:** No transactional email provider (\$0 constraint) — Invitation ID must be shared manually. |
| **4** | **Device Health (Battery, API, Online)** | **2. IMPLEMENTED BUT NOT TESTED ON REAL DEVICES** | `record-device-heartbeat` stores `battery_percent`, `android_api_level`, `is_device_owner`, `last_seen_at`. Parent Dashboard/Profile/Reports display live synced values. Runs hourly via WorkManager (so "online" reflects last heartbeat, not true real-time socket presence). |
| **5** | **App Inventory & Usage Stats** | **2. IMPLEMENTED BUT NOT TESTED ON REAL DEVICES** | `UsageStatsCollector` uses Play-compliant `<queries>` + `UsageStatsManager.queryAndAggregateUsageStats()`. Hourly `DeviceActivitySyncWorker` + manual `Sync Usage Now` upload real totals to `submit-device-activity`. Requires child to grant `PACKAGE_USAGE_STATS`. |
| **6** | **App Blocking / Restriction** | **3. PARTIALLY IMPLEMENTED** | Parent toggles save to `app_restrictions`. In **Device Owner** mode, `DeviceActivitySyncWorker` calls `dpm.setPackagesSuspended(..., true)` for blocked packages. **Critical Bug Found:** It never calls `setPackagesSuspended(..., false)` when a parent later **re-allows** an app! On Standard Supervision devices, blocking is advisory/reminder-only (cannot block apps at OS level without Device Owner or Accessibility). |
| **7** | **Screen-Time Limits, Study & Bedtime Schedules** | **3. PARTIALLY IMPLEMENTED** | Policies (daily limit, warning threshold, Study/Bedtime hours, break interval/duration, parent override) persist in Supabase (`screen_time_policies`) and display on Kids. **Gap:** No local Android reminder/notification scheduler fires warnings when limits, breaks, Study, or Bedtime trigger, and no lock overlay enforces limits on Standard devices. |
| **8** | **App Categories & Per-App Limits** | **3. PARTIALLY IMPLEMENTED** | `AppCategoryClassifier` groups apps (`MEDIA`, `SOCIAL`, `GAMES`, `BROWSER`, `EDUCATION`, `OTHER`) in UI & Reports donut chart. **Gap:** Per-app `daily_limit_minutes` is supported in backend schema/RPC, but Parent App Management UI only exposes Allow/Restrict toggle (no per-app slider/dialog yet), and Kids has no per-app enforcement loop. |
| **9** | **App Install / Uninstall Alerts** | **4. NOT IMPLEMENTED** | No `BroadcastReceiver` (`ACTION_PACKAGE_ADDED`/`REMOVED`) or delta comparison worker alerts parents when a child installs or removes an app. |
| **10** | **Live GPS Location Sharing** | **3. PARTIALLY IMPLEMENTED** | Consent-based `LocationSharingController` reads `FusedLocationProviderClient` **only on-demand** when child toggles sharing ON or triggers SOS. Uploads to `update-location`, appends `location_history`, prunes by `retention_days`. **Gap:** No continuous periodic background location worker or foreground location service — coordinates go stale until toggled again. |
| **11** | **Interactive Map** | **2. IMPLEMENTED BUT NOT TESTED ON REAL DEVICES** | Embedded free OpenStreetMap view via `osmdroid:6.1.20` (`OsmdroidMapView.kt`) renders child pins & geofence circles (\$0, no Google Maps billing). Needs on-device verification for tile loading & gesture usability. |
| **12** | **Geofencing (Safe Zones + Arrival/Departure Alerts)** | **3. PARTIALLY IMPLEMENTED** | Parent can create/delete `HOME`/`SCHOOL`/`CUSTOM` geofences (`save-geofence`, `delete-geofence`) and view them on the map. `GeofenceMath.kt` exists and is unit-tested. **Gap:** Neither `GeofencingClient` nor server-side transition evaluation inside `update-location` is wired — **no arrival/departure notifications are ever actually emitted!** |
| **13** | **Remote Lock (`LOCK_NOW`)** | **3. PARTIALLY IMPLEMENTED** | `issue-device-lock` queues `LOCK_NOW` (`PENDING` if `is_device_owner`, else `UNSUPPORTED`). `DeviceActivitySyncWorker` executes `dpm.lockNow()` and calls `ack-device-command`. **Gaps:** (a) Only runs on **hourly** WorkManager schedule — no instant FCM data-message wake trigger! (b) Device Owner status is self-reported by client (`is_device_owner` in heartbeat), not hardware-attested (`device_owner_attested` is always `false`). |
| **14** | **Web Filtering & Safe Browsing** | **3. PARTIALLY IMPLEMENTED** | Parent can manage `web_filter_rules` (`ALLOW`/`BLOCK`) and `digital_safety_policies` via `save-digital-safety` / `delete-web-filter-rule`, and Kids displays rules transparently. **Gap:** **Policy-only — zero network enforcement!** No local `VpnService` DNS filter, Private DNS guidance, or browser policy (`DevicePolicyManager` managed config) is implemented to actually block domains. |
| **15** | **Emergency SOS & Contacts** | **2. IMPLEMENTED BUT NOT TESTED ON REAL DEVICES** | Kids SOS screen has 5-second cancel countdown, optional location attach, `trigger-sos` (sets `priority: "CRITICAL"` and sends FCM HTTP v1 push), `cancel-sos`, and tap-to-dial family Emergency Contacts managed in Parent Alerts. Needs physical-device end-to-end delivery check with `FIREBASE_SERVICE_ACCOUNT_JSON`. |
| **16** | **Unified Notifications & Alert Center** | **3. PARTIALLY IMPLEMENTED** | Parent Alerts has Priority badges, `ALL`/`UNREAD`/`SOS`/`REQUESTS` filters, `mark-notification-read` (single + all), and `notification_preferences` CRUD. **Gaps:** `notification_preferences` are saved but **not consulted** before dispatching FCM pushes; offline/online/permission-revoked/new-app alert producers are not implemented. |
| **17** | **Time-Extension Requests** | **2. IMPLEMENTED BUT NOT TESTED ON REAL DEVICES** | Kids submits `+15/30/60m` requests via `submit-time-request`; Parent approves/denies via `respond-time-request`. Needs on-device round-trip verification (and approving does not yet automatically increment today's `daily_limit_minutes`). |
| **18** | **Reports & Analytics** | **2. IMPLEMENTED BUT NOT TESTED ON REAL DEVICES** | Real `WeeklyTrendChart` + `AppUsageDonutChart` + category breakdown + Device Health summary in `ReportsScreen`, backed by real `app_usage` rows (zero fabricated stats). |
| **19** | **Dual Theme (Dark/Light) & Settings** | **2. IMPLEMENTED BUT NOT TESTED ON REAL DEVICES** | `DarkSafetyTokens` / `LightSafetyTokens` / `ThemePreferences` DataStore + dynamic `SystemBarStyle` + Settings picker (`System`/`Dark`/`Light`). Account deletion (`delete-account`) and Audit Logs wired. |
| **20** | **Live Screen Mirroring (Child-Approved)** | **3. PARTIALLY IMPLEMENTED** | `manage-monitoring-session` (child-only accept/reject/activate), `session_signals` table, `send-session-signal`, Parent Live Monitoring request/end UI, Kids Approve/Decline/Stop UI, and `ScreenShareConsentService` (`mediaProjection` FGS + Stop button) exist. **Missing:** No WebRTC dependency, no `MediaProjectionManager.createScreenCaptureIntent()` launcher, no frame capture/encoder, no SDP/ICE client loop, no Parent video renderer. |
| **21** | **Child-Approved Video/Audio Calls** | **4. NOT IMPLEMENTED** | Backend `VIDEO_AUDIO_CALL` enum exists in `monitoring_sessions`; no WebRTC peer-connection client, camera/mic streaming, or call UI exists yet. |
| **22** | **Remote Screen-Mirroring / Calls Across Strict Carrier NAT** | **5. NOT POSSIBLE (FREE TIER)** | Free Google STUN works on many Wi-Fi networks, but reliable traversal across strict symmetric/carrier NATs requires a **paid TURN relay** (excluded by \$0 constraint). |
| **23** | **Device Owner Uninstall Protection & Kiosk** | **4. NOT IMPLEMENTED** | `DaddySafetyDeviceAdminReceiver` exists, and `clearDeviceOwnerApp()` works safely, but `dpm.setUninstallBlocked()` / `addUserRestriction(DISALLOW_UNINSTALL_APPS)` are not invoked. |
| **24** | **Sync App Notifications** | **4. NOT IMPLEMENTED** *(Play-restricted)* | No `NotificationListenerService`. Even if added with explicit consent, Google Play restricts broad notification scraping, and reading private messages raises serious privacy issues. |
| **25** | **Covert Camera, One-Way Audio, Call Recording, Hidden Screenshots** | **5. EXCLUDED (ANDROID / LEGAL / ETHICS)** | Intentionally NOT implemented. Violates Android 10–16 privacy indicators/restrictions, Google Play stalkerware policy, wiretapping laws, and Daddy's Safety transparency rules. |
| **26** | **Reading Private / Encrypted Chats (WhatsApp, Snapchat, Telegram, Instagram DMs)** | **5. NOT POSSIBLE / EXCLUDED** | Blocked by end-to-end encryption, Android sandboxing, and Play policy. Never claimed as working. |
| **27** | **iOS Child Support** | **5. NOT POSSIBLE (SCOPE / PLATFORM)** | Android-only project; Apple Screen Time/Family Controls require separate iOS app + paid Apple Developer Program (\$99/yr). |
| **28** | **Transactional Email Delivery (Co-Parent Invites) & Automated DB Backups** | **5. NOT POSSIBLE (FREE TIER)** | No paid SMTP/email API (SendGrid/Resend) configured. Supabase Free auto-pauses after 7 days of inactivity and has no automated backups. |

---

## Parent-to-Child Command Reliability Check

- **`LOCK_NOW`:**
  - Server stores command in `device_commands` (`command = 'LOCK_NOW'`, `status = 'PENDING'` or `'UNSUPPORTED'`).
  - Child only polls via `DeviceActivitySyncWorker` (**every 1 hour**, network-constrained).
  - Child executes `dpm.lockNow()` only if `isDeviceOwner == true`, then calls `ack-device-command` (`EXECUTED` / `FAILED` / `UNSUPPORTED`).
  - **Weakness:** High latency (up to 60 min + Doze delay). Needs an **FCM high-priority data message** sent by `issue-device-lock` to trigger an immediate one-time WorkManager sync (`OneTimeWorkRequest`) on the child device.
- **`update-device-policy` / `save-digital-safety`:**
  - Saved reliably to PostgreSQL, fetched on next child `refresh()` or hourly worker run. Needs the same **FCM silent-sync nudge** for prompt updates.
- **Monitoring Sessions (`REQUEST` / `ACCEPT` / `REJECT` / `END`):**
  - Role transitions enforced server-side (`manage-monitoring-session`: parent **cannot** accept/activate). Needs FCM notification on Kids so the child actually sees incoming requests without opening the app.

---

## Android OS Permissions, Play Policy & Consent Audit

### Manifest Permissions Checked
- **Parent (`app-parent`):** Minimal and clean (`INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, `allowBackup="false"`).
- **Kids (`app-kids`):**
  - `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`, `PACKAGE_USAGE_STATS`, `CAMERA`, `RECORD_AUDIO`, `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`.
  - **⚠️ Play Store Policy Risk:** `ACCESS_BACKGROUND_LOCATION` is declared in `app-kids/src/main/AndroidManifest.xml`, but **no background location/geofencing feature currently uses it**. Google Play rejects apps declaring unused background location permission! Either implement consent-based background geofencing with prominent disclosure OR remove `ACCESS_BACKGROUND_LOCATION` before Play submission.
  - **⚠️ Play Store Policy Risk:** `CAMERA` and `RECORD_AUDIO` are used for QR pairing (`CAMERA`) and future visible WebRTC calls (`RECORD_AUDIO`). Avoid requesting `RECORD_AUDIO` at runtime until visible calls actually exist.
  - **Device Owner vs Standard Supervision:** Clearly distinguished in UI (`EnrollmentMode` badges + honest capability notices). Android 12–16 enterprise Device Owner provisioning normally requires a factory reset (or ADB on test devices with no accounts).

### Child Consent & Transparency
- **Strong:** No stealth icon, no unpair bypass on Kids (parent-only revoke), persistent `ScreenShareConsentService` notification with immediate `Stop Sharing`, explicit child Approve/Decline buttons for monitoring requests, transparent `PrivacyPermissionsScreen` reading real `AppOpsManager` / `checkSelfPermission`, transparent `webFilterRules` list on Kids, consent toggle for location sharing, 5s cancel countdown on SOS.
- **Minor Gap:** When `ScreenShareConsentService` is stopped via the notification's `Stop Sharing` action, it stops the foreground service locally **without calling `manage-monitoring-session(action="END")`** to notify the parent on Supabase.

---

## Security, Privacy & Auth Weaknesses Found

1. **Missing `enforceRateLimit` on 5 newer Edge Functions:** `delete-web-filter-rule`, `mark-notification-read`, `manage-emergency-contact`, `save-notification-preferences`, and `ack-device-command` require auth & family/role checks, but lack rate-limiting buckets (easy DoS/spam hardening).
2. **`device_commands` ack does not guard terminal state:** `ack-device-command` updates `status` for any matching `device_id` command, even if already `EXECUTED`. Should add `.eq("status", "PENDING")`.
3. **Client-reported `is_device_owner`:** `record-device-heartbeat` trusts the app's `isDeviceOwner` flag. Without Play Integrity attestation (requires extra setup), a tampered APK could claim Device Owner status (though `dpm.lockNow()` still fails locally on the OS).
4. **No Firestore leakage:** `firebase/firestore.rules` is locked default-deny (`allow read, write: if false`).
5. **No secrets exposed:** 0 real API keys, JWTs, or `service_role` keys in Kotlin or `supabase/` source. `allowBackup="false"` set on both APKs.
6. **Live Supabase RLS verified:** All 6 new `005` tables + `families` return `HTTP 401` to unauthenticated `anon` requests; all 13/13 updated/new Edge Functions return `HTTP 401` without a valid Firebase RS256 ID token.
7. **Auto-refresh gap on Kids:** Kids does not auto-react to incoming `LOCK_NOW` or monitoring requests until app open/refresh or hourly worker.

---

## Prioritized Implementation Roadmap (Closest Legal, Free-Tier Parity)

### P0 — Critical Bug & Reliability Fixes (✅ IMPLEMENTED — Redeploy 9 Edge Functions)
1. **✅ Fixed `setPackagesSuspended` un-suspend bug** in `DeviceActivitySyncWorker.kt` (now suspends `!allowed` and unsuspends `allowed` on Device Owner devices).
2. **✅ Added transparent FCM push wake triggers** in `issue-device-lock`, `update-device-policy`, `manage-monitoring-session`, and `respond-time-request` + `DeviceActivitySyncWorker.runImmediateSync()` in `KidsMessagingService.kt`.
3. **✅ Wired `ScreenShareConsentService` Stop action → `END` API** (notifies parent immediately via `manage-monitoring-session`).
4. **✅ Hardened `ack-device-command` (`.eq("status", "PENDING")`) + added `enforceRateLimit`** on `ack-device-command`, `delete-web-filter-rule`, `mark-notification-read`, `manage-emergency-contact`, and `save-notification-preferences`.
5. **✅ Verified `respond-time-request` (APPROVE)** already auto-increments `daily_limit_minutes` (capped at `1440`) and now notifies the child immediately via FCM.

### P1 — Flagship Functional Gaps (✅ IMPLEMENTED — Redeploy 4 Edge Functions)
6. **✅ Server-side Geofence Transition Alerts:** `geofenceDistanceMeters` & `detectGeofenceTransition` added in `_shared/security.ts` (unit-tested) and wired into `update-location/index.ts` (emits `GEOFENCE_ENTER`/`GEOFENCE_EXIT` `HIGH`-priority notifications + FCM pushes). *(Note: continuous background location polling on Kids still requires explicit Play disclosure if `ACCESS_BACKGROUND_LOCATION` is kept.)*
7. **✅ Server-side `notification_preferences` Enforcement:** Added `getEnabledParentFcmTokens()` in `_shared/fcm.ts` and wired into `update-location`, `trigger-sos`, `submit-time-request`, and `send-parent-notification` (also fixed `send-parent-notification` routing to `parent_fcm_tokens` instead of `devices.fcm_token`).
8. **✅ Local Screen-Time / Break / Bedtime Reminder Worker:** Added `KidsReminderHelper.kt` called from `DeviceActivitySyncWorker` (deduped via `SharedPreferences`).
9. **✅ Per-App Limit Slider Dialog:** Tap any app row in Parent `AppManagementScreen` to configure `dailyLimitMinutes` (15–240m or Unlimited).
10. **✅ App Install / Uninstall Alerting:** `DeviceActivitySyncWorker.checkInstalledAppDelta()` compares launcher packages against baseline snapshot and sends `APP_INSTALLED` / `APP_REMOVED` parent alerts.

### P2 — Advanced Legal Features (\$0 with Clear Limits)
11. **Local DNS `VpnService` Web Filtering (Opt-In, Transparent):** Blocks `web_filter_rules` domains on-device with a persistent VPN indicator (no external paid DNS service needed; child can see active filter).
12. **Real WebRTC Screen Sharing & Visible 2-Way Calls:** Add official WebRTC Android SDK (`org.webrtc` / Stream mirror), wire `MediaProjectionManager.createScreenCaptureIntent()` → `ScreenShareConsentService` → existing `session_signals` table + free Google STUN (explicitly displaying NAT/relay errors on strict carrier networks).
13. **Device Owner Hardening:** Optionally toggle `dpm.setUninstallBlocked(admin, pkg, true)` when explicitly enabled by the primary parent in Advanced Supervision.

### P3 — Physical-Device QA & Production Readiness
14. Run full two-phone physical QA ([docs/ON_DEVICE_QA_CHECKLIST.md](docs/ON_DEVICE_QA_CHECKLIST.md)) covering every M1–M9 screen, `osmdroid` map tiles, Light/Dark mode, Emergency SOS FCM delivery, co-parent `email_verified` acceptance, and Device Owner provisioning on a test device.
15. Configure release signing ([docs/RELEASE_SIGNING.md](docs/RELEASE_SIGNING.md)), keep Supabase Free awake (periodic ping or manual monitoring), and complete Google Play Data Safety / Families policy disclosures before publishing.
