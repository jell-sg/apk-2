# Ryuza Official Script v2.1.5 — Shizuku & Extractor Reliability Fix

Aplikasi Android untuk memindai dan mengekstrak folder asset dari ZIP ke lokasi Mobile Legends melalui Shizuku.

## Tujuan ekstraksi

`/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets`

## Struktur ZIP yang didukung

- Folder terpisah `Art/`, `Audio/`, dan `UI/`, termasuk jika berada di dalam folder induk.
- Folder gabungan yang nama foldernya mengandung `art_ui_audio_astcinpack` atau `art_ui_audio`.
- Hanya isi folder asset yang cocok yang diekstrak; struktur subfolder di dalam folder asset dipertahankan.

## Halaman aplikasi

- Home
- Katalog Skin (native Android)
- Simpan Skin (pilih ZIP, beri nama, dan simpan ke katalog pribadi)
- Scanner
- History (termasuk error report)
- Community & APK Tools
- Settings

Seluruh katalog dan dialog interaktif berjalan sebagai komponen Android Kotlin; tidak menggunakan WebView untuk menampilkan katalog HTML.

## Fitur utama

- Firebase serial-key gate.
- Shizuku UserService.
- ZIP Validator, Folder Preview, Safe Replace, Storage Checker, dan Live Progress.
- Riwayat ekstraksi, error report, notifikasi, dan haptic feedback.
- Ikon aplikasi dan maskot Ryuza.
- Simpan Skin: memindai file ZIP di `/storage/emulated/0/Download` dan subfolder melalui Shizuku UserService, tanpa pemilih folder SAF. Pengguna memilih ZIP dari daftar, lalu ZIP disalin ke penyimpanan privat aplikasi, divalidasi, disimpan bersama metadata lokal, dan ditampilkan di katalog. ZIP tersimpan dapat dipilih ulang untuk scan/ekstraksi.
- Pemindaian dibatasi 500 file ZIP per proses. Tombol Scan Ulang tersedia untuk memperbarui daftar setelah file ZIP baru diunduh. Pemilihan ZIP manual tetap tersedia untuk lokasi lain.
- Katalog pribadi: nama skin, kategori, cover URL opsional, ukuran arsip, folder asset yang terdeteksi, tombol scan & ekstrak, favorit, bagikan, dan hapus.
- Bottom navigation tujuh tab dengan horizontal scroll pada layar sempit.

## Build

Project menggunakan Android Gradle Plugin dan Kotlin JVM target 17. Jalankan workflow GitHub Actions `Build Android APK` untuk membangun APK. Build APK belum diverifikasi di lingkungan pembuatan ZIP ini.

## Catatan

Pastikan Shizuku aktif dan buat cadangan asset secara manual sebelum menimpa file di folder tujuan.


## Native Ryuza Skin Catalog (v2.0.0)

Catalog source: `downloadlite(1).html`. The data is packaged in `app/src/main/assets/catalog.json` with 192 skin entries and 1,319 replace choices. The QRIS graphic is bundled locally as `drawable-nodpi/ryuza_qris.png`.

Native features: skin search, category filter, favorites, recently viewed, replace selection, free external download, paid QRIS popup, VIP order to WhatsApp, Android share, report-link to WhatsApp, Community links, and APK Tools links. Skin thumbnails load asynchronously from the source image URLs and are cached in memory.

The website's separate Firebase statistics listener was not copied into the APK. Catalog favorites, browsing history, selected replace options, and local download counts are stored on-device. The existing APK Firebase serial-key gate and Shizuku extractor remain unchanged.


## Native catalog notes

- 192 catalog entries and 1,319 replace choices are bundled locally; catalogue metadata remains available offline.
- Skin thumbnails require internet access and are fetched asynchronously from image URLs embedded in the source catalogue.
- External file links, YouTube, WhatsApp, Saweria, Play Store and SFile links open through Android intents.
- The paid-link option shows the QRIS image bundled in the APK and prepares a WhatsApp message for payment proof.
- Catalog favorite/history/selection values are saved in app SharedPreferences.


## Serial-key hardening (v2.0.1)

