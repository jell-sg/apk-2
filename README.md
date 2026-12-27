# Ryuza Official Script — v2.5.23

Android package: `com.ryuzaofficialscriptml`

## Gaming Command Edition

Command Center, Skin Arsenal poster gallery and separate details, Script Deployment, Backup Vault with ZIP export, Shizuku Doctor, five-item dock, and dark vertical Live Install Console. The Storage & Client Setup gate remains mandatory. Only the existing Shizuku engine is integrated; no independent ADB or folder-access implementation was added. The extractor and AIDL are unchanged (UserService v37).

See `CHANGELOG-v2.5.23-Gaming-Command.md` for changes and validation limits.

## Existing features retained

Shizuku UserService extraction, direct ZIP install, ZIP validation, verified backup/restore and duplicate prevention, Backup Center, Dynamic Bar, catalog and replace, Firebase license/presence/diagnostics/community feed, device intelligence, anti-tamper certificate verification, and single-secret signing using `RYUZA_SIGNING_BUNDLE`.

## Build

- Version: `2.5.23` (versionCode `73`)
- JDK 17 / Gradle 8.11.1 / Android SDK 36
- Keep GitHub Actions secret `RYUZA_SIGNING_BUNDLE`.
- After a successful release build, set Firebase `/appControl/latestVersionCode` to `73` and `/appControl/latestVersionName` to `2.5.23`.
- Firebase Rules do not need to change for this Storage & Client Setup gate.

## Mandatory Storage & Client Setup (2.5.23)

After license verification and any initial optional permission onboarding, Home is blocked until MLBB Global is detected, Shizuku permission is granted, the extractor responds, and a real temporary-file access test passes. Save & Continue repeats the test. The app does not persist a bypass flag. Wireless debugging can start Shizuku; independent ADB and SAF/legacy engines are not implemented. UserService version 37. See `CHANGELOG-v2.5.23-Storage-Client-Setup.md` for device tests and limitations.
