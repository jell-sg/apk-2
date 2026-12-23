# Ryuza Official Script v2.4.5

## In-App Update Center reliability
- Refreshes update metadata from Firebase every time the user taps Check Update.
- Shows a clear version comparison and asks before starting the download.
- Rejects GitHub Actions Artifact ZIP URLs and accepts direct GitHub Release APK asset URLs.
- Verifies APK file type, package name, exact Version Code, SHA-256 (when provided), and signing certificate before opening Android Installer.
- Gives precise errors for wrong package, wrong version, HTML/ZIP responses, missing release assets, and signing-certificate mismatch.

## Admin Update Wizard
- Builds GitHub Release download URLs from tag and APK asset filename.
- Checks that a public GitHub Release and selected APK asset exist.
- Copies/opens the APK link and auto-fills SHA-256 when GitHub API provides a digest.
- Simplifies publishing update settings to Firebase.

## Version
- Package: `com.ryuzaofficialscriptml`
- Version name: `2.4.5`
- Version code: `45`

Important: use the same persistent signing keystore for every release. Debug APKs produced by different GitHub runners may have different signatures and cannot update one another.


## Perbaikan layanan Shizuku extractor
- Memperbaiki `destroy()` pada UserService agar proses shell benar-benar berhenti ketika layanan dilepas/diganti.
- Menaikkan versi internal UserService dari 24 ke 25 agar Shizuku membuat ulang proses extractor dan tidak memakai proses lama yang macet.
- Memperjelas pesan timeout saat server Shizuku aktif tetapi binder extractor tidak merespons.
- Versi aplikasi tetap 2.4.5 selama tahap perbaikan bug; belum dinaikkan ke 2.4.6.
