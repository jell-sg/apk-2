# Changelog v2.2.4 — Status Sprite Animations

- Menambahkan 15 ilustrasi hasil/proses dari sprite sheet pengguna sebagai aset lokal aplikasi.
- Popup berhasil berganti ilustrasi Sukses, OK, Berhasil, dan Terima Kasih dengan transisi cross-fade.
- Popup error berganti ilustrasi Error dan kartu Error; popup gagal memakai ilustrasi Gagal.
- Kondisi peringatan dan informasi memakai ilustrasi Peringatan/Informasi.
- Popup ekstraksi menampilkan animasi frame loading yang berganti antara Loading, Mohon Tunggu, spinner, dan Sedang Diproses.
- Saat proses berakhir, ilustrasi progress berubah menjadi gambar berhasil, gagal, atau error sebelum popup hasil muncul.
- Menghindari penghapusan semua callback pada Handler saat progress dimulai, agar heartbeat Firebase terjadwal tidak ikut terhapus.
- Semua gambar disimpan sebagai aset lokal; tidak memerlukan unduhan internet.

Build APK dan uji perangkat perlu dijalankan melalui Android SDK/Gradle.
