# Ryuza Official Script v1.7 — Simple Serial Key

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

Follow `firebase-simple/README.md` to enable Email/Password, create the admin UID marker, publish the database rules, and host the HTML admin panel.

## Build

The GitHub Actions workflow builds the debug APK using JDK 17, Gradle 8.11.1, and Android SDK 36.

## Notes

- Internet is required for license validation.
- ZIP processing and extraction remain local on the device; ZIP files are not uploaded to Firebase.
- The database rules isolate license records by Firebase Auth UID; keep the rules as supplied.
- No client-side license gate can be guaranteed impossible to bypass if someone modifies/rebuilds the APK. The simple Realtime Database design also checks expiry using the device clock and does not bind keys to a device.
