# v2.5.24 — Automatic Skin Backup

- All normal installation paths now use Backup & Pasang. Shizuku identifies existing assets by the exact relative path of selected entries in the skin ZIP. It does not make a full asset backup.
- Before installation begins, matching existing assets are archived and verified by entry count, size, path and CRC. A failed backup stops installation. If no matching assets exist, no empty ZIP is created.
- One archive slot per skin ZIP filename. The original saved bytes for each path are kept across repeated installations. If the same ZIP name later adds paths, new existing assets are appended after verifying the merged archive. The previous archive remains until atomic commit. Different skin names are kept separately rather than sharing a single archive.
- Backup Vault shows the skin name, filename, date, size, entry count and restore/export/delete actions. Manual full backup action and its pending route are removed. Existing full/safety ZIPs remain under a legacy archive section.
- Restore uses the existing staged CRC-verified rollback implementation. No new visible safety ZIP is created. Flat PACK backups use an explicit virtual PACK root to restore exact relative paths.
- Original means the file present before its first backup for that skin, not necessarily pristine game data. Repair resources before installing if previous mods are present. Overlapping skins may affect each other; restore only the desired archived paths. Files added by a script with no prior version are not removed by restore.
- Version code 74; Shizuku UserService v38. Signing/Firebase Rules unchanged.

Validation: Kotlin PSI syntax check, executable JVM test of backup merge/path handling, configuration and ZIP integrity. No full Android build or device integration test was available.
