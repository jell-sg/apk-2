# Ryuza Official Script v2.5.19 — Install Progress Sheet

- Replaced the old in-page install progress status with a centered, image-free installation sheet based on the supplied screenshot.
- Removed the hero/banner image entirely; the selected ZIP filename and Ryuza Install Engine label remain at the top.
- Added an Injecting/Backup status pill, elapsed timer, real progress percentage, green progress bar, and four stages: Scan, Patch, Tables, Deploy.
- Added a bounded Shizuku Engine Log panel with elapsed timestamps and concise process messages.
- Backup-before-overwrite and Shizuku extraction callbacks now update the same sheet.
- Progress is driven by actual backup/extractor callbacks; no timer-based fake progress is used.
- Success shows 100% and closes after a short hold. Failure stays visible with the actual error message and a Close button.
- Kept the compact Dynamic Bar for other app activities; only the script-install workflow uses this centered sheet.
- Existing Shizuku, extractor, backup/restore, catalog, Firebase, license, community activity, and one-secret signing features are retained.

Build: versionCode `69`, versionName `2.5.19`.
