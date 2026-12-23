# Cara paling mudah menerbitkan update Ryuza

## Sekali saja: siapkan release signing

1. Buat satu keystore pribadi (`ryuza-release.jks`) dengan `keytool`.
2. Simpan empat nilai sebagai GitHub Actions Secrets di repository:
   - `RYUZA_KEYSTORE_BASE64`
   - `RYUZA_KEYSTORE_PASSWORD`
   - `RYUZA_KEY_ALIAS`
   - `RYUZA_KEY_PASSWORD`
3. Jangan pernah upload file `.jks` atau password ke repository publik.

Tanpa empat secrets ini workflow menghasilkan `app-debug.apk` untuk pengujian. Debug key GitHub-hosted runner dapat berbeda tiap run, sehingga APK debug tidak selalu dapat dipasang sebagai update atas instalasi sebelumnya.

## Setiap kali merilis versi baru

1. Naikkan `versionCode` dan `versionName` di `app/build.gradle.kts`.
2. Commit perubahan ke branch utama.
3. Buat Git tag `vX.Y.Z` dan push tag. Workflow otomatis build dan menerbitkan Release dengan `app-release.apk` dan checksum `.sha256` jika signing secrets tersedia.
4. Buka halaman Admin → Kontrol Aplikasi → Rilis & Update APK.
5. Isi nama versi, Version Code, minimum version (isi `0` dulu untuk uji coba), tag release, dan nama asset `app-release.apk`.
6. Klik **BUAT LINK OTOMATIS**, lalu **CEK LINK RELEASE**. Pastikan asset ditemukan.
7. Periksa checksum jika tersedia, lalu klik **PUBLISH PENGATURAN UPDATE**.
8. Di APK, buka Pengaturan → **CEK PEMBARUAN TERBARU**.

## Jika update ditolak

- `bukan APK / halaman HTML`: link bukan direct asset APK.
- `package tidak cocok`: APK bukan `com.ryuzaofficialscriptml`.
- `Version Code tidak lebih tinggi`: naikkan build number APK dan samakan nilai Admin.
- `Version Code berbeda dari Admin`: salah isi angka di Admin.
- `checksum tidak cocok`: updateSha256 bukan checksum file APK yang sama.
- `tanda tangan berbeda`: APK lama dan baru ditandatangani keystore berbeda. Gunakan keystore tetap yang sama. Bila APK lama menggunakan debug key sementara, migrasi pertama ke stable keystore perlu uninstall/install manual satu kali.

Catatan: Android tetap meminta pengguna menyetujui layar instalasi. APK biasa tidak dapat memasang update diam-diam.
