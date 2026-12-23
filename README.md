# Ryuza Official Script v2.4.5

Package: `com.ryuzaofficialscriptml`  
Version: `2.4.5` · Version Code: `45`

## Update Center (recommended release flow)
1. Build a new APK with a versionCode higher than the currently installed app.
2. Publish the APK file itself as an asset in a public GitHub Release. Do not use the ZIP from Actions → Artifacts as the update URL.
3. In Admin → Kontrol Aplikasi → Rilis & Update APK, set version name/code and release tag/asset name.
4. Press **BUAT LINK OTOMATIS**, then **CEK LINK RELEASE**.
5. Confirm the asset exists, then press **PUBLISH PENGATURAN UPDATE**.
6. In the APK, open Pengaturan → **CEK PEMBARUAN TERBARU**.

The app verifies APK file type, package ID, exact versionCode, optional SHA-256, and signing certificate before opening Android's installer.

## Signing is required for seamless updates
All APK releases must use the same keystore. The GitHub workflow supports these repository secrets:
- `RYUZA_KEYSTORE_BASE64`
- `RYUZA_KEYSTORE_PASSWORD`
- `RYUZA_KEY_ALIAS`
- `RYUZA_KEY_PASSWORD`

Without all four secrets, the workflow creates a **debug/testing-only** APK. GitHub-hosted runners can generate different debug certificates, so that APK may not update an already installed build. For production, configure a permanent keystore once and keep it private in GitHub Secrets.

## One-time keystore setup
Run locally (do not upload the `.jks` file to the repository):

```bash
keytool -genkeypair -v -keystore ryuza-release.jks -alias ryuza-release -keyalg RSA -keysize 2048 -validity 10000
```

Encode the keystore as Base64 and save its output in GitHub Secrets as `RYUZA_KEYSTORE_BASE64`. On Windows PowerShell:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("ryuza-release.jks")) | Set-Clipboard
```

Store the keystore and passwords safely. Never lose the keystore; Android requires the same signing certificate for in-place updates. If the currently installed app was signed with a different temporary debug key, the first permanent-key release may require uninstalling that debug build once, then installing the permanent-key release and logging in again.

See `CHANGELOG-v2.4.5.md` for this update.


## Gunakan link Release yang sudah ada

Link yang pernah diberikan untuk tag `12` dan asset `app-debug.apk` dapat dimasukkan di kolom **LINK DOWNLOAD APK**. Admin akan mengenali tag dan nama file secara otomatis saat link ditempel. Tekan **CEK LINK RELEASE** untuk memeriksa bahwa asset itu ada. Link ini hanya lolos pemeriksaan awal; APK tetap harus memiliki package `com.ryuzaofficialscriptml`, versionCode yang sama dengan angka Admin, versionCode lebih tinggi dari aplikasi terpasang, dan sertifikat yang sama.

Untuk menerbitkan rilis berikutnya dengan cara paling mudah: buka GitHub → Releases → Draft a new release, pilih tag baru (misalnya `v2.4.5`), lalu Publish release. Workflow juga dipicu oleh event `release.published`, kemudian mengunggah APK dan checksum ke rilis tersebut.
