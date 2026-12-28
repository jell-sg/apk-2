# v2.5.41 — Fix Icon Console

- VersionCode 91; Shizuku UserService 42.
- Move full preview and backup manifest replies to app-owned temporary file descriptors, retaining exact path comparisons and CRC checks. The legacy preview RPC retains its conservative Binder budget; the new RPC permits a bounded 64 MiB manifest.
- Use existing Codex install console for Fix Icon download and installation; download occupies the first 20% of overall progress, and its actual byte progress is displayed separately. Scan, preview, backup, and extraction report their actual stages. Tracked script overlap still requires restoring prior scripts; existing target files alone do not block the built-in repair flow.
- Show scan/preview/download failures in the console; prevent overlapping pending operations during patch preparation.
- Existing official patch URL, backup integrity checks, rollback, licensing, Firebase Rules and signing are unchanged.

Validation: Kotlin PSI syntax check, JVM backup and rollback tests, JSON/XML parse, ZIP integrity. Android compilation, Shizuku descriptor transport on device, and official patch download/install are not tested. The original device failure has not been confirmed without logs.