- Realtime Database user reads are granted only while the licence record is active and `expiresAtMs` is later than Firebase's server-side `now` timestamp. Admin reads/writes remain available through the existing `/admins/{uid}` flag.
- Licence serial and Firebase refresh-token material cached on-device is encrypted with AES/GCM using an Android Keystore key. Existing plaintext preferences migrate to encrypted storage on first successful read.
- Expiration is cross-checked against the HTTP `Date` supplied by Firebase infrastructure rather than trusting the device clock alone.
- Automatic online revalidation runs every 60 seconds; network/authorization failures fail closed and return to the activation screen.
- The admin page now requires new keys to be at least 20 characters with letters, digits, and varied characters. Existing keys remain accepted by the APK for compatibility.
- Publish the updated `database.rules.json` in Firebase Console → Realtime Database → Rules before distributing this build.

### Important security limitation

This remains a no-Cloud-Functions Firebase Auth + Realtime Database design. It hardens the unmodified APK and prevents users from reading expired/revoked licence records through Firebase Rules. It cannot make a locally installed APK impossible to patch: the serial-to-Firebase-Auth credential derivation is present in the client, and the extractor runs locally through Shizuku. A modified APK can skip a local gate. Strong anti-tamper enforcement requires a trusted server-side validator (for example Cloud Functions/Cloud Run) and, for app attestation, Firebase App Check with Play Integrity. Do not describe this as unbreakable DRM.


## Save Skin storage notes (v2.1.0)

- User-selected ZIP files are copied to the app-private `files/saved_skins/` directory and metadata is stored in SharedPreferences. Files are not sent to Firebase.
- Saved ZIPs are visible in the native Catalog and can be re-opened in Scanner later. Removing an entry deletes its private ZIP after a confirmation prompt.
- Saved ZIPs are app-private and are removed when the app is uninstalled or its app data is cleared. Export/copy-out is not currently included.
- Cover image URLs are optional and are fetched only for catalog display; the ZIP itself remains local.


## Auto Scan ZIP in Downloads (v2.1.1 onward)

Tab **Simpan Skin** memindai `/storage/emulated/0/Download` dan subfolder melalui Shizuku UserService. Daftar otomatis diperbarui saat tab dibuka; tombol **Scan Ulang** dapat dipakai setelah mengunduh ZIP baru. Pengguna dapat memilih ZIP untuk disimpan ke katalog atau langsung membukanya di Scanner. Pemindaian dibatasi 500 ZIP dan kedalaman 5 tingkat. Tombol **Pilih Manual** tetap tersedia untuk file dari lokasi lain. Tidak memerlukan izin SAF untuk folder Download; Shizuku harus tersambung.


## v2.1.2 — Bottom navigation Kotlin compile fix

- Corrected the `HorizontalScrollView` fill-viewport property to `isFillViewport`.
- Replaced the invalid `HorizontalScrollView.LayoutParams` reference with `FrameLayout.LayoutParams` for its child container.
- Kept the seven-item horizontally scrollable bottom navigation and all v2.1.1 ZIP scanner functionality.


## v2.1.4 — Shizuku & Download Scanner

- Shizuku server connected and extractor UserService readiness are now shown separately.
- If a scan, preview, or extraction action is tapped while UserService is connecting, the action is queued and resumed after connection.
- Download ZIP scanning now uses the Shizuku UserService to scan `/storage/emulated/0/Download` and subfolders (up to depth 5; maximum 500 ZIP files), avoiding the restricted Android 11+ SAF folder-tree flow.
- Choose a ZIP to save it into the personal skin library or directly open it in Scanner.
- Target extraction remains `/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets`.
- Build with GitHub Actions; a local Gradle/Android SDK build has not been run in this workspace.


## v2.1.5 — Shizuku & Extract Controls

- Menambahkan pemulihan status tombol Scan/Extract jika izin Shizuku ditolak, service binder terputus, binding mati, binding timeout, atau proses binding melempar error.
- Menambahkan tombol **Scan ZIP di Folder Download** langsung dari halaman Scanner.
- Menambahkan guard agar permintaan scan Download tidak berjalan ganda ketika tab dibuka berulang kali.
- Menyelesaikan antrean aksi setelah hasil scan Download kosong, agar aksi Shizuku lain yang tertunda tidak tertahan.
- Memperjelas pesan saat tidak ada ZIP dipilih atau service Shizuku belum siap.
- Menaikkan versi aplikasi ke 2.1.5 dan versi UserService ke 22 agar service lama direstart.

Folder pemindaian: `/storage/emulated/0/Download` (termasuk subfolder hingga kedalaman 5, maksimal 500 file ZIP). Folder ekstraksi tetap `/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets`.
