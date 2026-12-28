# Ryuza Official Script v2.3.1

## Perbaikan kompilasi
- Memperbaiki parameter layout pada halaman aktivasi serial key.
- Mengganti pemanggilan `ScrollView.LayoutParams` yang tidak valid menjadi `FrameLayout.LayoutParams`.
- Mempertahankan tampilan aktivasi responsif dan dapat digulir.
- Menaikkan Android `versionCode` menjadi 35 dan `versionName` menjadi `2.3.1`.

## Validasi
- Memeriksa tidak ada lagi referensi `ScrollView.LayoutParams` pada source.
- Memeriksa referensi drawable dan struktur project.
- Build Android penuh perlu dijalankan melalui GitHub Actions.
