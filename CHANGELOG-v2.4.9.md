# Ryuza Official Script v2.4.9

- Version code dinaikkan menjadi 49 dan version name menjadi 2.4.9.
- Tombol pemberitahuan pembaruan diubah menjadi **UNDUH VERSI TERBARU**.
- Tombol membuka Saluran WhatsApp Ryuza Official terlebih dahulu; APK tidak diunduh otomatis dari dalam aplikasi.
- Pemeriksaan versi terbaru dan versi minimum Firebase tetap dipertahankan.
- Package tetap `com.ryuzaofficialscriptml`.

Catatan: perubahan teks/tombol berlaku setelah pengguna memasang build ini. APK lama yang sudah terpasang tidak dapat diubah UI-nya hanya melalui Firebase. Jangan mengubah `updateUrl` pada konfigurasi lama v2.4.3 menjadi URL WhatsApp karena build lama memakai field itu sebagai tautan file APK untuk DownloadManager.
