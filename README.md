# Ryuza Official Script — v2.5.27 Preview

Android package: `com.ryuzaofficialscriptml`

## Gaming Command Edition

Command Center, Skin Arsenal poster gallery and separate details, Script Deployment, Backup Vault with ZIP export, Shizuku Doctor, five-item dock, and dark vertical Live Install Console. The Storage & Client Setup gate remains mandatory. Only the existing Shizuku engine is integrated; no independent ADB or folder-access implementation was added. The extractor and AIDL are now retains UserService v38 from the Auto Skin Backup release.

See `CHANGELOG-v2.5.23-Gaming-Command.md` for changes and validation limits.

## Existing features retained

Shizuku UserService extraction, direct ZIP install, ZIP validation, verified backup/restore and duplicate prevention, Backup Center, Dynamic Bar, catalog and replace, Firebase license/presence/diagnostics/community feed, device intelligence, anti-tamper certificate verification, and single-secret signing using `RYUZA_SIGNING_BUNDLE`.

## Build

- Version: `2.5.27` (versionCode `77`)
- JDK 17 / Gradle 8.11.1 / Android SDK 36
- Keep GitHub Actions secret `RYUZA_SIGNING_BUNDLE`.
- After a successful release build, set Firebase `/appControl/latestVersionCode` to `77` and `/appControl/latestVersionName` to `2.5.27`.
- Firebase Rules do not need to change for this Storage & Client Setup gate.

## Mandatory Storage & Client Setup (2.5.23)

After license verification and any initial optional permission onboarding, Home is blocked until MLBB Global is detected, Shizuku permission is granted, the extractor responds, and a real temporary-file access test passes. Save & Continue repeats the test. The app does not persist a bypass flag. Wireless debugging can start Shizuku; independent ADB and SAF/legacy engines are not implemented. UserService version 37. See `CHANGELOG-v2.5.22-Storage-Client-Setup.md` for device tests and limitations.

## v2.5.24 — Automatic Skin Backup

Backup Vault no longer creates manual full backups. Install a skin ZIP; the engine backs up only existing matching asset paths before writing the script. One verified archive per skin filename is retained, preserving the first version of each path. Tap Pulihkan on its skin row to restore the saved files. Old full/safety archives remain in the legacy section. Restore does not remove files that did not exist before installation. Repair game resources before first backup to obtain clean assets.

Build with the existing GitHub Actions signing secret `RYUZA_SIGNING_BUNDLE`. Version code 74, version name 2.5.24, UserService v38. The `firebase-config/appControl-v2.5.24.json` file is a template; fill in release URL and SHA-256 only after building the signed APK.


## v2.5.25 Gaming Motion Edition
Version code 75. See CHANGELOG-v2.5.25-Gaming-Motion.md. Keep RYUZA_SIGNING_BUNDLE. After successful build use firebase-config/appControl-v2.5.25.json as a version metadata reference (preserve live update URL/hash and policy).

## v2.5.26 — Codex Console
UserService v39; see CHANGELOG-v2.5.26-Codex-Console.md. Firebase rules and signing unchanged.

## v2.5.27 Preview
Source development snapshot. Android build and device testing not verified. Do not publish Firebase update before successful build and testing.

## v2.5.28 — Dynamic Lobby & Secure Gateway
See CHANGELOG-v2.5.28.md. Updated admin HTML: admin/Ryuza-Admin-v2.5.28-Cyber-Control.html.
