# Ryuza Official Script v2.5.7 — Cyber Shizuku Experience

Version code: 57  
Package: `com.ryuzaofficialscriptml`

## Perubahan
- Memperkuat pembacaan ZIP: gunakan central directory bila tersedia, lalu fallback sequential untuk ZIP yang masih memiliki local records terbaca.
- Ekstraksi file melalui file sementara `.part` dan atomic rename agar file hasil setengah jadi tidak tertinggal bila proses gagal.
- Jika server Shizuku belum berjalan, aplikasi menampilkan panduan dan tombol untuk membuka Shizuku. Saat Binder aktif tetapi izin belum diberikan, aplikasi otomatis meminta izin Shizuku.
- UserService dinaikkan ke versi 29 agar proses extractor lama diganti.
- Menambahkan navigasi dengan ikon vector modern.
- Katalog memakai search, kategori chip horizontal, dan daftar yang lebih teratur.
- Progres pemasangan menggunakan tampilan cyber/iOS dengan status proses nyata.
- Menambahkan sapaan pagi, siang, sore, dan malam di Home.
- Menambahkan feed notifikasi pemasangan script anonim untuk anggota lain. Data publik hanya nama file ZIP dan waktu; tidak ada UID, serial key, lokasi, path atau isi ZIP.
- Mempertahankan integrasi Firebase, event privat Admin, dan GitHub signing bundle `RYUZA_SIGNING_BUNDLE`.

## Catatan Shizuku
Ryuza tidak dapat menyalakan server Shizuku dari jarak jauh. Pengguna harus memulai server melalui aplikasi Shizuku (Wireless debugging/ADB atau root). Setelah Binder aktif, Ryuza meminta izin aplikasi secara otomatis.

## Firebase
Gunakan `firebase-simple/Ryuza-Realtime-Database-Rules-v2.5.7.json` untuk mengizinkan feed `communityScriptActivity`.

## Validasi
ZIP project, JSON, XML resource, dan referensi drawable diperiksa. Build Android perlu dijalankan melalui GitHub Actions karena Android SDK tidak tersedia di lingkungan pembuatan ini.
