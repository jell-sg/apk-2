# ZipBuddy — ZIP Extractor Android 16

Aplikasi Kotlin sederhana dengan UI cartoon, mode ekstrak **BOTH** (salinan ke folder aplikasi + folder yang dipilih pengguna), dan integrasi Shizuku API tanpa root.

## Catatan penting
- Target SDK 36 (Android 16), min SDK 26.
- Package aplikasi: `com.zipbuddy.extractor`.
- Target folder game ditentukan pengguna lewat Android Storage Access Framework. Untuk Mobile Legends, pilih folder `Android/data/com.mobile.legends` jika Android menampilkan dan mengizinkan pemilihannya.
- Android dapat membatasi akses `Android/data` meskipun Shizuku aktif. Shizuku di proyek ini dipakai untuk koneksi/cek shell (`id`), bukan untuk memaksa bypass pembatasan sistem.
- Ekstrak hanya arsip ZIP. Mode BOTH membuat hasil di `Android/data/com.zipbuddy.extractor/files/Extracted` (private app external files) dan folder pilihan.
- Jangan ekstrak file tidak dikenal ke folder game. Buat cadangan terlebih dahulu. Aplikasi menolak path traversal ZIP (`../`).

## Build APK
1. Install Android Studio terbaru yang mendukung Android Gradle Plugin 8.10.1.
2. Install Android SDK Platform 36 dan JDK 17.
3. Buka folder proyek `ZipBuddyAndroid` di Android Studio.
4. Tunggu Gradle Sync selesai.
5. Pilih **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
6. APK debug tersedia di `app/build/outputs/apk/debug/app-debug.apk`.

Alternatif terminal:
```bash
./gradlew assembleDebug
```
Jika wrapper belum tersedia, jalankan dari Android Studio atau buat wrapper dengan Gradle 8.11.1:
```bash
gradle wrapper --gradle-version 8.11.1
./gradlew assembleDebug
```

## Shizuku
1. Install dan aktifkan Shizuku sesuai petunjuk resmi Shizuku untuk perangkat Android.
2. Buka ZipBuddy, tekan **Hubungkan Shizuku**, lalu berikan izin.
3. Shizuku berjalan melalui Wireless debugging/ADB, bukan root. Setelah reboot biasanya perlu diaktifkan kembali.

## Struktur
- `MainActivity.kt` — UI, pemilih ZIP/folder, Shizuku permission, dan ekstraksi.
- `AndroidManifest.xml` — deklarasi provider Shizuku.
- `app/build.gradle.kts` — Android SDK dan dependency Shizuku.
