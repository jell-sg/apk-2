# Ryuza Official Script v2.1.9 — Live Users & Serial Key Statistics

- APK now publishes a private per-user presence heartbeat to Firebase Realtime Database while the application is in the foreground.
- Presence is written only to `/presence/{authUid}/{sessionId}` using the signed-in serial-key account; raw serial keys are never sent to the presence node.
- Presence refreshes every 45 seconds and is marked offline when the app leaves the foreground. A stale heartbeat is treated as offline after 90 seconds, including after force-stop or loss of network.
- Admin dashboard now shows online users, active serial keys, total registered serial keys, and a live list of online licence owners with masked key suffixes.
- Realtime Database rules allow a valid licence account to write only its own presence session; only admin accounts can read presence data.
- Updated `database.rules.json` files must be published in Firebase Console before the new live monitoring appears.
- Existing ZIP scanning, extraction, Shizuku, and ZIP error recovery behavior is retained.

APK build and live Firebase/device validation still need to be run through GitHub Actions and on a real device.
