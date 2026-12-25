# Permissions Matrix

> See [PERMISSIONS_MATRIX.md](PERMISSIONS_MATRIX.md) for the original detailed matrix.

## Summary of Active Permissions

| App | Permission | Purpose | Distribution / Consent Note |
|---|---|---|---|
| **Parent** | `INTERNET`, `ACCESS_NETWORK_STATE` | Supabase API, Firebase Auth/FCM, `osmdroid` map tiles | Standard install-time |
| **Parent** | `POST_NOTIFICATIONS` | Receive SOS, geofence, request & safety alerts | Runtime (Android 13+) |
| **Kids** | `INTERNET`, `ACCESS_NETWORK_STATE` | Policy sync, check-ins, SOS, DNS forwarding | Standard install-time |
| **Kids** | `POST_NOTIFICATIONS` | Reminders, visible session & VPN indicators | Runtime (Android 13+) |
| **Kids** | `PACKAGE_USAGE_STATS` | Daily screen time & app usage (`UsageStatsManager`) | Special App Access |
| **Kids** | `ACCESS_FINE_LOCATION` / `COARSE_LOCATION` | Consent-based sharing & optional SOS coordinates | Runtime, visible toggle |
| **Kids** | `ACCESS_BACKGROUND_LOCATION` | Reserved for future continuous geofencing | **Note:** Remove or disclose prominently before Play submission |
| **Kids** | `CAMERA` | QR pairing & child-approved visible video calls | Runtime, explicit prompt |
| **Kids** | `RECORD_AUDIO` | Child-approved visible video/audio calls | Runtime, explicit prompt |
| **Kids** | `FOREGROUND_SERVICE` + `MEDIA_PROJECTION` / `CAMERA` / `MICROPHONE` | Persistent visible notifications during active sessions | Android 14+ FGS types |
| **Kids** | `BIND_VPN_SERVICE` | Opt-in local DNS web filter (`SafetyDnsVpnService`) | System VPN consent dialog |

## Explicitly Excluded Capabilities
- Covert call recording, secret microphone activation, silent camera capture, hidden screenshots
- `READ_CALL_LOG` harvesting & hidden SMS interception
- Reading end-to-end encrypted chats (WhatsApp, Snapchat, Telegram, Instagram DMs)
