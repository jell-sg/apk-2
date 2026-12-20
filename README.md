# Ryuza Official Script — Premium Asset Extractor

Ryuza Official Script is an Android app that scans a selected ZIP and extracts only Mobile Legends asset folders through Shizuku.

## Features
- Premium dark dashboard.
- Smart folder scanner for separate `Art/`, `Audio/`, and `UI/` folders.
- Supports combined folders named `art_ui_audio_astcinpack` and `art_ui_audio`.
- Searches folders at different nesting depths inside the ZIP.
- ZIP validation by reading archive entries before extraction.
- Folder preview with checkboxes so users can select Art, Audio, UI, or PACK.
- Live progress by file and bytes written, with throttled updates for large archives.
- Extraction history stored locally on the device.
- Persistent error report for scan/extraction failures.
- Completion/failure notification (Android 13+ asks for notification permission).
- Uses Shizuku to write without a destination folder picker.

## Automatic destination

`/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets`

The destination is fixed in the app. It is not requested from the user.

## How to use
1. Install and start Shizuku.
2. Open Ryuza Official Script, close the optional support/QRIS welcome popup, then grant Shizuku permission.
3. Tap **PILIH ZIP & MULAI SCAN**.
4. Wait for ZIP validation and folder detection.
5. Preview detected folders and check/uncheck Art, Audio, UI, or PACK.
6. Tap **EKSTRAK FOLDER TERPILIH**.
7. Follow live progress and the completion notification.

## Folder layout support

Separate folders:

```text
SkinPack.zip
└── SkinPack/
    ├── Art/
    │   └── android/...
    ├── Audio/
    │   └── android/...
    └── UI/
        └── android/...
```

Combined folder:

```text
SkinPack.zip
└── art_ui_audio_astcinpack/
    └── ...
```

The scanner looks for matching directory path segments, not filenames containing the same words. For separate folders, the `Art/`, `Audio/`, and `UI/` directory names are retained under `assets` to avoid collisions. For a combined folder, its outer pack directory is stripped and its contents are placed under `assets`.

## Stability fixes in v1.2
- Uses separate file descriptors for ZIP validation/counting and extraction so the second pass always starts from the beginning.
- Closes service-side ZIP descriptors after each pass.
- Throttles progress Binder callbacks to avoid flooding the UI during large-file extraction.

## Safety notes
- ZIP entries with absolute paths or `..` traversal are rejected/skipped by the path validation.
- Maximum scan entries: 100,000.
- Maximum extracted output: 2 GiB.
- Files with the same output path are overwritten. Back up existing assets before extraction.
- Android/ROM/MLBB updates can affect access to `Android/data`; Shizuku must be active and authorized.

## Build
GitHub Actions builds the debug APK using JDK 17, Gradle 8.11.1, and Android SDK 36. The APK is uploaded as the `RyuzaOfficialScript-debug-apk` workflow artifact.

## Support popup

A welcome/support popup is shown when the app starts. It displays a voluntary support message and loads the Ryuza Official QRIS image from the configured HTTPS image URL. An internet connection is needed to load the QRIS image; extraction itself does not require internet access.
