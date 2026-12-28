# VIP Spark setup
1. Backup currently deployed Rules and database. Merge or publish database.rules.json after comparing existing app rules.
2. Enable Anonymous sign-in in Firebase Authentication. Keep Email/Password for admins.
3. Open matching Ryuza-Admin-v2.5.36-VIP-Spark.html and sign in with existing admin. Save WhatsApp and products.
4. Build APK via existing GitHub Actions, test with a small order before release.
5. Customer makes order, pays QRIS, sends proof; admin checks actual payment then approves.
No Cloud Functions or Blaze required. Do not grant public write access. Old orders are not migrated; review old vipOrders/vipCustomerOrders manually.
