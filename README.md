# Ryuza Official Script v2.4.4

UI Nebula Dark dengan Update Center di dalam aplikasi, pengunduh APK bergaya iOS, verifikasi paket/versi/checksum, package ID Ryuza, dan monitoring perangkat.

Aplikasi Android untuk mengelola pemasangan script/asset ZIP Mobile Legends melalui Shizuku. Project ini juga dilengkapi katalog, cache gambar lokal, popup status animasi, serta pemantauan lisensi dan perangkat di dashboard admin.

## Fitur utama

- Aktivasi serial key melalui Firebase Authentication dan Realtime Database.
- Beranda, katalog skin, pencarian, filter, dan pemilih replace interaktif.
- Pemindaian ZIP otomatis dari folder Download dan pemasangan langsung ke folder asset.
- Preview struktur ZIP, pemeriksaan konflik, progres proses, dan riwayat.
- Pembacaan ZIP dengan kompatibilitas format arsip yang lebih luas.
- Koneksi Shizuku untuk akses folder target Mobile Legends.
- Cache gambar katalog di penyimpanan internal aplikasi.
- Popup loading, sukses, gagal, dan error dengan ilustrasi PNG transparan.
- Dashboard admin untuk lisensi, pengguna online, informasi perangkat, kontrol versi minimum, mode maintenance, dan notifikasi in-app.

## Tujuan ekstraksi

`/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets`

## Informasi perangkat untuk admin (v2.3.3)

Setelah serial key berhasil diverifikasi, APK mengirim merek dan model HP, versi Android/API, persentase dan status baterai, status pengisian, serta versi aplikasi bersama heartbeat setiap 45 detik saat aplikasi berada di depan layar. Saat aplikasi berpindah ke latar, APK mengirim status offline. Dashboard admin menampilkan perangkat online dan sesi yang terlihat dalam 7 hari terakhir.

Informasi perangkat ini diberitahukan pada halaman aktivasi. Aplikasi tidak mengumpulkan IMEI, nomor telepon, kontak, atau lokasi. Pengiriman heartbeat berjalan hanya untuk serial key aktif yang sudah diverifikasi.

## Build APK

1. Upload seluruh isi folder project ke repository GitHub (bukan folder project sebagai satu folder tambahan).
2. Jalankan workflow Android Build dari tab Actions.
3. Unduh APK dari artifact hasil workflow.

Project source telah diperiksa untuk struktur ZIP, JSON, XML, drawable duplikat, dan sintaks JavaScript dashboard. Build APK penuh tetap harus dikonfirmasi melalui GitHub Actions.

## Kontrol aplikasi dan notifikasi admin (v2.3.4)

- Admin dapat mengatur `latestVersionCode`, `latestVersionName`, `minSupportedVersionCode`, link APK HTTPS, serta pesan pembaruan pada `/appControl`.
- APK memeriksa kontrol server setelah serial key tervalidasi. Jika versionCode perangkat lebih rendah dari `minSupportedVersionCode`, aplikasi berhenti di layar pembaruan wajib sampai versi terbaru dipasang.
- Admin dapat mengaktifkan maintenance dan mengatur pesannya.
- Admin dapat mengirim, menonaktifkan, menerbitkan ulang, dan menghapus pengumuman di `/appNotifications`. Aplikasi menampilkan notifikasi pada pusat notifikasi in-app dan mengirim notifikasi Android saat aplikasi aktif/tersambung.
- Notifikasi berbasis Realtime Database akan diterima saat aplikasi dibuka/aktif dan melakukan refresh. Notifikasi push ketika aplikasi benar-benar tertutup memerlukan Firebase Cloud Messaging dan backend tepercaya; fitur tersebut tidak diklaim tersedia dari panel RTDB saja.

### Mengaktifkan wajib update

Setelah merilis APK v2.3.4 (versionCode 38), set `latestVersionCode` sesuai rilis terbaru, isi `updateUrl` dengan tautan HTTPS APK, dan isi `minSupportedVersionCode` dengan versionCode minimum. Gunakan `0` untuk tidak memaksa update. Untuk memblokir v2.3.4 pada rilis berikutnya, rilis APK dengan versionCode lebih tinggi lalu naikkan nilai minimum ke versionCode itu. Build lama yang belum memiliki pemeriksa kebijakan server tidak dapat dikunci secara retroaktif; pengguna harus terlebih dahulu memasang versi yang memiliki fitur wajib update.

## Firebase Rules

Publikasikan `database.rules.json` atau `Ryuza-Realtime-Database-Rules-Device-Info.json` di Realtime Database project `skinml-8871f`. Rules memberikan akses baca `/appControl` dan `/appNotifications` hanya kepada admin serta pengguna dengan lisensi aktif yang belum kedaluwarsa; penulisan tetap khusus admin.


## v2.4.2 — Package ID dan Device Info (fondasi)

- Android applicationId dan namespace diganti menjadi `com.ryuzaofficialscriptml`.
- Seluruh deklarasi Kotlin dan AIDL dipindahkan ke package baru.
- Presence mengirim info perangkat versi 1: merek, model, nama perangkat, Android release/API, baterai, status pengisian, versi dan versionCode aplikasi.
- Dashboard admin tidak lagi menyembunyikan sesi presence yang UID-nya belum cocok dengan daftar lisensi; sesi tersebut ditampilkan sebagai diagnostik.
- Dashboard menghitung ulang perangkat ketika data lisensi tiba, sehingga urutan event Firebase tidak menyebabkan daftar perangkat kosong.
- Rules Realtime Database diperluas untuk memvalidasi field info perangkat baru.

