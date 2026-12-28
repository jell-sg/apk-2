# Ryuza v2.5.18 — Backup Naming & Guide

## Backup naming

- Per-script automatic backup: `Backup_<ScriptName>.zip` (example: `Backup_YSS_Collector.zip`).
- Manual full assets backup: `Backup_FullAssets.zip`.
- Reusable safety copy before restore: `Backup_Restore_Safety.zip`.
- All files remain in one app-private directory: `files/RyuzaBackups/`.
- Legacy `before_restore_*` and `*_before_install_*` names are normalized when Backup Center loads.

## First-use Backup guide

When users open the Backup tab, Ryuza explains the requested Mobile Legends resource repair flow:
1. Open Mobile Legends Settings.
2. Open Content Management / Resource Management.
3. Choose Repair and tap Start.
4. Wait until repair completes.
5. Return to Ryuza and install the desired script. Ryuza automatically creates a matching `Backup_<ScriptName>.zip` if old assets are about to be overwritten.

The guide can be suppressed with its checkbox. No Firebase Rules or signing Secret change is required.
