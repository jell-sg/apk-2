# Ryuza Official Script — 2.5.30 Global Stability Edition

Android package: `com.ryuzaofficialscriptml`. Version code 80, Shizuku UserService 39.

English is the default UI language; Bahasa Indonesia can be selected on the license screen or in Settings. Neural AI has been removed. Existing Cyber Glass, skin catalog, ZIP recognition, automatic skin backup, Codex logs, and Shizuku Doctor remain.

## Build and publish
Use the existing GitHub Actions Android workflow with JDK 17, Gradle 8.11.1 and Android SDK 36. Keep `RYUZA_SIGNING_BUNDLE` unchanged. Build and test on a device before publishing. Only after a successful release, update Firebase appControl to the new version if desired. Do not raise the minimum supported version automatically. No Firebase Rules change is required for this update.

See CHANGELOG-v2.5.30.md for tests and limitations. Historical changelogs describe earlier releases, not current functionality.

## Native VIP Commerce (v2.5.32 Preview)
See `vip-backend/README.md` for backend deployment, Firebase Rules merge, QRIS setup, and known limitations. No customer website or WebView.
