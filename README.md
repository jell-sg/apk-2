# Ryuza v2.5.42 — Asset Path Fix

Preserves the AstcInPack asset directory during scan, preview, backup and extraction. Genuine destination duplicates, including case-only collisions, remain rejected. Reconnect Shizuku after upgrading to UserService 43. See CHANGELOG-v2.5.42-Asset-Path-Fix.md.

# Ryuza v2.5.41 — Fix Icon Console

Build with the existing GitHub Actions workflow and signing secret RYUZA_SIGNING_BUNDLE. Use admin/Ryuza-Admin-v2.5.40-Clean-Studio.html. Back up deployed database rules and compare before publishing database.rules.json; legacy VIP nodes are denied, not deleted. Existing paid orders should be settled separately. Ordinary skin QRIS quick access and voluntary support are unchanged. Android build and live Firebase not tested.

Fix Icon now shares the normal install console, including download, scan, preview, backup and installation. Full preview and backup manifests use app-owned file descriptors (UserService 42), rather than a large Binder string reply. Existing tracked conflicts remain blocked. Reconnect Shizuku after upgrading. Admin HTML and database rules remain unchanged. See CHANGELOG-v2.5.41-Fix-Icon-Console.md.

## v2.5.44 Engine Stability
See [changelog and tests](CHANGELOG-v2.5.44-Engine-Stability.md). Reconnect Shizuku after updating; Firebase Rules and admin are unchanged.

## v2.5.45 — RYUZA Neon Reimagine
See CHANGELOG-v2.5.45-Neon-Reimagine.md. UI redesign preview; build with the existing GitHub Actions workflow and test on a device.

### 2.5.46 — Neon Quality Audit
See `CHANGELOG-v2.5.46-Neon-Quality-Audit.md` for findings, actual checks and outstanding device tests. The standalone engine regression tests can be run with `bash tests/run-regression.sh` on a system with Kotlin CLI and JDK.

### 2.5.47 — Neon Version Guardian
See `CHANGELOG-v2.5.47-Version-Guardian.md` for deployment order, update lock, limitations and recovery steps.
