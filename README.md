# ZipBuddy — Android ZIP Extractor

Proyek Android native berbasis Kotlin. GitHub Actions akan membangun APK secara otomatis ketika kode di-push ke branch `main`/`master`, saat Pull Request, atau ketika dijalankan manual.

## Build APK lewat GitHub

1. Upload seluruh isi folder `ZipBuddyAndroid` ke repository GitHub (file `.github/workflows/android-build.yml` wajib ikut ter-upload).
2. Pastikan branch utama bernama `main` atau `master`.
3. Buka tab **Actions** di repository.
4. Pilih workflow **Build Android APK** lalu tekan **Run workflow**, atau lakukan push/commit.
5. Tunggu job **build** selesai dengan status hijau.
6. Buka hasil run tersebut, bagian **Artifacts**, lalu unduh `ZipBuddy-debug-apk`.
7. Ekstrak ZIP artifact. APK ada di `app-debug.apk`.

### GitHub Release (opsional)

Buat dan push tag versi, misalnya:

```bash
git tag v1.0.0
git push origin v1.0.0
```

Workflow akan membangun APK dan melampirkannya ke GitHub Release dengan tag tersebut.

## Build lokal

- JDK 17
- Android SDK Platform 36
- Gradle 8.11.1
- Android Gradle Plugin 8.10.1

Jalankan dari folder proyek:

```bash
gradle assembleDebug
```

APK debug akan dibuat di `app/build/outputs/apk/debug/app-debug.apk`.

## Catatan aplikasi

- Package: `com.zipbuddy.extractor`
- `minSdk`: 26
- `targetSdk`: 36
- Ekstraksi ZIP langsung ke `/storage/emulated/0/Android/data/com.mobile.legends` tanpa memilih folder tujuan.
- Shizuku harus aktif dan izin ZipBuddy harus diberikan. Aplikasi memakai Shizuku UserService (shell/root sesuai konfigurasi Shizuku) untuk menulis ke folder tujuan.
- Pengguna tetap memilih file ZIP sumber.
- Pastikan Mobile Legends terpasang dan folder tujuan benar. Buat cadangan sebelum mengekstrak arsip karena file dengan nama sama dapat tertimpa.
