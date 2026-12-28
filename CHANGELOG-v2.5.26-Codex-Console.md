# 2.5.26 — Codex Console

- Remove the four installation checklist rows; enlarge scrollable terminal.
- Exact file events via IExtractCallback.onFileEvent, emitted by Shizuku for scanned, copied, installed and skipped files; local CRC verification emits backup verification events. No guessed filenames or extra ZIP pre-scan.
- Colored phase labels, full relative paths, batched redraw and most recent 300 lines with explicit omitted count.
- Smooth visual percentage animation (720 ms, 1050 ms at completion), success dialog held 3.3 seconds; no artificial sleep in file operations, honors Lite mode. Service return remains the completion signal.
- Version code 76, UserService 39. Backup and restore semantics unchanged. No signed APK/device test performed here.
