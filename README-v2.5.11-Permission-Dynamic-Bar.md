# Ryuza Official Script v2.5.11 — Permission Dynamic Bar

## What's new
- One-time permission onboarding appears after a valid serial key and before Home.
- Animated in-app Dynamic Island is shown during the setup flow.
- Notification permission is requested through Android's native permission dialog on Android 13+.
- Shizuku flow checks the running server; if it is not running, the user can open Shizuku. When the binder becomes available, Ryuza requests its Shizuku permission.
- File access is explained as on-demand through Android's file picker and Shizuku. The app does not request broad all-files or overlay permissions.
- The user can continue to Home without granting optional notifications or starting Shizuku; Shizuku can be connected later from Home.

## Version
- Version name: 2.5.11
- Version code: 61
- Application ID: `com.ryuzaofficialscriptml`
- Shizuku UserService version remains unchanged because the extractor service implementation was not changed in this release.

## GitHub Actions
- Keep the existing repository secret `RYUZA_SIGNING_BUNDLE`.
- Use the included `.github/workflows/android-build.yml`.
- Publish only the release APK from a successful stable-signing build.

## Firebase
- No Firebase Rules change is required for this permission onboarding update.

## Permission notes
- Android's native permission sheets remain controlled by Android and cannot be restyled by the app.
- The onboarding screen is a Ryuza-branded explanation layer shown before those native prompts.
- The Dynamic Island is rendered inside Ryuza; no system overlay permission is requested.
