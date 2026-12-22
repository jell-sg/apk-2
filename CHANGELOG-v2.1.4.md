# Ryuza Official Script v2.1.4

## Perbaikan Shizuku
- Status server Shizuku dan layanan extractor kini dibedakan.
- Koneksi UserService memiliki timeout dan pembersihan binding yang gagal.
- Binder Shizuku dipantau ketika tersambung atau terputus.
- Pemindaian, preview, dan ekstraksi yang diminta saat layanan sedang menghubungkan akan dijalankan otomatis setelah layanan siap.
- Tombol CEK / HUBUNGKAN SHIZUKU ditambahkan pada halaman Scanner.

## Pemindaian ZIP Download
- Tidak lagi meminta ACTION_OPEN_DOCUMENT_TREE untuk folder Download. Android 11+ memang membatasi pemilihan folder Download melalui SAF.
- Daftar ZIP di `/storage/emulated/0/Download` dan subfolder dipindai melalui Shizuku UserService.
- Maksimal 500 arsip, sampai 5 tingkat subfolder.
- Pengguna bisa memilih ZIP untuk Simpan Skin atau langsung Scan & Ekstrak.
- ZIP dibuka read-only dan service membatasi path ke dalam folder Download.

## Dipertahankan
- Serial key Firebase, katalog native, QRIS, ikon maskot, dan fitur extractor.
- Tujuan ekstraksi tetap `/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets`.
