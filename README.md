# Ryuza Official Script v2.3.2nyegaran antarmuka untuk rilis publik: layar aktivasi serial key kini menjadi fokus utama dengan tombol tempel clipboard, status lisensi yang jelas, dan animasi masuk yang halus. Halaman Beranda, Katalog, Folder Download, Pemindai ZIP, Riwayat, Komunitas, dan Pengaturan memakai bahasa Indonesia yang lebih ringkas, kartu konsisten, tombol premium, serta navigasi dengan transisi lembut.

Popup status kini memakai 15 ilustrasi PNG transparan tanpa latar hitam. Pergantian ilustrasi menggunakan cross-fade agar halus tanpa efek berkedip. Aset tersimpan lokal di APK dan tidak memerlukan internet. Build GitHub Actions sekarang otomatis membersihkan file JPG lama yang memiliki nama resource sama dengan PNG transparan, lalu memeriksa duplikasi resource sebelum kompilasi.


Animated success/failure result popups are added for ZIP scanning, validation, preview errors, and script installation. All status illustrations use transparent PNG assets with smoother cross-fade transitions.

# Project Overview — Live Users & Serial Key Monitoring

Aplikasi Android untuk memindai dan mengekstrak folder asset dari ZIP ke lokasi Mobile Legends melalui Shizuku.

## Tujuan ekstraksi

`/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets`

## Struktur ZIP yang didukung

- Folder terpisah `Art/`, `Audio/`, dan `UI/`, termasuk jika berada di dalam folder induk.
- Folder gabungan yang nama foldernya mengandung `art_ui_audio_astcinpack` atau `art_ui_audio`.
- Hanya isi folder asset yang cocok yang diekstrak; struktur subfolder di dalam folder asset dipertahankan.

## Halaman aplikasi

- Beranda dengan ringkasan status, statistik proses, dan akses cepat.
- Katalog Skin (native Android) dengan pencarian, filter, dan pilihan replace.
- Folder Download untuk memindai ZIP dan memasang script langsung.
- Pemindai ZIP untuk pemeriksaan struktur, preview asset, dan pemasangan.
- Riwayat pemasangan dan laporan masalah.
- Komunitas, paket VIP, dan aplikasi pendukung.
- Pengaturan tampilan, getaran tombol, Shizuku, dan lokasi asset.

Seluruh katalog dan dialog interaktif berjalan sebagai komponen Android Kotlin; tidak menggunakan WebView untuk menampilkan katalog HTML.

## Fitur utama

- Firebase serial-key gate.
- Shizuku UserService.
- ZIP Validator, Folder Preview, Safe Replace, Storage Checker, dan Live Progress.
- Riwayat ekstraksi, error report, notifikasi, dan haptic feedback.
- Ikon aplikasi dan maskot Ryuza.
- Tab ZIP Download memindai `/storage/emulated/0/Download` beserta subfolder melalui Shizuku UserService, dibatasi 500 ZIP dan kedalaman 5 tingkat.
- Tombol **Pasang Script** pada setiap ZIP memilih arsip, memvalidasi folder asset, dan menjalankan pemasangan otomatis jika tidak ada file yang bentrok. Jika ada konflik, pengguna memilih untuk melewati atau menimpa file lama.
- Pemilihan ZIP manual tetap tersedia pada halaman Scanner untuk file dari lokasi lain.
- Bottom navigation tujuh tab dengan horizontal scroll pada layar sempit.


## ZIP Reader Compatibility (v2.1.7)

Pemindai sekarang memakai `ZipFile` yang membaca Central Directory sebagai metode utama, sehingga variasi ZIP standar seperti ZIP64 dan data descriptor dapat dikenali oleh runtime Android. Untuk file provider yang memberikan descriptor non-seekable, file disalin sementara lalu dibaca. Jika Central Directory tidak standar tetapi local file records masih dapat dibaca, aplikasi mencoba fallback `ZipInputStream`. Error ekstraksi menyebut nama entry dan metode kompresinya. ZIP ber-password/encrypted atau metode kompresi yang tidak didukung runtime Android masih dapat gagal.


## ZIP Error Recovery (v2.1.8)

Jika ZIP gagal dibaca karena struktur arsip, data entry, enkripsi, atau metode kompresi yang tidak didukung, aplikasi menampilkan dialog **ZIP error**. Dialog berisi langkah untuk mengekstrak arsip melalui ZArchiver, lalu mengompres folder hasil ekstrak kembali menjadi ZIP biasa. Notifikasi sistem juga diberikan. Error izin, Shizuku, dan ruang penyimpanan tidak diarahkan ke prosedur perbaikan ZIP.



## QRIS Image Update (v2.2.1)

- Replaced the QRIS graphic with the latest image supplied for Ryuza Official.
- The support popup now loads the bundled drawable directly instead of downloading QRIS from an external image URL.
- The paid-download QRIS popup uses the same bundled image.
- Adjusted the image display area to preserve the full portrait card without cropping.

## Build

