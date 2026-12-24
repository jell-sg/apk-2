# Ryuza Official Script — v2.5.12

Android app package: `com.ryuzaofficialscriptml`

## Direct install (Scanner tab removed)

- Home button **PASANG SCRIPT** opens Android's ZIP file picker.
- Home shortcut **Pilih & Pasang** does the same.
- Bottom navigation has six destinations: Home, Skin, Pasang, Log, Info, and Settings.
- The former Scanner workspace is hidden and is used only internally for ZIP validation; it is not a visible tab or a required navigation step.
- The Pasang page includes **PILIH FILE ZIP & PASANG** and a list of ZIP files found under Download.
- Picking a ZIP starts validation automatically. The app then runs storage/conflict preview and continues directly to installation when safe. If destination files conflict, it asks before overwriting.

## Kept features

Shizuku UserService extraction, ZIP validation, Dynamic Island progress, install history, Firebase license/presence/diagnostics/community events, catalog, replace choices, and the single-secret signing workflow remain included.

## Build

- Version: `2.5.12` (versionCode `62`)
- JDK 17 / Gradle 8.11.1 / Android SDK 36
- Keep GitHub Actions secret `RYUZA_SIGNING_BUNDLE`.
- After a successful release build, set Firebase `/appControl/latestVersionCode` to `62` and `latestVersionName` to `2.5.12`.
