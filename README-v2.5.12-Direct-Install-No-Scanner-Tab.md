# Ryuza Official Script v2.5.12

## Direct Install — tanpa tab Scanner

- Bottom navigation now contains Home, Skin, Pasang, Log, Info, and Settings.
- Home action **Pasang Script** opens Android's document picker directly.
- The Pasang page offers **Pilih File ZIP & Pasang** and a list of ZIPs in Download.
- Selecting a ZIP starts validation in the background. The app does not navigate to the internal ZIP validation workspace.
- When there are no target-file conflicts, installation continues after the existing storage checks. If conflicts exist, the app asks for confirmation before overwriting.
- ZIP validation still runs internally; only its Scanner tab/screen entry point is removed.

## Version

- `versionName`: `2.5.12`
- `versionCode`: `62`
- Package: `com.ryuzaofficialscriptml`
- Signing: keep the existing GitHub Actions secret `RYUZA_SIGNING_BUNDLE`.

## Publish

Update Firebase `/appControl` to `latestVersionCode: 62` and `latestVersionName: "2.5.12"` after the release APK is built successfully. Firebase Rules do not change for this navigation/install-flow update.
