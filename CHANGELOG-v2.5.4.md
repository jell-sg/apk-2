# Ryuza Official Script v2.5.4

- Added install-success event reporting to Firebase at `/scriptInstallEvents/{licenseUid}/{eventId}`.
- Event payload stores only `fileName` and `createdAtMs`; no ZIP contents or source folder path are uploaded.
- Added an Admin dashboard activity page with realtime updates and optional browser notifications.
- Firebase rules restrict event writes to the authenticated, active licence owner and reads to admins.
- Version code 54 / version name 2.5.4.

Events are recorded only after the Shizuku extractor returns a successful result.
