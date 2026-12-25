# Outstanding Issues & Implementation Roadmap

## Master Platform Milestones (M1–M9 Implemented)

- [x] **Master Milestone 1 — Premium Design System & Upgraded Navigation**
  - Dual **Dark (*Midnight Shield*) / Light (*Daylight Guard*)** theme tokens, `SafetyTheme.colors`, `ThemePreferences` DataStore, dynamic `SystemBarStyle`
  - Reusable components (`ChildAvatar`, `ScreenTimeRingChart`, `WeeklyTrendChart`, `AppUsageDonutChart`, `StatusBanner`, `SkeletonCard`, `SettingToggleRow`, `PriorityBadge`, `rememberIsOnline()`)
  - Parent upgraded to 10 modules + `child_profile/{childId}` route; global offline banner on both apps
- [x] **Master Milestone 2 — Family Accounts, Co-Parent Lifecycle & Hardening**
  - `accept-co-parent-invitation` enforces `email_verified === true` (HTTP `403` if unverified)
  - `get-family-state` rate-limited (`60/min`) and returns role-scoped `coParentInvitations`, `monitoringSessions`, `deviceCommands`, `locationHistory`, `digitalSafetyPolicies`, `webFilterRules`, `emergencyContacts`, `notificationPreferences`
  - Full Co-Parent UI in Parent `SettingsScreen` (Invite, View Pending, Accept by ID, Authorize, Cancel Invite, Remove Co-Parent, email verification banner)
- [x] **Master Milestone 3 — App Management & Screen-Time Policies**
  - Custom Study & Bedtime hour pickers, Break Reminder sliders, Parent Override / Pause toggle
  - `AppCategoryClassifier` (`MEDIA`, `SOCIAL`, `GAMES`, `BROWSER`, `EDUCATION`, `OTHER`) + category filter chips in App Management
- [x] **Master Milestone 4 — Location, Interactive Maps (`osmdroid`) & Geofencing**
  - Embedded free **OpenStreetMap (`osmdroid:6.1.20`)** map (`OsmdroidMapView`) — $0, no API key / billing
  - Safe-zone place types (`HOME`, `SCHOOL`, `CUSTOM`), `location_history` table with automatic `retention_days` pruning inside `update-location`
- [x] **Master Milestone 5 — Digital Safety & Web Filtering**
  - `digital_safety_policies` + `web_filter_rules` tables, `save-digital-safety` & `delete-web-filter-rule` Edge Functions
  - Parent allowlist/blocklist editor & social platform controls; transparent Kids rule list
  - Encrypted chats (WhatsApp, Snapchat, Telegram) explicitly never read or intercepted
- [x] **Master Milestone 6 — Unified Alerts Center & Emergency Contacts**
  - Priority badges (`CRITICAL`/`HIGH`/`NORMAL`), `ALL`/`UNREAD`/`SOS`/`REQUESTS` filters, Mark Read / Mark All Read
  - Notification Preferences toggles & family **Emergency Contacts** editor (tap-to-dial on Kids Emergency SOS screen)
- [x] **Master Milestone 7 — Child-Approved Screen Sharing & Authorized Lock Loop**
  - `session_signals` table + `send-session-signal` & `ack-device-command` Edge Functions
  - Parent Live Monitoring session history + End button; Kids pending request **Approve / Decline / Stop Sharing** controls
  - `DeviceActivitySyncWorker` executes pending `LOCK_NOW` commands **only when `isDeviceOwner == true`** (otherwise reports `UNSUPPORTED`)
- [x] **Master Milestone 8 — Reports, Analytics & Premium Settings**
  - Upgraded `ReportsScreen` with `WeeklyTrendChart`, `AppUsageDonutChart`, category breakdown, and Device Health summary (zero fabricated data)
  - Working **Theme Picker (`System` / `Dark` / `Light`)** wired to `ThemePreferences`, plus Help & About card
- [x] **Master Milestone 9 — Verification, Security Scan & Deployment Checklist**
  - Unit tests (`:core:model`, `:core:data`, `:app-parent`, `:app-kids`) + Node Supabase security tests (9/9)
  - Secret scan verified clean (0 real keys/JWTs)
  - Both debug APKs rebuilt (`app-parent-debug.apk`, `app-kids-debug.apk`)

## Required Supabase Deployment Steps (Manual — No Global CLI Installed)

Because `supabase` / `deno` CLIs are not installed locally, apply these new backend artifacts to project **`ibjtljxmanzkfjyigwpa`**:

1. **Apply SQL migration:** Run [005_master_platform.sql](../supabase/migrations/005_master_platform.sql) in **Supabase Dashboard → SQL Editor**.
2. **Redeploy updated Edge Functions (6):** `accept-co-parent-invitation`, `get-family-state`, `update-location`, `save-geofence`, `update-device-policy`, `trigger-sos`.
3. **Deploy new Edge Functions (7):** `save-digital-safety`, `delete-web-filter-rule`, `mark-notification-read`, `manage-emergency-contact`, `save-notification-preferences`, `send-session-signal`, `ack-device-command`.
   ```powershell
   npx supabase functions deploy accept-co-parent-invitation get-family-state update-location save-geofence update-device-policy trigger-sos save-digital-safety delete-web-filter-rule mark-notification-read manage-emergency-contact save-notification-preferences send-session-signal ack-device-command --project-ref ibjtljxmanzkfjyigwpa
   ```

## Honest Free-Tier & Platform Limitations

1. **Supabase Free tier:** 500 MB DB, 5 GB egress/month, 500k Edge Function invocations/month, auto-pauses after 7 days of inactivity, no automated backups.
2. **Maps ($0):** Embedded `osmdroid` OpenStreetMap tiles (free, requires internet for map tiles).
3. **WebRTC cross-network relay:** `session_signals` signaling schema & approval flow are ready; strict carrier NATs require a paid TURN relay (excluded from free tier).
4. **Co-parent email delivery:** No paid transactional email provider configured — share the generated Invitation ID manually.
5. **Android & Play privacy boundaries:** Covert call recording, hidden SMS interception, secret mic/camera capture, and reading encrypted chats (WhatsApp/Telegram/Snapchat) are strictly excluded.
6. **Release signing:** Debug APKs use the default debug keystore. See [RELEASE_SIGNING.md](RELEASE_SIGNING.md).
