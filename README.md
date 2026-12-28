# Ryuza v2.5.42 — Asset Path Fix

Preserves the AstcInPack asset directory during scan, preview, backup and extraction. Genuine destination duplicates, including case-only collisions, remain rejected. Reconnect Shizuku after upgrading to UserService 43. See CHANGELOG-v2.5.42-Asset-Path-Fix.md.

# Ryuza v2.5.41 — Fix Icon Console

Build with the existing GitHub Actions workflow and signing secret RYUZA_SIGNING_BUNDLE. Use admin/Ryuza-Admin-v2.5.40-Clean-Studio.html. Back up deployed database rules and compare before publishing database.rules.json; legacy VIP nodes are denied, not deleted. Existing paid orders should be settled separately. Ordinary skin QRIS quick access and voluntary support are unchanged. Android build and live Firebase not tested.

Fix Icon now shares the normal install console, including download, scan, preview, backup and installation. Full preview and backup manifests use app-owned file descriptors (UserService 42), rather than a large Binder string reply. Existing tracked conflicts remain blocked. Reconnect Shizuku after upgrading. Admin HTML and database rules remain unchanged. See CHANGELOG-v2.5.41-Fix-Icon-Console.md.
