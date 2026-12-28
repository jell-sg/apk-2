# Ryuza Official Script v2.2.3

## Firebase online presence diagnostics
- Menambahkan status heartbeat Firebase di Beranda APK agar kegagalan tulis tidak tersembunyi di Logcat.
- Memperjelas error HTTP Firebase yang diterima saat heartbeat gagal.
- Dashboard admin menampilkan pesan izin/koneksi yang sebenarnya.
- Dashboard menampilkan jumlah UID dan sesi mentah yang diterima pada `/presence`.
- Dashboard menyelaraskan waktu lokal dengan `.info/serverTimeOffset` Firebase agar filter 90 detik lebih akurat.
- Menyamakan database rules di root project dan direktori deployment Firebase.
- Mempertahankan Shizuku, katalog cache, QRIS lokal, popup animasi, scan ZIP, ekstraksi, dan pengelolaan serial key.

## Penting
Build dan uji Firebase langsung masih harus dilakukan melalui GitHub Actions dan perangkat Android yang memakai project Firebase sebenarnya.
