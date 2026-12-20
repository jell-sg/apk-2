# Ryuza Official Script — Nebula Edition v1.4

Ryuza Official Script is an Android asset extractor for Mobile Legends. It scans a selected ZIP and extracts only recognized asset folders through Shizuku.

## App experience
- Nebula Purple dark interface with smooth page transitions and bottom navigation (Home, Scanner, History, Settings).
- Premium header and dashboard with local extraction/error counters.
- Smooth press animations and optional haptic feedback (can be disabled in Settings).
- QRIS support popup retained from the previous version.

## Extraction features
- Smart folder scanner supports separate `Art/`, `Audio/`, and `UI/` folders.
- Supports combined folders named `art_ui_audio_astcinpack` and `art_ui_audio`.
- Searches matching folders at different nesting depths inside the ZIP; matches folder path segments, not filenames.
- Folder preview with category checkboxes and a file-path preview before extraction.
- Safe Replace checks for existing output files and lets the user either overwrite them or skip existing files.
- Storage Checker calculates required extracted bytes and available space on the destination volume before extraction.
- ZIP validation, live progress, local extraction history, error reports, and completion/failure notifications.
- Extraction and ZIP processing remain local on the device; ZIP files are not uploaded to Firebase.

## Automatic destination

`/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets`

The destination is fixed in the app. There is no destination folder picker.

## How to use
1. Install and start Shizuku.
2. Open Ryuza Official Script and close the optional support/QRIS welcome popup.
3. Grant Shizuku permission when requested.
4. Open **Scanner**, then tap **PILIH ZIP & MULAI SCAN**.
5. Wait for ZIP validation and folder detection.
6. Select the categories you want (Art, Audio, UI, or PACK).
7. Tap **PREVIEW & EKSTRAK**. Review the file preview, estimated size, available space, and file conflicts.
8. When conflicts exist, choose **TIMPA FILE LAMA** or **LEWATI FILE LAMA**.
9. Follow live progress and the completion notification.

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

For separate folders, the `Art/`, `Audio/`, and `UI/` directory names are retained under `assets` to prevent collisions. For a combined pack, its outer pack directory is stripped and the pack contents are placed under `assets`.

## Safety and limitations
- ZIP entries with absolute paths or `..` traversal are rejected by path validation.
- Maximum scan entries: 100,000.
- Maximum recognized asset output: 2 GiB.
- Safe Replace is opt-in. The user must explicitly choose overwrite or skip when conflicts are detected.
- Storage checks use the destination volume's available-space report; if Android does not return a usable-space value, the app warns that free space could not be determined rather than assuming it is sufficient.
- Android/ROM/MLBB updates can affect access to `Android/data`; Shizuku must be active and authorized.
- Back up existing game assets before replacing them.

## Build
GitHub Actions builds the debug APK using JDK 17, Gradle 8.11.1, and Android SDK 36. The APK is uploaded as the `RyuzaOfficialScript-debug-apk` workflow artifact.

## Support popup
A welcome/support popup is shown when the app starts. It displays a voluntary support message and loads the Ryuza Official QRIS image from the configured HTTPS image URL. An internet connection is needed to load the QRIS image; extraction itself does not require internet access.
