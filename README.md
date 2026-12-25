<div align="center">

<img src="assets/branding/logo.png" alt="Daddy's Safety Shield Logo" width="112" />

# Daddy's Safety

### *Your Child's Safety. Daddy's Priority.*

A transparent, privacy-respecting Android family safety and parental-control platform built with **Kotlin**, **Jetpack Compose**, **MVVM + Clean Architecture**, **Hilt**, **Firebase Spark**, and **Supabase Free**.

<img src="assets/branding/banner.png" alt="Daddy's Safety Hero Banner" width="100%" />

<br />

[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-BOM_2025.05-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Android](https://img.shields.io/badge/Android-API_26–35-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com/)
[![Gradle](https://img.shields.io/badge/Gradle-9.1.0_KTS-02303A?style=for-the-badge&logo=gradle&logoColor=white)](https://gradle.org/)
[![Firebase Spark](https://img.shields.io/badge/Firebase-Spark_(Auth_%2B_FCM)-FFCA28?style=for-the-badge&logo=firebase&logoColor=black)](https://firebase.google.com/)
[![Supabase Free](https://img.shields.io/badge/Supabase-Free_(PostgreSQL_%2B_Edge)-3ECF8E?style=for-the-badge&logo=supabase&logoColor=white)](https://supabase.com/)
[![Hilt](https://img.shields.io/badge/DI-Hilt_2.59.2-2F80FF?style=for-the-badge&logo=android&logoColor=white)](https://dagger.dev/hilt/)
[![Material 3](https://img.shields.io/badge/UI-Material_3-8B5CF6?style=for-the-badge&logo=materialdesign&logoColor=white)](https://m3.material.io/)

[![Build Status](https://img.shields.io/badge/CI-GitHub_Actions_Configured-2F80FF?style=flat-square&logo=githubactions&logoColor=white)](.github/workflows/android-build.yml)
[![Unit Tests](https://img.shields.io/badge/Kotlin_Tests-37%2F37_Passing-10B981?style=flat-square)](#verification-snapshot)
[![Security Tests](https://img.shields.io/badge/Supabase_Security_Tests-10%2F10_Passing-10B981?style=flat-square)](#verification-snapshot)
[![Build Type](https://img.shields.io/badge/APKs-DEBUG_Pre--Release-F59E0B?style=flat-square)](release/RELEASE_NOTES.md)

<br />

[📦 Download Parent APK (Debug)](release/RELEASE_NOTES.md) &nbsp;•&nbsp;
[📦 Download Kids APK (Debug)](release/RELEASE_NOTES.md) &nbsp;•&nbsp;
[✨ Features](#-features-honest-status) &nbsp;•&nbsp;
[🏗️ Architecture](#-architecture) &nbsp;•&nbsp;
[🚀 Setup](#-development-setup) &nbsp;•&nbsp;
[🔒 Security](#-privacy--security) &nbsp;•&nbsp;
[🗺️ Roadmap](#-project-roadmap)

</div>

---

## 📖 Project Overview

**Daddy's Safety** is a dual-app Android family protection platform designed around a single core principle: **safety through transparency — never covert surveillance**.

It addresses the gap between overly invasive stalkerware and fragile, hardcoded demo apps by combining:
- **Two dedicated Android apps** in one multi-module Gradle project (`:app-parent` and `:app-kids`).
- **A strict \$0 free-tier hybrid backend:** Firebase Spark handles **Authentication + FCM push notifications**, while Supabase Free PostgreSQL + Edge Functions serve as the **single source of truth** (Cloud Firestore is locked default-deny).
- **Hard role & family limits** enforced server-side in PostgreSQL transactions: **1 primary parent**, max **1 authorized co-parent** (`email_verified === true`), and max **3 active child devices**.
- **Explicit child visibility:** Every permission, web-filter rule, session request, and active capture indicator is clearly visible on the child device.

---

## 📱 Application Showcase

> **Note on Visuals:** The images below are **conceptual UI illustrations**, not real running device screenshots. See [assets/screenshots/README.md](assets/screenshots/README.md) for instructions on capturing and adding verified screenshots from a physical device or emulator.

<table>
<tr>
<td width="50%" valign="top">

<img src="assets/promotional/parent-app.png" alt="Conceptual illustration of Daddy's Safety Parent app" width="100%" />

### Daddy's Safety Parent
**Application ID:** `com.daddyssafety.parent` *(debug: `.debug`)*  
**10 Navigation Modules** *(4 bottom tabs + More drawer)* + `Child Profile`

- **Dashboard** — Connected child avatars, live screen-time ring gauge, focus status pill, habit streak badge, one-tap **Pause / Resume**, family KPI tiles
- **Children** — Family creation, single-use expiring QR pairing (10 min TTL + Copy Code fallback), device revocation, `LOCK_NOW` & session request actions
- **Live Monitoring** — Child-approved **Screen Share** and **Video Call** request buttons, session history & duration log, instant **End** control
- **Location** — Embedded free **OpenStreetMap (`osmdroid`)** map, consent-based live pins, `HOME`/`SCHOOL`/`CUSTOM` geofences, location history
- **Screen Time** — Daily limits, custom Study & Bedtime hour sliders, break reminders, Parent Override toggle
- **App Management** — Real synced usage, category filter chips, Allow/Restrict toggles, per-app daily limit dialog
- **Digital Safety** — Website allowlist/blocklist rules & social platform policies (encrypted chats never read)
- **Reports** — Weekly trend chart, category donut chart, **Play-compliant communication-app time breakdown**, check-in call log, **Share Weekly Report**
- **Alerts** — Priority badges, filters (`ALL`/`UNREAD`/`SOS`/`REQUESTS`), Mark Read / All Read, Notification Preferences, Emergency Contacts CRUD
- **Settings** — Complete Co-Parent lifecycle, Appearance Theme picker (`System`/`Dark`/`Light`), **Biometric / PIN App Lock**, Audit Logs, Account Deletion

</td>
<td width="50%" valign="top">

<img src="assets/promotional/kids-app.png" alt="Conceptual illustration of Daddy's Safety Kids app" width="100%" />

### Daddy's Safety Kids
**Application ID:** `com.daddyssafety.kids` *(debug: `.debug`)*  
**7 Transparent Navigation Modules**

- **Home** — Prominent **"I'm Safe — Check In"** button, live Focus Status banner, screen-time ring, healthy-habit streak badge, offline pending-alert counter
- **My Screen Time** — Real `UsageStatsManager` daily total, remaining allowance, Study/Bedtime window cards, **Sync Now** & quick **Ask +Time**
- **App Restrictions** — Real launcher **app-icon thumbnails**, active rules, transparent website rule list, **Opt-In Local DNS `VpnService` Web Filter** with live blocked counter
- **Safety Status** — Live `DevicePolicyManager` mode detection, CameraX/ZXing QR scanner (with paste fallback), consent-based location toggle, incoming **Approve / Decline / Stop** session requests (`MediaProjection` / `CAMERA`+`RECORD_AUDIO` system dialogs)
- **Requests** — Request `+15m` / `+30m` / `+60m` extra screen time with reason
- **Emergency SOS** — 5-second accidental-tap cancel timer, optional GPS attach, instant `CRITICAL` parent push, tap-to-dial family Emergency Contacts
- **Privacy & Permissions** — Live OS permission audit (`Usage Access`, `Notifications`, `Location`, `Camera`, `Microphone`) with direct Android Settings shortcuts

</td>
</tr>
</table>

---

## ✨ Features (Honest Status)

> See [FEATURE_PARITY_AUDIT.md](FEATURE_PARITY_AUDIT.md) for the complete code-level audit against commercial parental-control benchmarks.

### ✅ Implemented & Verified (Core Flows Tested on Real Devices / Live Probes)
- Firebase Email/Password auth (parents) & Anonymous auth (child QR pairing) on `daddys-safety`
- Family creation & single-source-of-truth loading via `get-family-state` (RS256 Firebase JWT verified via Google JWKS)
- Single-use, SHA-256 hashed, 10-minute expiring QR pairing (Parent ZXing generator + Kids CameraX/ZXing scanner + copy/paste fallback)
- Server-enforced family limits (1 primary parent, max 1 co-parent, max 3 active child devices)
- Locked default-deny Cloud Firestore rules (`allow read, write: if false`)
- All **32** Supabase Edge Functions & additive migrations `001`–`005` deployed (`HTTP 401` unauthenticated smoke-verified on 13/13 updated/new endpoints; `anon` blocked on all new tables)
- **37/37** Kotlin JUnit tests & **10/10** Node security tests passing; both debug APKs build with zero warnings/errors

### 🧪 Implemented — Pending Full Two-Phone Physical QA
- Dual Dark (*Midnight Shield*) / Light (*Daylight Guard*) theme system + `ThemePreferences`
- Full Co-Parent invitation/acceptance (`email_verified === true`)/authorization/cancellation/removal lifecycle *(manual Invitation ID sharing — no paid email provider)*
- Custom Study/Bedtime sliders, break reminders, Parent Pause/Resume, per-app daily limits & real **app-icon thumbnails**
- Embedded free **`osmdroid`** OpenStreetMap view, `HOME`/`SCHOOL`/`CUSTOM` geofences, `location_history` pruning & server-side `ENTER`/`EXIT` transition alerts
- Opt-in transparent local DNS **`VpnService`** web filter (`DnsPacketCodec` + `SafetyDnsVpnService`) with instant **Turn Off**
- **Communication & Calling Apps Time** breakdown (Play-compliant `UsageStatsManager` only — zero `READ_CALL_LOG`)
- Emergency SOS (5s cancel), family Emergency Contacts dialer, Alert Priority badges & `notification_preferences` server filtering
- Local screen-time/break/bedtime reminder notifications (`KidsReminderHelper`) & app install/uninstall delta alerts
- **"I'm Safe — Check In"**, offline auto-retry queue (`OfflineActionQueue`), **Daily Streak Badges**, **Share Weekly Report**, **Parent & Kids Home-Screen Widgets**, and **Biometric / PIN App Lock**
- Device Owner `setPackagesSuspended` (both suspend & unsuspend) and `LOCK_NOW` command ack loop with transparent FCM wake triggers

### 🚧 Partially Implemented
- **Continuous background location polling:** Currently on-demand when child toggles location sharing or triggers SOS (`GeofenceMath` transition evaluation runs server-side whenever new coords arrive).
- **Live WebRTC media streaming:** `session_signals` table, `MediaProjection` system consent launcher, `CAMERA`/`RECORD_AUDIO` prompts, foreground indicators, and session duration logs are implemented; **native peer-to-peer video/audio rendering SDK (`org.webrtc`)** is not yet bundled.
- **Play Integrity attestation:** `is_device_owner` is currently reported by the client (Android OS still enforces `DevicePolicyManager` locally).

### 🚫 Intentionally Excluded / Not Possible Under \$0 Free Tier
- Covert call recording, silent camera/microphone activation, hidden screenshots, or stealth app icons
- `READ_CALL_LOG` harvesting & hidden SMS interception
- Reading end-to-end encrypted chats (WhatsApp, Snapchat, Telegram, Instagram DMs)
- Paid TURN relays for strict symmetric carrier NATs, paid transactional email SMTP, or automated cloud backups on Supabase Free
- iOS child companion app

---

## 🏗️ Architecture

<div align="center">
<img src="assets/diagrams/architecture.png" alt="Conceptual Family Protection Architecture Illustration" width="90%" />
</div>

```mermaid
flowchart LR
    subgraph Apps["Android Applications (Kotlin + Jetpack Compose)"]
        P["Daddy's Safety Parent\n(:app-parent • 10 Modules)"]
        K["Daddy's Safety Kids\n(:app-kids • 7 Modules)"]
    end

    subgraph Core["Shared Core Modules"]
        M[":core:model\nDomain, DNS Codec, Validators"]
        DS[":core:designsystem\nDual Theme, Charts, Components"]
        FB[":core:firebase\nAuth/FCM Status, DPM Inspector"]
        D[":core:data\nRoom, DataStore, OkHttp Client"]
    end

    subgraph Firebase["Firebase Spark ($0)"]
        FA["Firebase Authentication\n(Email/Pass + Anonymous)"]
        FCM["Firebase Cloud Messaging\n(HTTP v1 Push)"]
        FS["Cloud Firestore\n(Locked Default-Deny)"]
    end

    subgraph Supabase["Supabase Free ($0)"]
        EF["32 Edge Functions\n(RS256 JWKS Verify + Rate Limit)"]
        PG["PostgreSQL + RLS\n(Single Source of Truth)"]
    end

    P --> Core
    K --> Core
    P --> FA
    K --> FA
    P -- "Bearer Firebase ID Token" --> EF
    K -- "Bearer Firebase ID Token" --> EF
    EF --> PG
    EF -- "Service Account Secret" --> FCM
    FCM --> P
    FCM --> K
```

| Module | Responsibility |
|---|---|
| `:app-parent` | Parent command center, QR generator, `osmdroid` map, reports, biometric lock, home-screen widget |
| `:app-kids` | Transparent child dashboard, CameraX QR scanner, `UsageStatsManager`, `SafetyDnsVpnService`, `ScreenShareConsentService`, WorkManager sync, offline queue, home-screen widget |
| `:core:model` | Pure Kotlin domain models, `FamilyPolicyValidator`, `ScreenTimeCalculator`, `GeofenceMath`, `DnsPacketCodec`, `CommunicationTimeAnalyzer`, `HealthyHabitsCalculator`, `FocusStatusCalculator` |
| `:core:designsystem` | Material 3 dual theme (`DarkSafetyTokens` / `LightSafetyTokens`), reusable glass cards, animated ring/bar/donut charts, avatars, banners |
| `:core:firebase` | Safe `FirebaseStatusProvider` & `DeviceEnrollmentInspector` (`DevicePolicyManager`) |
| `:core:data` | `DaddySafetyDatabase` (Room), `EnrollmentPreferences` & `ThemePreferences` (DataStore), `PairingTokenCodec`, `SupabaseBackendClient`, `AuthRepository`, `FamilyRepository` |

---

## 🛠️ Technology Stack

| Layer | Technology | Status |
|---|---|---|
| Language & UI | Kotlin `2.2.10`, Jetpack Compose BOM `2025.05.00`, Material 3 `1.3.2` | Active |
| Architecture & DI | MVVM + Clean Architecture, Hilt `2.59.2`, KSP `2.3.6` | Active |
| Build System | Gradle `9.1.0` Kotlin DSL, AGP `9.0.1`, `compileSdk 35`, `minSdk 26` | Active |
| Identity & Push | Firebase Authentication + FCM HTTP v1 *(Spark \$0)* | Active |
| Database & API | Supabase PostgreSQL (RLS) + 32 Edge Functions *(Free \$0)* | Active |
| Cloud Firestore | Default-deny security rules (`allow read, write: if false`) | Unused by design |
| Local Storage & Sync | Room `2.7.2`, DataStore `1.1.7`, WorkManager `2.10.2` | Active |
| Maps & Media | `osmdroid` `6.1.20` (OpenStreetMap \$0), CameraX `1.4.2`, ZXing `3.5.3` | Active |
| Security & Location | `androidx.biometric` `1.1.0`, Fused Location Provider `21.3.0`, OkHttp `4.12.0` | Active |

---

## 📦 APK Distribution (DEBUG Builds Only)

> ⚠️ Both APKs below are **DEBUG builds** signed with the Android debug keystore. Do not distribute them as production releases.

| App | Staged Path | Size | SHA-256 |
|---|---|---|---|
| **Parent** | `release/parent/app-parent-debug.apk` | `25.44 MB` | `D2C65CD3D614DC0C5A7F6894AA1491D0B4ED12E68C5CBDE0B198377CB7739D8B` |
| **Kids** | `release/kids/app-kids-debug.apk` | `26.26 MB` | `4C99BB51A1FD290D3959F13E7E71B9E10C9E8647BE2DD1A677850E7EED9F2304` |

Binaries are excluded from Git via `.gitignore` — publish them as **GitHub Release** assets alongside [release/SHA256SUMS.txt](release/SHA256SUMS.txt) and [release/RELEASE_NOTES.md](release/RELEASE_NOTES.md).

Full step-by-step installation guide: **[docs/INSTALLATION.md](docs/INSTALLATION.md)**.

---

## 🚀 Development Setup

See **[docs/DEVELOPMENT.md](docs/DEVELOPMENT.md)** for full details. Quick commands:

**Windows (PowerShell):**
```powershell
.\gradlew.bat :core:model:test :core:data:testDebugUnitTest :app-parent:testDebugUnitTest :app-kids:testDebugUnitTest
.\gradlew.bat :app-parent:assembleDebug :app-kids:assembleDebug
node --test supabase/tests/security.test.mjs
```

**Linux / macOS:**
```bash
chmod +x gradlew
./gradlew :core:model:test :core:data:testDebugUnitTest :app-parent:testDebugUnitTest :app-kids:testDebugUnitTest
./gradlew :app-parent:assembleDebug :app-kids:assembleDebug
node --test supabase/tests/security.test.mjs
```

---

## ✅ Verification Snapshot

- **Kotlin Unit Tests:** `37 / 37` passing across `14` test suites (`:core:model`, `:core:data`, `:app-parent`, `:app-kids`)
- **Supabase Security Tests:** `10 / 10` passing (`node --test supabase/tests/security.test.mjs`)
- **Debug APK Builds:** Both `:app-parent:assembleDebug` and `:app-kids:assembleDebug` pass with `0` warnings, `0` errors
- **Live Backend Smoke Probes:** `13 / 13` updated/new Edge Functions return `HTTP 401` unauthenticated; all new tables block `anon` (`HTTP 401`)

---

## 🔒 Privacy & Security

- Transparent child-visible supervision — **no stealth icons, no covert call/mic/camera capture, no hidden SMS/chat interception**
- Consent-based location sharing & system-dialog approval for `MediaProjection`, `CAMERA`, `RECORD_AUDIO`, and `VpnService`
- Zero secrets in APKs or Git (`google-services.json`, `local.properties`, `*.jks`/`*.keystore`, `SUPABASE_SERVICE_ROLE_KEY`, `FIREBASE_SERVICE_ACCOUNT_JSON` are strictly excluded)
- `android:allowBackup="false"` on both APKs and restrictive RLS across all PostgreSQL tables

See [SECURITY.md](SECURITY.md), [docs/SECURITY.md](docs/SECURITY.md), and [docs/PERMISSIONS.md](docs/PERMISSIONS.md).

---

## 🗺️ Project Roadmap

- [x] **Milestone 1:** Android multi-module foundation, Jetpack Compose, Dual Dark/Light Design System & Navigation
- [x] **Milestone 2:** Firebase Auth, Supabase PostgreSQL hybrid backend, family limits & Co-Parent lifecycle
- [x] **Milestone 3:** Single-use QR pairing, CameraX/ZXing scanner & Device Enrollment inspection
- [x] **Milestone 4:** Screen-time limits, custom Study/Bedtime schedules, break reminders & Parent Pause/Resume
- [x] **Milestone 5:** App management, categories, per-app limits, install/uninstall alerts & Device Owner suspend/unsuspend
- [x] **Milestone 6:** Consent-based location, embedded `osmdroid` map, geofence transition alerts & retention pruning
- [x] **Milestone 7:** Emergency SOS (5s cancel), Emergency Contacts & offline auto-retry queue
- [x] **Milestone 8:** Transparent DNS `VpnService` web filter, Digital Safety & communication-app time breakdown
- [x] **Milestone 9:** Child-approved session consent flow, Reports/Share, Home-Screen Widgets & Biometric App Lock
- [ ] **Milestone 10:** Full two-phone physical-device QA, optional WebRTC media layer, Play policy review & release signing

---

## 📚 Documentation Index

| Document | Description |
|---|---|
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Module boundaries, design decisions & data flow |
| [docs/INSTALLATION.md](docs/INSTALLATION.md) | End-user APK install & enrollment instructions |
| [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) | JDK, SDK, Gradle & local setup guide |
| [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md) | Firebase Spark + Supabase hybrid setup |
| [docs/PERMISSIONS.md](docs/PERMISSIONS.md) | Active Android permissions & excluded capabilities |
| [docs/SECURITY.md](docs/SECURITY.md) | Technical threat model & hybrid trust architecture |
| [docs/TROUBLESHOOTING.md](docs/TROUBLESHOOTING.md) | Build, auth, QR, FCM & VPN troubleshooting |
| [docs/ROADMAP.md](docs/ROADMAP.md) | Milestone status & next steps |
| [docs/ON_DEVICE_QA_CHECKLIST.md](docs/ON_DEVICE_QA_CHECKLIST.md) | Two-phone physical-device verification checklist |
| [docs/RELEASE_SIGNING.md](docs/RELEASE_SIGNING.md) | Production keystore & release signing guide |
| [FEATURE_PARITY_AUDIT.md](FEATURE_PARITY_AUDIT.md) | Honest code-level audit vs. commercial benchmarks |
| [CHANGELOG.md](CHANGELOG.md) | Release history & recent changes |

---

## 👤 Author, Contributing & License

- **Maintainer:** Sashank Labala • [GitHub](https://github.com/labalasashank) • [Website](https://labalasashank.com) • `labalasashank@gmail.com`
- **Contributing:** See [CONTRIBUTING.md](CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)
- **Bug Reports & Features:** Use [.github/ISSUE_TEMPLATE/](.github/ISSUE_TEMPLATE/)
- **License:** Proprietary — All Rights Reserved. See [LICENSE](LICENSE).

<div align="center">
<sub>Built with transparency, privacy, and care for families.</sub>
</div>
