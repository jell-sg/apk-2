# Ryuza Official Script v2.5.11 — Permission Dynamic Bar

- Added a one-time, Spotify/Infinix-inspired permission onboarding before Home.
- Added live in-app Dynamic Island status while preparing notification and Shizuku access.
- Added clear permission explanations and distinct actions for Android notifications and Shizuku.
- Shizuku server launch is delegated to the Shizuku app; when the server binder becomes available, Ryuza requests its own Shizuku permission.
- File access remains on-demand through Android file picker and Shizuku; no broad storage or overlay permission is requested.
- Permission onboarding can be skipped; core Home remains accessible and Shizuku can be connected later.
- Existing catalog, extractor, Firebase, license, diagnostics, signing verification, and install activity features are retained.