Pembersihan resource duplikat sekarang dijalankan langsung oleh Gradle sebelum setiap task `merge*Resources`, bukan hanya oleh satu workflow GitHub Actions tertentu. Ini penting ketika file baru diunggah ke repository lama: GitHub tidak otomatis menghapus JPG lama yang tidak ikut diunggah. Gradle akan mempertahankan PNG transparan (prioritas tertinggi), menghapus file image dengan basename sama di setiap folder `drawable*`, lalu melanjutkan proses resource merge. Workflow juga menjalankan `scripts/clean-duplicate-drawables.sh` sebagai pemeriksaan awal.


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
- Both the paid-download QRIS popup and the support QRIS popup show the same image bundled locally in the APK. The QRIS no longer depends on an external image URL or internet access to load; the paid-download popup still prepares a WhatsApp message for payment proof.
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


## Auto Scan & Direct Install ZIP in Downloads (v2.1.6)

Tab **ZIP Download** memindai `/storage/emulated/0/Download` dan subfolder melalui Shizuku UserService. Daftar otomatis dipindai saat tab dibuka; tombol **Scan Ulang Folder Download** memperbarui daftar setelah ZIP baru diunduh. Setiap ZIP memiliki tombol **Pasang Script**. Aplikasi memindai struktur asset dan memeriksa ruang/konflik sebelum pemasangan. Jika tidak ada konflik, pemasangan dimulai otomatis; jika ada file yang bentrok, pengguna harus memilih untuk melewati atau menimpa file lama. Pemindaian dibatasi 500 ZIP dan kedalaman 5 tingkat. Pemilihan ZIP manual tetap tersedia di halaman Scanner. Tidak memerlukan izin SAF untuk folder Download; Shizuku harus tersambung.


## Historical changelog: v2.1.2 — Bottom navigation Kotlin compile fix

- Corrected the `HorizontalScrollView` fill-viewport property to `isFillViewport`.
- Replaced the invalid `HorizontalScrollView.LayoutParams` reference with `FrameLayout.LayoutParams` for its child container.
- Kept the seven-item horizontally scrollable bottom navigation and all v2.1.1 ZIP scanner functionality.


## Historical changelog: v2.1.4 — Shizuku & Download Scanner

- Shizuku server connected and extractor UserService readiness are now shown separately.
- If a scan, preview, or extraction action is tapped while UserService is connecting, the action is queued and resumed after connection.
- Download ZIP scanning now uses the Shizuku UserService to scan `/storage/emulated/0/Download` and subfolders (up to depth 5; maximum 500 ZIP files), avoiding the restricted Android 11+ SAF folder-tree flow.
- Older releases included a personal ZIP library; the feature is removed in v2.1.6 and replaced by direct installation from the Download list.
- Target extraction remains `/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets`.
- Build with GitHub Actions; a local Gradle/Android SDK build has not been run in this workspace.


## Historical changelog: v2.1.5 — Shizuku & Extract Controls

- Menambahkan pemulihan status tombol Scan/Extract jika izin Shizuku ditolak, service binder terputus, binding mati, binding timeout, atau proses binding melempar error.
- Menambahkan tombol **Scan ZIP di Folder Download** langsung dari halaman Scanner.
- Menambahkan guard agar permintaan scan Download tidak berjalan ganda ketika tab dibuka berulang kali.
- Menyelesaikan antrean aksi setelah hasil scan Download kosong, agar aksi Shizuku lain yang tertunda tidak tertahan.
- Memperjelas pesan saat tidak ada ZIP dipilih atau service Shizuku belum siap.
- Menaikkan versi aplikasi ke 2.1.5 dan versi UserService ke 22 agar service lama direstart.

Folder pemindaian: `/storage/emulated/0/Download` (termasuk subfolder hingga kedalaman 5, maksimal 500 file ZIP). Folder ekstraksi tetap `/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets`.


## v2.1.6 — Remove Save Skin & Direct Install

- Menghapus tab dan akses **Simpan Skin**. Halaman tersebut diganti menjadi **ZIP Download** khusus pemindaian arsip.
- Menghapus tombol pilih/simpan ZIP ke katalog pribadi dari setiap hasil scan.
- Setiap ZIP di Download sekarang memiliki tombol **PASANG SCRIPT**.
- Setelah tombol ditekan, ZIP langsung dipilih dan divalidasi di Scanner. Jika tidak ada konflik, proses pemasangan berjalan otomatis setelah pemeriksaan ruang penyimpanan.
- Jika ada file tujuan yang bentrok, pengguna tetap dapat memilih **Lewati File Lama** atau **Timpa File Lama**.
- Target tetap `/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets`.

## Historical changelog: v2.1.7 — ZIP Reader Compatibility

- Replaced single-pass-only ZIP scanning with central-directory-based `ZipFile` reading.
- Added temporary-file staging for non-seekable content descriptors and a local-header streaming fallback.
- Added per-entry decompression errors that include the entry name and compression method.
- Bumped the Shizuku UserService generation to 23 to ensure the updated ZIP reader is loaded.
- Password-encrypted archives and unsupported compression methods may still require an extended ZIP library.


## Live pengguna & serial key (v2.1.9)

