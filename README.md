# ZipBuddy – Auto Asset Extractor

ZipBuddy scans a selected ZIP archive for entries whose path contains either:

- `art_ui_audio_astcinpack`
- `art_ui_audio`

Only matching asset-pack entries are extracted. The matching pack directory is removed from the output path so its contents are placed directly into:

`/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets`

## Usage
1. Install and start Shizuku.
2. Open ZipBuddy and grant its Shizuku permission.
3. Tap **PILIH ZIP • SCAN & EKSTRAK OTOMATIS** and select the archive.
4. ZipBuddy scans and extracts matching assets automatically. No destination-folder picker is shown.

Other ZIP contents are skipped. Unsafe archive paths are rejected, and extraction is limited to 2 GiB and 100,000 entries. Existing files with the same path are overwritten.

## Build
Run `gradle --no-daemon assembleDebug` in the project root, or use the included GitHub Actions workflow.

Note: This source package has not been built in this environment. Android access to `Android/data` requires Shizuku to be active and authorized, and may vary by Android version/device. Back up the game assets before replacing files.
