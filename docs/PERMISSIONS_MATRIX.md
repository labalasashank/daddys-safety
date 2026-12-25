# Permissions & Android Capability Compatibility Matrix

Daddy's Safety explicitly distinguishes what Android supports in **Standard Supervision**, **Advanced Supervision (Device Owner)**, and what is **not supported / prohibited**.

| Capability | Permission / API | Standard Supervision | Advanced Supervision (Device Owner) | Milestone |
|---|---|---|---|---|
| App usage statistics | `PACKAGE_USAGE_STATS` (`UsageStatsManager`) | Supported (user grants in Special App Access) | Supported | M3 |
| Installed app inventory | `PackageManager` (with Play policy visibility) | Partial (launcher/visible packages) | Full managed profile/device scope | M3 |
| Suspend / block apps | `DevicePolicyManager.setPackagesSuspended` | **Not supported** by OS without Device Owner (uses soft reminders/limits only) | **Supported** | M3 |
| Prevent uninstall / tamper | `DevicePolicyManager.setUninstallBlocked` | **Not supported** | **Supported** | M2 |
| Remote lock device | `DevicePolicyManager.lockNow` | **Not supported** | **Supported** | M5 |
| Unrestricted remote unlock | N/A | **Not supported** (Android security model protects user credential) | **Not supported** (recovery uses authorized reset-token policy only) | N/A |
| Current location sharing | `ACCESS_FINE_LOCATION` + Fused Location Provider | Supported (consent-based, visible) | Supported (consent-based, visible) | M4 |
| Background geofences | `ACCESS_BACKGROUND_LOCATION` | Supported with explicit "Allow all the time" + notification | Supported | M4 |
| Push alerts & reminders | `POST_NOTIFICATIONS` (Android 13+) + FCM | Supported | Supported | M4–M5 |
| QR code pairing | `CAMERA` + CameraX | Supported | Supported | M2 |
| Screen sharing | `MediaProjection` | Supported **only** with child approval + OS capture dialog + visible indicator | Same — OS always requires user consent | M5 |
| Video/audio call | `CAMERA` + `RECORD_AUDIO` + WebRTC | Supported **only** with child approval + visible indicator | Same | M5 |
| Call history / SMS controls | Restricted Play permissions | Limited by regional law & Play Store distribution policy | Same | M4/Policy review |
| Covert call recording / secret mic / stealth SMS / spyware | Prohibited | **Never implemented** | **Never implemented** | Never |

## Advanced Supervision (Device Owner) Provisioning Note

Android requires Device Owner provisioning via enterprise enrollment (QR/NFC/ADB during initial setup), which typically requires a **factory reset** on an existing personal device. Daddy's Safety will never claim that granting ordinary app permissions enables Device Owner capabilities.