**Catatan perubahan package:** Android memperlakukan `com.ryuzaofficialscriptml` sebagai aplikasi berbeda dari `com.zipbuddy.extractor`. Pengguna perlu memasang APK baru dan memasukkan serial key kembali. Data lokal/cache dan izin Shizuku pada package lama tidak otomatis berpindah. Jangan hapus aplikasi lama sampai aplikasi baru berhasil login dan diuji. Jika API key Firebase dibatasi berdasarkan package/SHA-1, tambahkan aplikasi Android baru di Firebase Console dengan package `com.ryuzaofficialscriptml` dan fingerprint sertifikat APK baru.


## In-app APK updates (v2.4.3)
Admin sets `appControl/latestVersionCode`, `latestVersionName`, `minSupportedVersionCode`, `updateUrl`, and optional `updateSha256`. The APK downloads through Android DownloadManager, verifies package/version and optional SHA-256, then opens Android's package installer. Google Drive shared links require public viewer access. The update APK must be signed with the same signing key as the installed app.


## Update APK langsung dari aplikasi (v2.4.3)
1. Di dashboard admin, buka **Kontrol Aplikasi**.
2. Isi `latestVersionCode` (rilis ini: `44`) dan `latestVersionName` (`2.4.4`).
3. Tempel link Google Drive berbagi publik atau direct HTTPS APK. Untuk Google Drive, atur akses file menjadi **Siapa saja yang memiliki link — Viewer**. Link yang hanya dapat dibuka setelah login tidak dapat diunduh oleh Download Manager.
4. Opsional: isi SHA-256 APK. Di Windows PowerShell, jalankan `Get-FileHash .\Ryuza.apk -Algorithm SHA256` lalu salin nilai Hash.
5. Isi `minSupportedVersionCode` dengan `0` untuk update opsional, atau `43` untuk mewajibkan build 43 ke atas.
6. Simpan. Aplikasi memeriksa kebijakan setelah serial key divalidasi. Jika update tersedia, buka Pengaturan → Update Center atau ikuti layar wajib update.

Aplikasi mengunduh APK di dalam Ryuza melalui Android Download Manager, menampilkan progress, memeriksa ekstensi, package ID `com.ryuzaofficialscriptml`, versionCode, dan SHA-256 (jika diisi). Setelah itu Android Package Installer dibuka. Android tetap meminta konfirmasi pengguna dan izin **Izinkan dari sumber ini** bila belum pernah diberikan. Pembaruan hanya berhasil jika APK menggunakan package ID dan sertifikat penandatanganan yang sama dengan aplikasi terpasang.


## Stable signing untuk update antarversi
Update APK hanya dapat memasang pembaruan jika package ID dan sertifikat penandatanganannya sama. Untuk rilis produksi, buat satu keystore pribadi di komputer sendiri dan simpan cadangannya dengan aman:

```bash
keytool -genkeypair -v -keystore ryuza-release.jks -alias ryuza -keyalg RSA -keysize 4096 -validity 10000
```

Tambahkan empat GitHub Actions Secrets pada repository → Settings → Secrets and variables → Actions:
- `RYUZA_KEYSTORE_BASE64` — isi Base64 dari file `ryuza-release.jks` (PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("ryuza-release.jks")) | Set-Clipboard`).
- `RYUZA_KEYSTORE_PASSWORD` — password keystore.
- `RYUZA_KEY_ALIAS` — alias, misalnya `ryuza`.
- `RYUZA_KEY_PASSWORD` — password key.

Jangan pernah commit file `.jks` atau password ke repository. Simpan cadangan keystore dengan aman; jika hilang, APK berikutnya tidak bisa memperbarui instalasi yang ditandatangani dengan key tersebut. Tanpa empat secrets, workflow membuat APK debug untuk uji coba saja dan menampilkan peringatan pada ringkasan Actions. Jika sebelumnya menginstal APK debug dari runner GitHub yang berbeda, pasang rilis bertanda tangan stabil sebagai instalasi awal (mungkin perlu uninstall APK debug lama terlebih dahulu), lalu update berikutnya dapat dilakukan dari dalam aplikasi.


## v2.4.4 — Kotlin compile and stale package cleanup

- Removed duplicate `formatBytes(value: Long)` declaration from `MainActivity.kt`; one locale-stable helper remains.
- Added `verifyRyuzaSourceLayout` to fail before compilation if more than one `MainActivity.kt` or `formatBytes` helper exists.
- Added `cleanLegacyPackageSources` and attached it to Kotlin, Java, and AIDL compile tasks. It removes stale `com.zipbuddy.extractor` files that may remain when new files are uploaded over an existing GitHub repository without deleting old paths.
- Bumped Android `versionCode` to 44 and `versionName` to 2.4.4.

For the first build after this update, upload the project over the existing repository as usual. The Gradle preflight removes legacy package directories in the runner before compiling.
