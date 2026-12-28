# Ryuza Official Script v2.5.17 — Restore Reliability Fix

- Replaced the generic script ZIP matcher for backup restore with a dedicated `restoreBackup` UserService transaction.
- Restores exact `Art/`, `Audio/`, and `UI/` relative paths from Ryuza backup archives.
- Stages and CRC-verifies every file before modifying live assets.
- Uses a per-file rollback directory during commit; if a write or verification fails, restores originals in reverse order.
- Preserves rollback data if rollback itself cannot finish.
- Verifies restored file count and uncompressed bytes on the app side before reporting success.
- Bumps Shizuku UserService version to 32 so the updated service is rebound.
- Version Code 67 / Version Name 2.5.17.
