# Ryuza Official Script v2.4.2

- Changed Android applicationId and namespace to `com.ryuzaofficialscriptml`.
- Migrated Kotlin and AIDL declarations to the new package.
- Expanded device presence payload with normalized device name, manufacturer, model, Android release/API, battery, charging state, app version and version code.
- Fixed the admin dashboard to render presence sessions even when a matching license record is not yet loaded or is missing, and to refresh device stats after license data arrives.
- Added explicit Firebase rules validators for the extra device metadata fields.
- Bumped versionCode to 42 and versionName to 2.4.2.

Package migration note: Android treats the new applicationId as a different app. Existing local preferences, cached catalog images and Shizuku permission grant do not transfer automatically; users must install the new app and activate their serial key again.
