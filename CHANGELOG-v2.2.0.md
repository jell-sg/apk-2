# Ryuza Official Script v2.2.0

## Animated Result Popups
- Added a reusable animated success/failure dialog for Download-folder scanning, ZIP validation, preview/storage errors, and script installation results.
- Added animated success/failure states after extraction progress completes.
- ZIP read errors retain the ZArchiver repair instructions inside the new animated popup.
- Empty Download folders and ZIP files without supported asset folders now show clear result notices.
- Existing Shizuku, Download scanning, direct script installation, serial-key presence, and admin statistics features are retained.

## Validation
- Source/XML/JSON/static checks are included in this delivery. A full Android Gradle build and on-device UI test still need to be run in GitHub Actions/on a device.
