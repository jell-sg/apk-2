# Ryuza Official Script v1.9 — Mascot Icon & Motion

Android ZIP asset extractor for Mobile Legends with Nebula UI, bottom navigation, folder preview, safe replace, storage checking, haptic feedback, extraction history, ZIP validation, notifications, and Shizuku-powered access.

## Asset extraction target

`/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets`

The scanner supports different archive structures including separate `Art`, `Audio`, and `UI` directories and combined folders such as `art_ui_audio_astcinpack` and `art_ui_audio`. Only matching asset folders and their contents are extracted.

## Simple serial key licensing

This build uses Firebase Authentication (Email/Password) and Firebase Realtime Database only. It does not require Cloud Functions or Firestore.

- You manually choose the serial key in the HTML admin page.
- The admin page saves its active status and expiry time in Realtime Database.
- The APK signs into a Firebase Auth account derived from that serial and reads only its own license record.
- Without a valid active license, the extractor UI does not open.
- The APK rechecks the license periodically while running.

Follow `firebase-simple/README.md` to enable Email/Password, publish the database rules, and host the HTML admin panel. The admin Authentication UID supplied for this setup is `9SeBQEIngxarlC5THvz61k6iO8V2`; add it as `/admins/9SeBQEIngxarlC5THvz61k6iO8V2 = true` in Realtime Database. The helper file `Ryuza-Admin-UID-Setup.json` contains this node. Import it only inside `/admins`, not at the database root.

## Build

The GitHub Actions workflow builds the debug APK using JDK 17, Gradle 8.11.1, and Android SDK 36.

## Notes

- Internet is required for license validation.
- ZIP processing and extraction remain local on the device; ZIP files are not uploaded to Firebase.
- The database rules isolate license records by Firebase Auth UID; keep the rules as supplied.
- No client-side license gate can be guaranteed impossible to bypass if someone modifies/rebuilds the APK. The simple Realtime Database design also checks expiry using the device clock and does not bind keys to a device.

## Realtime Database Security Rules

The exact rules requested for this project are provided in both `database.rules.json` (project root) and `firebase-simple/database.rules.json`. In Firebase Console, open Realtime Database → Rules, replace the current rules with the contents of either file, and publish. The admin UID setup file is `Ryuza-Admin-UID-Setup.json`; add its content under the `/admins` node only.



## Asset Management (v1.8)

Versi ini menambahkan halaman **Assets** pada navigasi bawah. Halaman tersebut dapat memindai jumlah dan ukuran file di `dragon2017/assets`, membuat backup lengkap ke `/storage/emulated/0/RyuzaOfficial/Backups`, menampilkan daftar backup, dan memulihkan backup yang dipilih. Sebelum restore, service berusaha membuat snapshot pengaman dari folder assets yang sedang aktif.

Setelah ekstraksi selesai, aplikasi juga melakukan pemeriksaan tambahan terhadap inventory tujuan dan menambahkan ringkasan hasilnya ke riwayat. Jika pemeriksaan inventory gagal, hasil ekstraksi tetap dilaporkan berdasarkan hasil service ekstraksi.

Backup dan restore menggunakan Shizuku service dan membutuhkan ruang penyimpanan yang cukup. Jangan menghapus folder backup sebelum memastikan asset hasil pemulihan sudah benar. Backup dilakukan secara lokal dan tidak diunggah ke Firebase.


## Mascot branding and motion (v1.9)

The uploaded red-haired anime character image is now used as the Android launcher icon and as the Ryuza mascot logo in the Home header and hero card. The Home mascot has a lightweight floating/tilt animation with a soft expanding halo. Home cards enter with staggered fade-and-slide motion, and the existing page/button transitions remain.

The motion animators stop when the Home page is not active or the Activity is paused to reduce unnecessary battery use. The launcher icon includes adaptive icon resources for Android 8.0+ and density-specific fallback icons for older launcher handling.
