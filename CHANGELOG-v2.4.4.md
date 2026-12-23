# Ryuza Official Script v2.4.4

## Fixed
- Removed duplicate `formatBytes(value: Long)` function causing Kotlin overload ambiguity.
- Added build-time cleanup for stale `com.zipbuddy.extractor` Java/Kotlin/AIDL files left in an existing GitHub repository after package migration.
- Added a Gradle source-layout verification task that checks one `MainActivity.kt` and one `formatBytes` helper before compilation.
- Updated version to 2.4.4 (versionCode 44).

## Preserved
- Package ID: `com.ryuzaofficialscriptml`.
- In-app APK updater, Firebase, Shizuku service, device presence, catalogue cache, transparent status illustrations, and Nebula UI.
