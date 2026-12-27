# Ryuza Official Script — v2.5.19

Android package: `com.ryuzaofficialscriptml`

## Script installation UI

The script-install workflow uses a centered, image-free progress sheet based on the supplied reference screenshot. It contains:

- An `INJECTING` / `BACKUP` status pill and an elapsed-time badge.
- The selected ZIP filename and `RYUZA INSTALL ENGINE · SHIZUKU` label (no hero image/banner).
- A live progress headline, detail line, percentage, and green progress bar.
- Four stages: `Scan`, `Patch`, `Tables`, `Deploy`.
- A compact `ENGINE LOG` panel with elapsed timestamps and Shizuku status.
- A success state at 100% which closes after a short hold, or a persistent failure state with the actual error and a Close button.

Progress values are updated from the real backup and Shizuku extractor callbacks, not from a fake animation timer. The compact Dynamic Bar remains available for other app activities.

## Existing features retained

Shizuku UserService extraction, direct ZIP install, ZIP validation, verified backup/restore and duplicate prevention, Backup Center, Dynamic Bar, catalog and replace, Firebase license/presence/diagnostics/community feed, device intelligence, anti-tamper certificate verification, and single-secret signing using `RYUZA_SIGNING_BUNDLE`.

## Build

- Version: `2.5.19` (versionCode `69`)
- JDK 17 / Gradle 8.11.1 / Android SDK 36
- Keep GitHub Actions secret `RYUZA_SIGNING_BUNDLE`.
- After a successful release build, set Firebase `/appControl/latestVersionCode` to `69` and `/appControl/latestVersionName` to `2.5.19`.
- Firebase Rules do not need to change for this UI-only installation progress redesign.
