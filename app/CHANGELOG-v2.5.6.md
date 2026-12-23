# Ryuza Official Script v2.5.6 — Head & Skill Icon Repair

- Added a Home feature card for the Hero & Skill Icon Repair patch.
- Added in-app download progress dialog with byte/percentage progress.
- Downloads the user-provided GitHub Release ZIP into app-private Downloads.
- Validates HTTP result, ZIP signature, file size, and completion before scanning.
- Automatically opens the existing Shizuku ZIP scan and install workflow after download.
- Unsupported archive structure is rejected by the existing asset validator.
- Existing conflict preview remains in place to avoid silently overwriting existing game assets.
- Preserves package ID, Device Intelligence, install event reporting, Shizuku recovery, and single-secret signing.

Note: the release asset could not be fetched for offline inspection during project editing. The APK validates it at runtime and only installs recognized Art, Audio, UI, or supported combined asset paths.
