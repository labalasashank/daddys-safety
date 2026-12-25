# Daddy's Safety — Debug Pre-Release Notes

> **⚠️ WARNING: DEBUG BUILDS ONLY**  
> Both APKs below are **debug builds** signed with the standard Android debug keystore. They are intended for development, testing, and evaluation — **not** production distribution.

## Verified APK Artifacts

| Application | File | Size | SHA-256 Checksum |
|---|---|---|---|
| **Daddy's Safety Parent** | `release/parent/app-parent-debug.apk` | `26,672,859` bytes (`25.44 MB`) | `D2C65CD3D614DC0C5A7F6894AA1491D0B4ED12E68C5CBDE0B198377CB7739D8B` |
| **Daddy's Safety Kids** | `release/kids/app-kids-debug.apk` | `27,533,536` bytes (`26.26 MB`) | `4C99BB51A1FD290D3959F13E7E71B9E10C9E8647BE2DD1A677850E7EED9F2304` |

See [SHA256SUMS.txt](SHA256SUMS.txt) for machine-readable checksums.

## Verify Integrity

**Windows (PowerShell):**
```powershell
Get-FileHash .\app-parent-debug.apk -Algorithm SHA256
Get-FileHash .\app-kids-debug.apk -Algorithm SHA256
```

**Linux / macOS:**
```bash
sha256sum app-parent-debug.apk app-kids-debug.apk
```

## Distribution Note

APK binaries are excluded from Git commits via `.gitignore` to keep repository history lightweight. When publishing on GitHub, attach both debug APKs directly to a **GitHub Release** tag (e.g., `v0.9.0-debug`) along with these checksums.

## Configuration Requirement

Cloud features require a configured Firebase Spark project (`google-services.json`) and Supabase Free project (`SUPABASE_URL` + publishable `SUPABASE_ANON_KEY` in `local.properties`). See [docs/FIREBASE_SETUP.md](../docs/FIREBASE_SETUP.md).
