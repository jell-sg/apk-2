# Ryuza Official Script v2.5.12 — Direct Install, No Scanner Tab

- Removed the Scanner item from the bottom navigation.
- Replaced the Home Scanner shortcut with “Pilih & Pasang”, which opens Android's ZIP picker directly.
- File picker selection starts background ZIP validation automatically and continues into the install pipeline without navigating to the hidden validation workspace.
- ZIP entries in Download can be installed directly from their “PASANG SCRIPT” action.
- Added a direct “PILIH FILE ZIP & PASANG” action on the Pasang page.
- The internal ZIP validation workspace remains hidden and is not exposed as a tab; validation, preview, storage checks, and conflict confirmation are preserved.
- Patch installer no longer navigates to the internal workspace.
- Retained Shizuku checks, Dynamic Island progress, install history, and Firebase install activity events.
- Version: 2.5.12 (versionCode 62).
