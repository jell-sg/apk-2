# Ryuza Official Script v2.5.16 — Backup Center

- Added a dedicated Backup tab in bottom navigation.
- Added full asset backup for existing Art, Audio, and UI folders.
- Backup archives are stored in app-private `files/RyuzaBackups`.
- Every archive is verified for safe paths, entry count, size, and CRC before it is listed as valid.
- Added restore with a safety backup of currently replaced files.
- Added deletion with confirmation and duplicate backup reuse.
- Preserved existing automatic pre-install backup and deduplication.
- Bumped Shizuku UserService version to 31 for the new AIDL method.
