# Capturing Real Application Screenshots

Conceptual illustrations live in `assets/promotional/`. **Do not commit conceptual illustrations as screenshots.**

Place verified screenshots captured from an Android emulator or physical device in:
- `assets/screenshots/parent/` — `dashboard.png`, `children.png`, `screen-time.png`, `apps.png`, `location.png`, `reports.png`, `alerts.png`, `settings.png`
- `assets/screenshots/kids/` — `home.png`, `screen-time.png`, `apps.png`, `safety-status.png`, `requests.png`, `sos.png`, `privacy.png`

## Quick Capture via ADB

```bash
adb exec-out screencap -p > assets/screenshots/parent/dashboard.png
adb exec-out screencap -p > assets/screenshots/kids/home.png
```

> **Privacy check:** Redact personal emails, real GPS coordinates, QR pairing tokens, and session IDs before committing screenshots.
