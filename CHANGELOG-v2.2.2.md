# Ryuza Official Script v2.2.2

## Katalog image cache
- Gambar katalog sekarang disimpan dalam cache persisten internal aplikasi (`filesDir/catalog_image_cache`).
- Saat katalog dibuka kembali, aplikasi memeriksa cache lokal terlebih dahulu dan tidak mengunduh ulang gambar yang sudah tersimpan.
- File cache yang tidak lengkap/rusak akan dihapus dan diunduh ulang secara otomatis.
- Cache dibatasi hingga sekitar 180 MB; gambar terlama dapat dibersihkan saat batas terlampaui.
- Cache tetap ada saat aplikasi ditutup atau HP direstart. Cache terhapus bila data aplikasi dibersihkan atau aplikasi di-uninstall.
