# Ryuza Official Script v2.0.0 — Native Catalog Edition

## Integrated from downloadlite(1).html into Android-native UI
- Native Katalog Skin page with 192 bundled catalogue entries and 1,319 replace choices.
- Native search, category filter, favorites, and recently viewed filters.
- Native replace selector and Download Center modal.
- Free external download action and paid QRIS dialog with bundled QRIS image.
- VIP order popup with benefits, price list, Top 5 list, and WhatsApp handoff.
- Native share sheet and WhatsApp report-link action.
- Community and APK Tools page (YouTube, WhatsApp Channel, Saweria, MT Manager, Shizuku, ZArchiver).
- Skin thumbnails load asynchronously into native ImageViews and are cached in memory.

## Preserved
- Firebase serial-key gate.
- Shizuku ZIP scanner and extractor.
- Destination `/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets`.
- Art/Audio/UI and combined asset-pack ZIP structure support.
- Nebula UI, mascot icon, fullscreen, History, Safe Replace, Storage Checker, and extraction progress.

## Notes
- Catalogue entries, option names, and replace URLs are bundled in `app/src/main/assets/catalog.json`.
- The QRIS image is bundled at `app/src/main/res/drawable-nodpi/ryuza_qris.png`.
- Skin thumbnails need internet because the source HTML supplied image URLs rather than local image files.
- Favourites, catalog history, replace selection, and download counts are stored locally with SharedPreferences.
- No WebView or HTML page is used for the new catalogue interface.
