# Ryuza Official Script — v2.5.14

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

- Version: `2.5.14` (versionCode `64`)
- JDK 17 / Gradle 8.11.1 / Android SDK 36
- Keep GitHub Actions secret `RYUZA_SIGNING_BUNDLE`.
- After a successful release build, set Firebase `/appControl/latestVersionCode` to `64` and `latestVersionName` to `2.5.14`.

## Compact Dynamic Bar

- In-app idle state uses a compact 104×28 dp pill at the top center, not a full-width banner.
- Active state expands smoothly to a width capped at 232 dp and collapses back to the compact pill.
- Optional Android **Display over other apps** permission enables a floating status pill while Ryuza is in the background.
- The floating pill is non-touchable and only displays Ryuza task status; it does not inspect other apps or capture screen content.
- Without overlay permission, the in-app Dynamic Island continues to work normally.
- Enable/adjust the permission from first-run setup or Settings → Dynamic Bar Infinix Style.

## Automatic pre-install backup (v2.5.14)

- When the user chooses **TIMPA FILE LAMA**, Ryuza first scans the selected ZIP and matches its target paths against the existing MLBB `assets` folder.
- Only files that are about to be overwritten are copied. The backup ZIP preserves the exact relative path names used by the installer (for example `Art/...`, `Audio/...`, or `UI/...`).
- Backup creation is streamed from the Shizuku UserService to the app process and saved privately at `files/RyuzaBackups/`. The original asset files are not modified during this step.
- Before installation continues, the app re-opens the backup ZIP, reads every entry to verify CRCs, and checks the entry count, total uncompressed bytes, and exact path set.
- If the backup cannot be created or verified, installation is cancelled. This is intentional: Ryuza never overwrites existing files when their backup failed.
- When the user chooses **LEWATI FILE LAMA**, those existing files are not overwritten, so a backup is not required. When there are no conflicts, no backup archive is created.
- Backup files are kept inside the app-private directory and are removed if the app is uninstalled or its app data is cleared.


## Duplicate backup prevention (v2.5.15)

- Before committing a new backup, Ryuza checks existing backup ZIPs by entry count and total uncompressed bytes.
- It then compares every relative path, individual file size, and CRC32. Same-size but different file content is not treated as a duplicate.
- A possible existing match is fully read and CRC-verified before being reused.
- When an identical verified archive exists, Ryuza deletes the new temporary copy and records the existing backup instead of saving a duplicate.
- If no exact match exists, a new backup is saved normally. If the temporary duplicate cannot be removed, installation is cancelled safely.

Build version: `2.5.15` (versionCode `65`). No Firebase Rules change is required.

## Backup Center v2.5.16

The app now includes a dedicated Backup tab for full Art/Audio/UI backup management. Archives are stored in app-private `files/RyuzaBackups`. Restore verifies archive contents and first creates a safety backup of files it will replace.


## v2.5.17 Restore Reliability Fix

Backup restore now uses a dedicated exact-path restore transaction instead of the general script ZIP category matcher. It stages and CRC-checks all backup entries under the assets root before replacing files, keeps rollback copies during the commit, verifies restored sizes/counts, and preserves rollback data if rollback cannot complete. Shizuku UserService version is 32.
