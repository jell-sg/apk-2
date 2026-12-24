# Ryuza Official Script v2.5.18 — Backup Naming & Preparation Guide

- Backup tab now displays a first-use guide for restoring Mobile Legends resources through Settings / Content Management / Repair before installing scripts.
- Automatic script backups now use stable `Backup_<ScriptName>.zip` names instead of timestamped `*_before_install_*` names.
- Restore safety uses one reusable `Backup_Restore_Safety.zip` slot, replacing it transactionally instead of generating another archive on every restore.
- Manual full-asset backup uses one stable `Backup_FullAssets.zip` archive.
- Existing legacy backup names are migrated in-place to a `Backup_` prefix when the Backup list is opened.
- Replacing an existing archive uses a temporary previous-file slot and restores the previous archive if the new commit fails.
- Backup deduplication still verifies exact paths, sizes, and CRCs before reusing an existing archive.

Version: 2.5.18 (versionCode 68)
Package: `com.ryuzaofficialscriptml`
