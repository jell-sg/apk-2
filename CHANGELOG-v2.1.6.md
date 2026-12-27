# Ryuza Official Script v2.1.6

## ZIP Download & direct install
- Tab **Simpan Skin** dihapus dan diganti dengan halaman **ZIP Download**.
- Setiap ZIP yang ditemukan di `/storage/emulated/0/Download` dan subfolder menampilkan tombol **PASANG SCRIPT**.
- Menekan tombol akan memilih ZIP, menjalankan ZIP Validator, mendeteksi folder asset, dan memulai preview/pengecekan storage secara otomatis.
- Jika tidak ada file yang bentrok, pemasangan langsung berjalan tanpa langkah konfirmasi tambahan.
- Jika ada file yang bentrok, aplikasi meminta pengguna memilih melewati atau menimpa file yang ada agar tidak menimpa asset tanpa persetujuan.
- Pemindaian tetap menggunakan Shizuku UserService, kedalaman hingga 5 tingkat, maksimal 500 ZIP.
- Pilih ZIP manual masih tersedia pada Scanner.

## UI
- Tombol Home diganti menjadi **SCAN ZIP DOWNLOAD**.
- Bottom navigation tab ketiga diganti menjadi **DOWNLOAD**.
- Scanner memiliki akses **BUKA DAFTAR ZIP DOWNLOAD**.

## Version
- `versionCode = 21`
- `versionName = 2.1.6`
- Shizuku UserService version tetap 22 karena implementasi layanan AIDL/akses file tidak berubah.

## Validation
- Project ZIP dan source akan diperiksa sebelum dibagikan. Build Gradle / APK tetap harus dijalankan melalui GitHub Actions atau Android SDK yang tersedia.
