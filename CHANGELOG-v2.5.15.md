# Ryuza Official Script v2.5.15 — Backup Size & Duplicate Guard

## Added
- Checks the total uncompressed backup size and entry count before considering an existing backup reusable.
- Compares exact relative paths, per-file sizes, and CRC32 values so same-sized but different files are never treated as duplicates.
- Reuses an existing backup only after its ZIP content is fully verified.
- Deletes the newly-created temporary duplicate and keeps the existing verified archive.
- Dynamic Island now reports when an existing backup was reused.

## Safety
- A matching total size alone is not sufficient: exact path, per-file size, and CRC must also match.
- Existing candidate ZIPs are fully read and verified before reuse.
- If the duplicate temporary file cannot be removed, installation is cancelled.
- If no exact duplicate is found, a new verified backup is saved as before.
- No Firebase Rules or signing-secret changes are required.

## Build
- Version name: `2.5.15`
- Version code: `65`
- Shizuku UserService version: unchanged from v2.5.14
