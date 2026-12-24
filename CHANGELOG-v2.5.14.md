# Ryuza Official Script v2.5.14 — Automatic Pre-install Backup

## Added
- Automatic backup before overwrite installation.
- Backup matches the selected source ZIP's asset paths against existing MLBB assets.
- The backup archive preserves the exact relative directory structure used by the installer.
- Backup progress is shown through the compact Dynamic Bar and install progress text.
- Backup archives are stored in the app-private `files/RyuzaBackups/` directory.

## Safety
- Only files that will actually be overwritten are backed up; skipped files are not touched.
- Backup ZIP is validated by reopening every entry, checking CRC through full reads, file count, total uncompressed bytes, and path set.
- If backup creation or verification fails, the new script is not installed.
- No Firebase Rules or signing-secret changes are required.

## Build
- Version name: `2.5.14`
- Version code: `64`
- Shizuku UserService version: `30`
