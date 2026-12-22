# Ryuza Official Script v2.1.5

## Perbaikan Shizuku
- Jika Shizuku UserService gagal bind, izin ditolak, binder mati, atau timeout, tombol Scanner dan Extract dipulihkan sehingga pengguna dapat mencoba lagi.
- Status server Shizuku dan layanan extractor tetap dibedakan.
- Versi UserService dinaikkan ke 22 agar proses layanan lama tidak dipakai ulang.

## Pemindaian Download
- Tombol `SCAN ZIP DI FOLDER DOWNLOAD` tersedia langsung di halaman Scanner.
- Tab Simpan Skin tetap memindai `/storage/emulated/0/Download` secara otomatis saat dibuka.
- Pemindaian dibatasi 500 ZIP dan kedalaman 5 subfolder, menggunakan Shizuku UserService.
- Penjagaan pemindaian ganda ditambahkan.

## Ekstraksi
- Tombol Extract tidak dibiarkan disabled setelah izin/binding gagal.
- Aksi scan/preview/ekstrak yang menunggu layanan akan dijalankan setelah UserService tersambung.
- Target tetap `/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets`.

## Validasi
- Source telah diperiksa secara statis dan ZIP project diuji integritasnya. Build Android/Gradle belum dijalankan dalam lingkungan ini.
