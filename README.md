Ryuza Official Script v2.5.1 — Extractor Recovery & Premium UI

Ryuza Official Script v2.5.1 — Extractor Recovery & Premium UI

# Ryuza Official Script — v2.4.9

Android app for Ryuza Official Script.

## Identitas aplikasi
- Package: `com.ryuzaofficialscriptml`
- Version: `2.4.9` (versionCode `49`)
- Firebase project: `skinml-8871f`

## Perubahan v2.4.9
- Label tombol notifikasi versi diubah menjadi **UNDUH VERSI TERBARU**.
- Tombol tersebut membuka Saluran WhatsApp Ryuza Official terlebih dahulu; aplikasi tidak mengunduh atau memasang APK secara otomatis.
- Pemeriksaan versi terbaru dan `minSupportedVersionCode` dari Firebase `/appControl` tetap dipertahankan.
- Admin tetap memiliki pengaturan versi minimum, pengelolaan serial key, pemantauan perangkat, total HP login, dan pengumuman.
- Shizuku extractor hotfix tetap disertakan.

## Publishing the new version notice
Setelah rilis, atur `appControl/latestVersionCode` menjadi `49` dan `appControl/latestVersionName` menjadi `2.4.9`. Atur `minSupportedVersionCode` sesuai kebijakan; gunakan `0` untuk menonaktifkan batas wajib.

## Penting untuk APK lama
APK lama yang masih memiliki tombol **UNDUH & PERBARUI APLIKASI** (misalnya build yang memakai updater langsung v2.4.3) menyimpan teks dan tindakan tombol di dalam kode APK. Teks serta tujuan tombol pada binary lama tidak dapat diubah hanya melalui Firebase. Jangan mengganti field `updateUrl` milik updater lama dengan URL WhatsApp: updater tersebut menganggap `updateUrl` sebagai file APK dan akan gagal mengunduh halaman WhatsApp. Pengguna APK lama perlu memasang build yang sudah diperbarui ini terlebih dahulu agar tombol baru berlaku.

Untuk memberi kabar pada APK lama yang mendukung `/appNotifications`, gunakan menu **Pengumuman** di Admin dan sertakan tautan Saluran WhatsApp dalam isi pesan. Dukungan klik langsung ke tautan bergantung pada kode APK lama tersebut.

## Build official APK
Gunakan GitHub Actions. Konfigurasikan repository secrets berikut dengan keystore permanen yang sama dengan APK terpasang:
- `RYUZA_KEYSTORE_BASE64`
- `RYUZA_KEYSTORE_PASSWORD`
- `RYUZA_KEY_ALIAS`
- `RYUZA_KEY_PASSWORD`

Jangan memakai debug key baru untuk rilis produksi.

## Pengaturan versi minimum
Buka Admin → **Versi Minimum**. Isi `latestVersionCode`, `latestVersionName`, dan `minSupportedVersionCode`, lalu simpan. Build yang lebih kecil dari batas minimum akan menampilkan pemberitahuan wajib update. Tombol **UNDUH VERSI TERBARU** membuka Saluran WhatsApp Ryuza Official. Nilai minimum `0` menonaktifkan kewajiban update.
