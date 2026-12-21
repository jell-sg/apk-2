# Ryuza Official Script v2.1.0 — Save Skin & Catalog Refresh

## New: Simpan Skin
- Added a native Android **Simpan Skin** tab in the bottom navigation.
- Users can choose a ZIP from Android's document picker, enter a skin name, choose a category, and optionally add an HTTP/HTTPS cover image URL.
- The selected archive is copied into the app-private `files/saved_skins/` directory. It is not uploaded to Firebase or shared with a remote server.
- ZIP central-directory validation checks that the archive can be opened and contains entries, and records detected `Art`, `Audio`, `UI`, or combined asset-pack folders.
- Saved ZIP records persist across app restarts using local preferences. A saved item can be scanned and extracted later from the Catalog or Simpan Skin page.
- Users can delete a saved skin and its local ZIP through a confirmation dialog.
- Local archive size is limited to 2 GB and item count to 100,000. The existing Shizuku extractor still performs its own validation and path-safety checks before extraction.

## Catalog improvements
- Catalog now includes personal saved ZIP entries alongside the bundled skin catalog.
- Added filter modes for saved skins and a category filter for personal entries.
- Refreshed catalog cards with larger cover previews, category/status badges, clearer replace counts, and distinct actions for bundled entries versus locally saved ZIPs.
- Added a direct shortcut from the catalog and Home page to the new Save Skin page.

## Navigation and version
- Bottom navigation now has seven destinations: Home, Katalog, Simpan, Scan, History, More, and Setting. On narrow phones it scrolls horizontally so each destination remains tappable.
- App version: 2.1.0 (versionCode 15).

## Retained
- Firebase serial-key gate and hardened license checks.
- Shizuku scanner/extractor and target path `Android/data/com.mobile.legends/files/dragon2017/assets`.
- Native catalog, QRIS, VIP order, community links, history, error report, Safe Replace, Storage Checker, and live progress.
