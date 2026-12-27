# Changelog v2.2.5 — Presence Permission Fix

- Fixed presence write authorization: an authenticated user may write only to their own UID session node.
- Kept `/presence` reads restricted to admin accounts.
- Replaced `.sv` timestamp payload with a numeric timestamp anchored to Firebase HTTP Date and monotonic elapsed realtime.
- Retained strict validation for the two allowed session fields (`online`, `lastSeenAtMs`).
- Dashboard continues to display only users with active, non-expired licences.
- Android versionCode 30, versionName 2.2.5.
