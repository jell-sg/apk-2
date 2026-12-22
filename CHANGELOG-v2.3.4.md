# v2.3.4 — Server Update Gate & Admin Notifications

- Added server-controlled mandatory update gate using `/appControl/minSupportedVersionCode`.
- Added admin-configurable update link, latest version metadata, and maintenance mode.
- Added in-app admin notification inbox and Android notification display while app is active.
- Added admin dashboard controls for release policy, maintenance, and broadcast notifications.
- Added Realtime Database rules for app control and notifications.
- Version code: 38.

Note: Realtime Database announcements refresh while the app is active. Delivery when the app is fully closed requires FCM and a trusted server sender.
