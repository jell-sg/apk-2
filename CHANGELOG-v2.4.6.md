# Ryuza Official Script v2.4.6

- Version name: `2.4.6`
- Version code: `46`
- Package: `com.ryuzaofficialscriptml`

## Perubahan
- Menaikkan identitas versi aplikasi agar dapat dikenali sebagai update dari build 45.
- Mempertahankan hotfix layanan Shizuku/UserService dari build sebelumnya: proses layanan dihentikan saat dilepas dan versi internal UserService dinaikkan agar proses lama dibuang.
- Admin Update Center menggunakan default versi `2.4.6`, versionCode `46`, dan tag release `v2.4.6`.

## Catatan rilis
APK belum dibangun atau diuji pada perangkat Android di lingkungan ini. Untuk update langsung tanpa uninstall, build harus ditandatangani dengan keystore yang sama dengan APK yang terpasang.

## Signing guard fix
- Official GitHub builds now stop instead of silently publishing an APK signed with a temporary debug key when any signing secret is missing.
- Pull-request validation may still create a debug APK, but that artifact is not published as a GitHub Release.
- Gradle release variants now require the persistent release keystore and refuse to fall back to debug signing.
