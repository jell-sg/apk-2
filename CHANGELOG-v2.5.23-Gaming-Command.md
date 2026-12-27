# v2.5.23 — Gaming Command Edition (73)

Based on the supplied v2.5.22 Storage Client Setup project.

## UI
- Neon Forest palette, Android native accent theme, redesigned Command Center with two-column quick actions, installation counters and live connection status.
- Skin Arsenal: responsive poster gallery (one column on very narrow displays), separate scrollable detail dialog, persistent replace and favorite selection, recent viewing order, debounced search, correct filtered counts, disabled download when the link is unavailable.
- Five-item dock with More/Utility Hub, history, community, and settings destinations preserved. Rapid page switches cancel old transitions. Home Backup shortcut opens page 7 (not hidden scanner page 3).
- Separate ZIP selection panel and Download list, vertical installation timeline, dark live engine log. The UI shows an indeterminate indicator when it has no work counts. It no longer invents Patch/Tables phases or claims independent CRC verification of installed output. Weighted overall percentages are estimates based on real callbacks; 100% follows successful extractor return.
- Backup Vault: summary and create action, separate archive cards, verified archive ZIP export via Android document picker. Source archive is checked before export; copy byte count is checked. Partial destination files can remain after an export failure.
- Shizuku Doctor: client, server, permission, binder, actual read/write/delete probe and copy diagnostics; timeout and busy checks. Existing setup gate remains mandatory; only Shizuku is an integrated engine. No standalone wireless ADB or folder-access engine added.
- Global palette and components applied across secondary pages/dialogs; some legacy layouts retained.

## Safety / compatibility
- Guard overlapping install, restore, manual backup, export and reconnect actions in the UI. No change to extractor service implementation or AIDL; UserService v37 retained. Existing backup/restore algorithms and their limitations remain (restore only writes backed-up paths; does not remove unrelated/new files; installation is not a complete multi-file rollback transaction).
- Package, signing and Firebase Rules unchanged. Build via GitHub Actions with RYUZA_SIGNING_BUNDLE. Set appControl metadata only after successful build and release upload; replace blank updateUrl/updateSha256 with real values.

## Validation
Kotlin syntax checked with compiler PSI parser; JSON/XML parsing and ZIP integrity checked. These are not Android type checking, a release build, or device testing. No Android SDK/device in the editing environment. Test gate, navigation, catalog choices, export, reconnect, backup and install on a real device before distributing.
