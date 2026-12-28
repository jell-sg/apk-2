# v2.5.31 (81) — Stability Preview
- Installation rollback restores overwritten files and removes newly written files when a caught installation error occurs. Recovery copies remain on rollback failure. An unresolved rollback directory blocks subsequent installs; process death recovery is not automated.
- Preview returns complete normalized paths within a conservative IPC size limit; larger archives are rejected rather than silently sampled. Known overlapping paths from tracked installs and backups block overwrite mode. Old untracked modifications cannot be detected reliably.
- Tracks successful file paths for future conflict checks; normal restore still does not remove newly added files. Do not treat history as verified installed state.
- Exact skin match required for ZIP/history/backup thumbnails; image decode capped via sampling and download limited to 16 MB. Quick deployment precedes smaller showcase on Home.
- Three additional translations; existing dynamic text translation remains incomplete. AI remains removed. UserService 40. Firebase rules and signing unchanged; admin unchanged.
- Tested JVM rollback (including injected rename failure), backup merge and Kotlin syntax; Android compilation, Shizuku and Firebase runtime testing not performed.
