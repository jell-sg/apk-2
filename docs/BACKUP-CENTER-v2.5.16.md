# Backup Center v2.5.16

## Tab Backup
- Added a dedicated BACKUP tab in the bottom navigation.
- Lists app-private backup ZIP archives from `files/RyuzaBackups`.
- Each row shows archive name, date, compressed size, entry count, uncompressed size, and verification state.
- Corrupt/unverified archives cannot be restored but can be deleted.

## Create full backup
- Uses the Shizuku UserService to archive existing files below `Art`, `Audio`, and `UI`.
- Preserves each file's relative path so the standard extractor can restore it.
- Streams archive data over a pipe into app-private storage.
- Checks entry count, total bytes, exact paths, CRC32, and file metadata before committing the ZIP.
- Reuses an identical verified backup to avoid duplicate storage.
- Maximum uncompressed backup size follows the extractor's 2 GB safety limit.

## Restore
- Re-verifies all ZIP entries and CRC values before restore.
- Accepts only paths under Art, Audio, and UI.
- Creates a safety backup of the current files that will be overwritten.
- Restores through the existing Shizuku extractor with atomic per-file writes.
- Does not delete files that are absent from the selected backup; it overwrites matching paths only.

## Storage and privacy
- Backup archives are private to the app and stored under `files/RyuzaBackups`.
- Uninstalling the app or clearing app data removes these backups. Users should export important backups before uninstalling or clearing data.
- No backup contents or filenames are uploaded to Firebase.
