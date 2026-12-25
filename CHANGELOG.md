# Changelog

All notable changes to **Daddy's Safety** are documented in this file.

## [Unreleased] — Pre-Release Debug Builds

### Added
- **Repository & GitHub polish:** Original branding visuals, conceptual showcase illustrations, GitHub Actions CI workflow, issue/PR templates, expanded `docs/` suite, and staged debug APK checksums.
- **Family experience & hardening upgrades:**
  - Real launcher app-icon thumbnails in Kids **App Restrictions**.
  - Home-screen status widgets for both **Parent** and **Kids** apps.
  - Daily screen-time streak & healthy-habits badges (`HealthyHabitsCalculator`).
  - Durable offline queue & auto-retry (`OfflineActionQueue`) for Kids check-ins and SOS alerts.
  - Biometric / device-credential **App Lock** (`androidx.biometric:biometric:1.1.0`) for Parent app.
  - One-tap **"I'm Safe — Check In"** ping on Kids Home, live **Focus Status Banner**, one-tap **Pause / Resume** on Parent Dashboard, **Share Weekly Report** (`Intent.ACTION_SEND`), and **Ask +Time** shortcut.
- **Play-compliant communication-app time breakdown** (`CommunicationTimeAnalyzer`) strictly from `UsageStatsManager` records (no `READ_CALL_LOG`, no audio recording).
- **Opt-in transparent local DNS `VpnService` web filter** (`DnsPacketCodec` + `SafetyDnsVpnService`) with persistent notification and instant **Turn Off** button.
- **System consent launchers** for child-approved `MediaProjection` screen sharing and explicit `CAMERA`/`RECORD_AUDIO` visible call sessions (`ScreenShareConsentService`).
- **P0 & P1 reliability upgrades:** Device Owner app un-suspension fix, transparent FCM wake nudges, `Stop Sharing` → `END` API sync, server-side geofence `ENTER`/`EXIT` transition alerts, `notification_preferences` enforcement, local screen-time/break/bedtime reminders (`KidsReminderHelper`), per-app daily limit dialog, and app install/uninstall delta alerts.
- **Master Platform (M1–M9):** Dual Dark (*Midnight Shield*) / Light (*Daylight Guard*) theme tokens, 10-module Parent navigation + Child Profile, Co-Parent lifecycle with `email_verified === true` enforcement, embedded free OpenStreetMap (`osmdroid`) map, Digital Safety & Web Filter rules, Unified Alerts Center & Emergency Contacts, Supabase migration `005_master_platform.sql`, and 13 updated/new Edge Functions deployed live and verified (`HTTP 401` unauthenticated).

### Fixed
- Aligned `co_parent_invitations` (`email`, `AWAITING_AUTHORIZATION`) and `device_commands` (`command`) queries between `get-family-state`, `FamilyRepository`, and Parent UI.
- Hardened `save-geofence` child-belongs-to-family check, `send-session-signal` sibling isolation, `update-device-policy` error checking, and `trigger-sos` `CRITICAL` priority.
- Resolved infinite refresh loop in `ParentShellViewModel` with single-flight `AtomicBoolean` guard and in-memory snapshot caching.
- Replaced deprecated `LocalClipboardManager` and `Icons.Rounded.HelpOutline`.

### Notes
- These are **DEBUG** builds signed with the Android debug keystore. Do not treat them as production Play Store releases.
