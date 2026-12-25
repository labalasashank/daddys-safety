# Architecture & Dependency Matrix

## Module Architecture

```
:app-parent  ──┐
               ├──► :core:designsystem ──┐
:app-kids    ──┤                         ├──► :core:model
               └──► :core:firebase     ──┘
```

- **`:core:model`** (JVM Kotlin): Pure domain entities (`Family`, `UserAccount`, `ChildProfile`, `DeviceRecord`, `PairingSession`, `AppUsageRecord`, `AppRestrictionRule`, `ScreenTimePolicy`, `LocationSharingState`, `GeofenceZone`, `SafetyNotification`, `EmergencyEvent`, `MonitoringSession`, `AuditLogEntry`) plus `EnrollmentMode`, `FamilyRole`, `CapabilityState`, and `FirebaseRuntimeStatus`.
- **`:core:designsystem`** (Android library, Compose): Material 3 dark color scheme, typography, shapes, glassmorphic cards, hero cards, vector shield logo, badges, metric tiles, and action buttons.
- **`:core:firebase`** (Android library, Hilt + Firebase BOM): Collection name constants (14 collections), safe `FirebaseStatusProvider`, and real `DeviceEnrollmentInspector`.
- **`:app-parent`** (Android application, Hilt + Compose + Navigation): Parent console with 8 modules (`Dashboard`, `Children`, `App Management`, `Location`, `Screen Time`, `Reports`, `Alerts`, `Settings`).
- **`:app-kids`** (Android application, Hilt + Compose + Navigation): Child app with 7 modules (`Home`, `My Screen Time`, `App Restrictions`, `Safety Status`, `Requests`, `Emergency SOS`, `Privacy & Permissions`).

## Pinned Dependency Versions (`gradle/libs.versions.toml`)

Chosen specifically for **Java 25**, **Gradle 9.1.0**, **AGP 9.0.1**, and **local `compileSdk = 35` / `minSdk = 26`**:

| Dependency | Version | Notes |
|---|---|---|
| Gradle | `9.1.0` | Native Java 25 support |
| Android Gradle Plugin | `9.0.1` | Built-in Kotlin (2.2.10 baseline) |
| Kotlin plugins (Compose / Serialization) | `2.2.10` | Matches AGP 9.0.1 built-in Kotlin |
| KSP | `2.3.6` | Compatible with AGP 9.0.1 built-in Kotlin |
| Hilt | `2.59.2` | First Hilt line with AGP 9.0 support |
| Google Services plugin | `4.4.4` | Applied conditionally when `google-services.json` exists |
| Compose BOM | `2025.05.00` | Compatible with `compileSdk = 35` |
| `androidx.core:core-ktx` | `1.15.0` | Targets API 35 (`1.16+` requires API 36) |
| `androidx.activity:activity-compose` | `1.10.1` | Targets API 35 (`1.11+` requires API 36) |
| `androidx.lifecycle` | `2.9.0` | Stable API 35 release |
| `androidx.navigation:navigation-compose` | `2.9.0` | Type-safe modern Navigation |
| `androidx.hilt:hilt-navigation-compose` | `1.2.0` | ViewModel injection in Compose |
| Room | `2.7.2` | Declared in catalog for Milestone 2+ |
| DataStore Preferences | `1.1.7` | Declared in catalog for Milestone 2+ |
| WorkManager | `2.10.2` | Declared in catalog for Milestone 2+ |
| Firebase BOM | `33.15.0` | Auth, Firestore, Messaging, Functions, App Check |
| Coroutines / Serialization | `1.10.2` / `1.8.1` | Async & domain serialization |
| JUnit / Espresso | `4.13.2` / `3.6.1` | Unit & UI test foundations |

## Architectural Security Principles

1. Never trust sensitive writes directly from Android clients (`firestore.rules` defaults all writes to `false` until Cloud Functions Admin SDK endpoints are implemented).
2. No hardcoded API keys or credentials anywhere in git.
3. No fake telemetry or simulated success states when Firebase is unconfigured.
4. Release builds enable R8 minification & resource shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`).
