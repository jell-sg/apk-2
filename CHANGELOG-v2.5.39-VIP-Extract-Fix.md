# v2.5.39 — VIP Extract Transfer Fix (preview)

- Verify all downloaded ZIP file entries (size and CRC) before Shizuku handoff, limit 100,000 entries and 2 GiB expanded.
- Transfer private VIP cache archives via reliable pipes; extractor checks for transfer errors after staging.
- Open extraction descriptors after verified backup completes.
- Explicit missing-file message and validation stage at VIP handoff.
- UserService 41, versionCode 89. Existing VIP authorization, backup, conflict protection and rollback unchanged.
- Keep v2.5.38 admin and existing Spark rules. No new Firebase setup.
- Actual device failure cause unconfirmed; build and Shizuku device testing required. Pipe staging can use additional temporary disk space.
