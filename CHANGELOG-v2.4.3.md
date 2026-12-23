# Ryuza Official Script v2.4.3

## In-app Update Center
- Download APK updates inside the app with an iOS-inspired progress dialog.
- Supports direct HTTPS APK links and Google Drive shared file links (public access required).
- Download continues through Android DownloadManager and shows a system notification.
- Verifies APK extension, package ID (`com.ryuzaofficialscriptml`), version code, and optional SHA-256 before opening Android Package Installer.
- Handles Android unknown-app-install permission and resumes installation flow after the user returns from Settings.
- Optional updates are available from Settings; mandatory update gate uses the same in-app downloader.
- Admin dashboard has an optional SHA-256 field in App Control.

## Important platform note
Android displays its own confirmation/installer UI. The app cannot silently replace itself on a standard device. The APK must use the same package name and signing certificate as the installed application.