- Selama aplikasi berada di depan layar dan serial key terverifikasi, APK mengirim heartbeat ke `/presence/{authUid}/{sessionId}` setiap 45 detik. Saat aplikasi masuk background, status ditandai offline.
- Admin dashboard menampilkan jumlah akun serial key unik yang online, total serial key aktif, total pemegang serial key yang tercatat, dan daftar pengguna online dengan nama serta 4 karakter akhir key yang disamarkan. Satu key yang dipakai di beberapa perangkat dihitung sebagai satu akun; jumlah sesi/perangkat ditampilkan pada daftar.
- Pengguna dianggap online bila heartbeat terakhir berumur maksimal 90 detik. Setelah force-stop, perangkat mati, atau koneksi hilang, status akan hilang otomatis setelah jendela tersebut.
- Data presence tidak menyimpan serial key asli. Tiap akun hanya dapat menulis sesi miliknya sendiri; pembacaan seluruh daftar presence hanya untuk admin.
- **Penting:** publikasikan `database.rules.json` terbaru di Firebase Console → Realtime Database → Rules dan deploy Hosting admin page agar statistik dapat berfungsi.


## Katalog image cache (v2.2.2)
Gambar katalog disimpan ke penyimpanan internal aplikasi dan dipakai kembali ketika katalog dibuka lagi. Cache bertahan saat aplikasi ditutup/restart, dengan batas sekitar 180 MB. Menghapus data aplikasi atau uninstall akan menghapus cache.


## Perbaikan statistik online v2.2.3
- Pastikan file `admiserial-live-stats.html` (atau `firebase-simple/public/admin.html`) terbaru dipakai sebagai halaman admin. File `admiserial.html` lama tidak memuat diagnosa heartbeat realtime.
- APK menampilkan status pengiriman heartbeat di halaman Beranda. `TERHUBUNG ke Firebase` berarti write presence berhasil; `GAGAL` menampilkan kode error yang perlu diperiksa.
- Dashboard menggunakan `.info/serverTimeOffset` agar perbandingan timestamp tidak salah akibat jam komputer admin berbeda dari server. Dashboard juga menampilkan jumlah sesi mentah di `/presence`, sehingga dapat dibedakan antara data belum dikirim, data stale, dan permission denied.
- File `database.rules.json`, `firebase-simple/database.rules.json`, dan `Ryuza-Realtime-Database-Rules-Corrected.json` disamakan. Publish rules pada project Firebase `skinml-8871f`.


## v2.2.5 — Presence Permission Fix

- Presence writes are limited to the authenticated user's own `/presence/{uid}/{sessionId}` node. The admin-only read rule remains unchanged.
- Presence heartbeat uses a numeric timestamp estimated from Firebase's HTTP `Date` header instead of a nested server-value placeholder.
- Updated all bundled Realtime Database rules; online dashboard still counts only active, non-expired licences.
- Publish `database.rules.json` to Firebase project `skinml-8871f` before testing this build.


## Presence troubleshooting (v2.2.5)

- The app writes to `/presence/{auth.uid}/{sessionId}` using the Firebase license Auth token.
- The write rule requires authentication, matching UID, and an existing `/licenses/{uid}` record. It does not depend on the `active` or `expiresAtMs` child types.
- `/presence` remains readable only by an account whose `/admins/{uid}` value is exactly `true`.
- The APK sends a numeric timestamp estimated from Firebase's HTTP `Date` header.
- Publish the bundled rules to the `skinml-8871f` Realtime Database. Admin statistics still count only active, non-expired license records.


## Penyegaran antarmuka (v2.3.0)

- Layar aktivasi lisensi disederhanakan dengan fokus pada kolom serial key, tombol tempel clipboard, status validasi, dan tautan bantuan admin.
- Panel aktivasi dibatasi lebarnya agar proporsional di ponsel maupun tablet, dan dapat digulir saat keyboard terbuka.
- Beranda memakai judul dan instruksi singkat, akses cepat, status koneksi, dan statistik yang mudah dipahami.
- Seluruh halaman utama memakai istilah Bahasa Indonesia yang konsisten dan teks bantuan yang lebih ringkas.
- Kartu, tombol utama/sekunder, navigasi, dan transisi antarhalaman diseragamkan untuk tampilan premium yang lebih halus.
- Klaim pemasaran yang tidak dapat dijamin diubah menjadi keterangan kompatibilitas dan risiko yang lebih akurat.


## v2.3.2 — Katalog Replace UI
- Pemilih replace kini memakai kartu pilihan interaktif dengan transisi halus.
- Pilihan aktif, status link, dan jumlah opsi ditampilkan lebih jelas.
- Pilihan tersimpan otomatis untuk setiap skin.


## v2.3.2 — Katalog Replace UI
- Pemilih replace menggunakan panel interaktif bergaya premium, bukan dropdown standar.
- Pilihan aktif, status link, dan jumlah opsi terlihat lebih jelas.
- Dialog opsi tampil dari bawah dengan animasi masuk/keluar dan efek sentuh.
- Pilihan tersimpan otomatis untuk setiap skin dan digunakan oleh tombol Download Replace.
- Kartu katalog memiliki animasi masuk ringan.
