# Ryuza Official Script v2.4.7

- Version name: `2.4.7`
- Version code: `47`
- Package: `com.ryuzaofficialscriptml`

## Sistem pemberitahuan versi baru
- Menghapus Update Center dan unduh/pasang APK dari dalam aplikasi.
- Menghapus halaman dashboard Admin HTML dari source project.
- Membandingkan `appControl/latestVersionCode` dari Firebase dengan versi APK yang terpasang.
- Jika versi server lebih baru, aplikasi menampilkan dialog pemberitahuan dan tombol untuk membuka Saluran WhatsApp Ryuza Official.
- Tetap membaca `/appNotifications` agar pengumuman Firebase untuk APK lama tetap didukung.
- Tidak memblokir pengguna dan tidak melakukan download APK otomatis.

## Dipertahankan
- Package dan autentikasi serial key Firebase.
- Presence/heartbeat perangkat.
- Hotfix layanan Shizuku extractor v25.
- Proteksi stable signing untuk rilis resmi.

## Penting untuk transisi versi lama
APK sebelum v2.4.7 tidak menjalankan dialog pembanding versi yang baru. Untuk memberi tahu APK lama yang mendukung pengumuman, buat broadcast di `/appNotifications` melalui Firebase Console.
