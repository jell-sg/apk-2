# Ryuza Official Script — v2.5.13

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

- Version: `2.5.13` (versionCode `63`)
- JDK 17 / Gradle 8.11.1 / Android SDK 36
- Keep GitHub Actions secret `RYUZA_SIGNING_BUNDLE`.
- After a successful release build, set Firebase `/appControl/latestVersionCode` to `63` and `latestVersionName` to `2.5.13`.

## Compact Dynamic Bar

- In-app idle state uses a compact 104×28 dp pill at the top center, not a full-width banner.
- Active state expands smoothly to a width capped at 232 dp and collapses back to the compact pill.
- Optional Android **Display over other apps** permission enables a floating status pill while Ryuza is in the background.
- The floating pill is non-touchable and only displays Ryuza task status; it does not inspect other apps or capture screen content.
- Without overlay permission, the in-app Dynamic Island continues to work normally.
- Enable/adjust the permission from first-run setup or Settings → Dynamic Bar Infinix Style.
