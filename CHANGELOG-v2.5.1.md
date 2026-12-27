# Ryuza Official Script v2.5.1

- Added a real Binder health handshake for the Shizuku extractor.
- Automatically removes and recreates an unresponsive UserService, with bounded retries.
- Added a manual “Hubungkan Ulang” control on the Home status card.
- Bumped the Shizuku UserService version to 26 to avoid reusing an older stuck process.
- Unified modal presentation with rounded transparent windows, consistent buttons, and smooth entrance animations.
- Added subtle continuous idle motion to Home action buttons and quick-access cards.
- Existing serial-key, Firebase, package name, and release-signing checks are retained.

Build: 51 · Package: `com.ryuzaofficialscriptml`
- Fixed Kotlin compilation failure caused by referencing the non-public `android.R.id.alertTitle`; the dialog title is now resolved dynamically at runtime.
