# Ryuza Official Script v2.5.7

# Ryuza Official Script v2.5.7 — Cyber Shizuku Experience

Version code: 57  
Package: `com.ryuzaofficialscriptml`

## Perubahan
- Memperkuat pembacaan ZIP: gunakan central directory bila tersedia, lalu fallback sequential untuk ZIP yang masih memiliki local records terbaca.
- Ekstraksi file melalui file sementara `.part` dan atomic rename agar file hasil setengah jadi tidak tertinggal bila proses gagal.
- Jika server Shizuku belum berjalan, aplikasi menampilkan panduan dan tombol untuk membuka Shizuku. Saat Binder aktif tetapi izin belum diberikan, aplikasi otomatis meminta izin Shizuku.
- UserService dinaikkan ke versi 29 agar proses extractor lama diganti.
- Menambahkan navigasi dengan ikon vector modern.
- Katalog memakai search, kategori chip horizontal, dan daftar yang lebih teratur.
- Progres pemasangan menggunakan tampilan cyber/iOS dengan status proses nyata.
- Menambahkan sapaan pagi, siang, sore, dan malam di Home.
- Menambahkan feed notifikasi pemasangan script anonim untuk anggota lain. Data publik hanya nama file ZIP dan waktu; tidak ada UID, serial key, lokasi, path atau isi ZIP.
- Mempertahankan integrasi Firebase, event privat Admin, dan GitHub signing bundle `RYUZA_SIGNING_BUNDLE`.

## Catatan Shizuku
Ryuza tidak dapat menyalakan server Shizuku dari jarak jauh. Pengguna harus memulai server melalui aplikasi Shizuku (Wireless debugging/ADB atau root). Setelah Binder aktif, Ryuza meminta izin aplikasi secara otomatis.

## Firebase
Gunakan `firebase-simple/Ryuza-Realtime-Database-Rules-v2.5.7.json` untuk mengizinkan feed `communityScriptActivity`.

## Validasi
ZIP project, JSON, XML resource, dan referensi drawable diperiksa. Build Android perlu dijalankan melalui GitHub Actions karena Android SDK tidak tersedia di lingkungan pembuatan ini.


---

Ryuza Official Script v2.5.5 — Device Intelligence & Admin Diagnostics

# Ryuza Official Script v2.5.3 — Shizuku Bind Reliability Fix

- Package: `com.ryuzaofficialscriptml`
- Version: `2.5.3` (versionCode `53`)
- Firebase project: `skinml-8871f`

## Signing setup paling sederhana (sekali saja)

Project ini hanya memerlukan **satu GitHub Actions Secret**: `RYUZA_SIGNING_BUNDLE`.

1. Ekstrak project ZIP di PC Windows.
2. Klik kanan `tools/Create-Ryuza-SigningBundle.ps1` lalu jalankan dengan PowerShell (atau buka PowerShell di folder project dan jalankan `powershell -ExecutionPolicy Bypass -File .\tools\Create-Ryuza-SigningBundle.ps1`). Script memerlukan Android Studio/JDK 17 agar `keytool` tersedia.
3. Script membuat `ryuza-release.jks`, membuat backup password, dan menyalin bundle Base64 ke clipboard.
4. Di GitHub buka **Settings → Secrets and variables → Actions → New repository secret**.
5. Isi Name dengan `RYUZA_SIGNING_BUNDLE`, paste Value dari clipboard, lalu Save.
6. Jalankan workflow baru di tab **Actions**. Summary harus menampilkan `Stable signing enabled`.

Script juga membuat `RYUZA-SIGNING-BACKUP-KEEP-PRIVATE.txt`. Simpan file backup dan `ryuza-release.jks` di tempat aman. **Jangan upload keduanya ke repository publik, jangan kirim lewat chat, dan jangan bagikan ke orang lain.** Jangan pernah jalankan script lagi untuk mengganti kunci kecuali memang sengaja melakukan migrasi sertifikat.

## PENTING: kunci lama tidak tersedia

Karena keystore lama hilang, kunci baru ini menjadi identitas tanda tangan permanen mulai build ini. APK yang sudah terpasang dengan sertifikat lama **tidak bisa diperbarui langsung** dengan APK bertanda tangan baru. Untuk migrasi pertama, pengguna harus menyimpan serial key, uninstall APK lama, lalu memasang APK 2.5.2 yang baru dan login kembali. Data serial key yang tersimpan di Firebase tidak dihapus, tetapi data lokal aplikasi akan terhapus. Setelah build 2.5.2 bertanda tangan baru terpasang, semua pembaruan berikutnya dapat dipasang normal selama keystore yang sama dipakai.

## Release

- Workflow PR hanya menjalankan debug validation.
- Push/tag/release/manual workflow membutuhkan secret `RYUZA_SIGNING_BUNDLE`. Tidak ada fallback debug untuk release.
- Build release menggunakan persistent JKS yang diambil dari bundle secret.
- APK release mencantumkan fingerprint sertifikat yang sama untuk pemeriksaan tanda tangan aplikasi.

Jika Actions melaporkan `Missing GitHub Actions secret: RYUZA_SIGNING_BUNDLE`, periksa nama secret dan pastikan secret dibuat di repository `jell-sg/apk-2`.


## Perbaikan Shizuku v2.5.3

- UserService version bumped to 27 so Shizuku recreates the extractor process instead of reusing an older instance.
- UserService bind timeout extended from 12 to 30 seconds for slower devices.
- Binder health handshake timeout extended from 4 to 8 seconds.
- Automatic reconnect now retries up to 3 times with a longer shutdown gap between retries.


## Script install activity (v2.5.5)

After a successful extraction/install, the app sends the ZIP file name and timestamp to `/scriptInstallEvents/{licenseUid}/{eventId}`. The Admin dashboard (`admiserial-live-stats.html`) displays the events live. Deploy the included `Ryuza-Realtime-Database-Rules-v2.5.5.json` to enable the restricted event path. The event payload intentionally excludes file contents, storage path, and raw serial key.


## Device Intelligence v2.5.5

1. Deploy `Ryuza-Realtime-Database-Rules-v2.5.5.json` to Firebase Realtime Database Rules (replace the full Rules document).
2. Replace the Admin HTML with `admin/Ryuza-Official-Admin-v2.5.5-Device-Intelligence.html`.
3. Build and install APK v2.5.5 (versionCode 55). Existing APKs do not send the new chipset/RAM/storage/display and Shizuku/extractor diagnostics.
4. Keep the existing `RYUZA_SIGNING_BUNDLE` GitHub Actions secret unchanged.

The Admin page separates healthy, error, recovering/attention, and offline devices. Detailed hardware fields are placed inside expandable cards to keep the page readable. Diagnostics are sent only for an authenticated license session; the app does not collect IMEI, phone numbers, contacts, file contents, or location.


## v2.5.6 — Head & Skill Icon Repair

Home now includes a Fix Ikon Hero & Skill card. Tapping it downloads the supplied GitHub Release ZIP with an iOS-style progress dialog, validates the download, then invokes the existing Shizuku scan/preview/extract pipeline. Unsupported ZIP layouts are rejected by the extractor validator.


## Current UI release: v2.5.8
See `CHANGELOG-v2.5.8.md` for the complete UI refresh.


## Current UI release: v2.5.8
See `CHANGELOG-v2.5.8.md` for the complete UI refresh.


## Current UI release: v2.5.8
See `CHANGELOG-v2.5.8.md` for the complete UI refresh.
