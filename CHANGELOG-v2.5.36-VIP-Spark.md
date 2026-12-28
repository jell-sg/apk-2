# v2.5.36 VIP Spark Preview
- VIP uses Firebase Authentication and Realtime Database only.
- New orders in vipSparkOrders, private links in vipSparkDownloads. Legacy orders are retained but not migrated.
- Publish database.rules.json, enable Anonymous Authentication, use matching admin HTML. No Functions deployment.
- Admin approves manually and generates a cryptographically random serial. Serial is bound to the original anonymous customer account. Reinstall/clear app data can lose this identity.
- External download links can still be shared after access.
- Existing APK license and Shizuku unchanged.
- Android build and Firebase live rules not tested.
