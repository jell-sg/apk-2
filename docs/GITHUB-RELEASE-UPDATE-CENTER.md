# Cara menerbitkan update Ryuza

## A. Build dan terbitkan APK

1. Upload project ini ke repository GitHub `jell-sg/apk-2` dan commit ke `main`.
2. Buat tag/release dengan nama `v2.4.5` di GitHub Releases.
3. Workflow `Build Android APK` akan berjalan untuk tag `v2.4.5` dan melampirkan APK ke Release.
4. Jika GitHub Secrets keystore lengkap, file yang terbit adalah `app-release.apk` (disarankan untuk update pengguna).
5. Jika Secrets belum lengkap, workflow hanya menerbitkan `app-debug.apk` untuk pengujian. Jangan mengandalkannya untuk update antar-build karena sertifikat debug dari runner yang berbeda dapat berubah.

## B. Isi Admin

1. Buka Admin Ryuza → Kontrol Aplikasi → Rilis & Update APK.
2. Isi Nama Versi `2.4.5` dan Version Code `45` (harus sama dengan `app/build.gradle.kts`).
3. Untuk uji coba, biarkan Version Code Minimum `0`. Setelah APK release stabil berhasil diuji, isi `45` bila ingin mewajibkan update ke build 45.
4. Isi Tag Release `v2.4.5`.
5. Isi nama asset sesuai Release: `app-release.apk` jika stable signing aktif, atau `app-debug.apk` untuk testing.
6. Tekan `BUAT LINK OTOMATIS`, lalu `CEK LINK RELEASE`.
7. Setelah asset dinyatakan tersedia, tekan `PUBLISH PENGATURAN UPDATE`.

## C. Pengguna memeriksa update

1. Buka Ryuza → Pengaturan.
2. Tekan `CEK PEMBARUAN TERBARU`.
3. Jika update tersedia, pilih `UNDUH & PERBARUI`.
4. Ryuza mengunduh file, memeriksa package, Version Code, sertifikat, serta SHA-256 jika tersedia.
5. Android membuka installer. Pengguna tetap harus menyetujui pemasangan.

## D. Keystore permanen (wajib untuk update tanpa uninstall)

Jalankan sekali di komputer admin:

```bash
keytool -genkeypair -v -keystore ryuza-release.jks -alias ryuza-release -keyalg RSA -keysize 2048 -validity 10000
```

Masukkan empat nilai sebagai GitHub Actions repository secrets:

- `RYUZA_KEYSTORE_BASE64`
- `RYUZA_KEYSTORE_PASSWORD`
- `RYUZA_KEY_ALIAS`
- `RYUZA_KEY_PASSWORD`

Windows PowerShell untuk menyalin Base64:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("ryuza-release.jks")) | Set-Clipboard
```

Jangan commit file `.jks` atau password ke repository. Simpan backup keystore secara aman. Jika aplikasi yang saat ini terpasang ditandatangani debug key sementara, pemasangan stable-key pertama mungkin memerlukan uninstall sekali; setelah stable-key terpasang, gunakan keystore yang sama untuk semua rilis selanjutnya.

## Catatan

- URL harus menuju asset APK pada GitHub Release, bukan ZIP `Actions → Artifacts`.
- Admin dapat memeriksa keberadaan Release dan asset APK melalui GitHub API; pemeriksaan isi paket dilakukan oleh APK sebelum installer dibuka.
- Version Code harus persis sama antara APK dan nilai `Latest Version Code` di Admin.
- Google Drive/hosting lain tetap didukung jika URL dapat mengunduh file APK langsung tanpa login/konfirmasi HTML.
