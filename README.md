## v2.4.2 — Package Rename & Device Info Fix

UI Nebula Dark terbaru dengan navigasi dock, katalog lebih bersih, scanner terpadu, dan ringkasan lisensi pada Pengaturan.

# Ryuza Official Script v2.4.2

Aplikasi Android untuk mengelola pemasangan script/asset ZIP Mobile Legends melalui Shizuku. Project ini juga dilengkapi katalog, cache gambar lokal, popup status animasi, serta pemantauan lisensi dan perangkat di dashboard admin.

## Fitur utama

- Aktivasi serial key melalui Firebase Authentication dan Realtime Database.
- Beranda, katalog skin, pencarian, filter, dan pemilih replace interaktif.
- Pemindaian ZIP otomatis dari folder Download dan pemasangan langsung ke folder asset.
- Preview struktur ZIP, pemeriksaan konflik, progres proses, dan riwayat.
- Pembacaan ZIP dengan kompatibilitas format arsip yang lebih luas.
- Koneksi Shizuku untuk akses folder target Mobile Legends.
- Cache gambar katalog di penyimpanan internal aplikasi.
- Popup loading, sukses, gagal, dan error dengan ilustrasi PNG transparan.
- Dashboard admin untuk lisensi, pengguna online, informasi perangkat, kontrol versi minimum, mode maintenance, dan notifikasi in-app.

## Tujuan ekstraksi

`/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets`

## Informasi perangkat untuk admin (v2.3.3)

Setelah serial key berhasil diverifikasi, APK mengirim merek dan model HP, versi Android/API, persentase dan status baterai, status pengisian, serta versi aplikasi bersama heartbeat setiap 45 detik saat aplikasi berada di depan layar. Saat aplikasi berpindah ke latar, APK mengirim status offline. Dashboard admin menampilkan perangkat online dan sesi yang terlihat dalam 7 hari terakhir.

Informasi perangkat ini diberitahukan pada halaman aktivasi. Aplikasi tidak mengumpulkan IMEI, nomor telepon, kontak, atau lokasi. Pengiriman heartbeat berjalan hanya untuk serial key aktif yang sudah diverifikasi.

## Build APK

1. Upload seluruh isi folder project ke repository GitHub (bukan folder project sebagai satu folder tambahan).
2. Jalankan workflow Android Build dari tab Actions.
3. Unduh APK dari artifact hasil workflow.

Project source telah diperiksa untuk struktur ZIP, JSON, XML, drawable duplikat, dan sintaks JavaScript dashboard. Build APK penuh tetap harus dikonfirmasi melalui GitHub Actions.

## Kontrol aplikasi dan notifikasi admin (v2.3.4)

- Admin dapat mengatur `latestVersionCode`, `latestVersionName`, `minSupportedVersionCode`, link APK HTTPS, serta pesan pembaruan pada `/appControl`.
- APK memeriksa kontrol server setelah serial key tervalidasi. Jika versionCode perangkat lebih rendah dari `minSupportedVersionCode`, aplikasi berhenti di layar pembaruan wajib sampai versi terbaru dipasang.
- Admin dapat mengaktifkan maintenance dan mengatur pesannya.
- Admin dapat mengirim, menonaktifkan, menerbitkan ulang, dan menghapus pengumuman di `/appNotifications`. Aplikasi menampilkan notifikasi pada pusat notifikasi in-app dan mengirim notifikasi Android saat aplikasi aktif/tersambung.
- Notifikasi berbasis Realtime Database akan diterima saat aplikasi dibuka/aktif dan melakukan refresh. Notifikasi push ketika aplikasi benar-benar tertutup memerlukan Firebase Cloud Messaging dan backend tepercaya; fitur tersebut tidak diklaim tersedia dari panel RTDB saja.

### Mengaktifkan wajib update

Setelah merilis APK v2.3.4 (versionCode 38), set `latestVersionCode` sesuai rilis terbaru, isi `updateUrl` dengan tautan HTTPS APK, dan isi `minSupportedVersionCode` dengan versionCode minimum. Gunakan `0` untuk tidak memaksa update. Untuk memblokir v2.3.4 pada rilis berikutnya, rilis APK dengan versionCode lebih tinggi lalu naikkan nilai minimum ke versionCode itu. Build lama yang belum memiliki pemeriksa kebijakan server tidak dapat dikunci secara retroaktif; pengguna harus terlebih dahulu memasang versi yang memiliki fitur wajib update.

## Firebase Rules

Publikasikan `database.rules.json` atau `Ryuza-Realtime-Database-Rules-Device-Info.json` di Realtime Database project `skinml-8871f`. Rules memberikan akses baca `/appControl` dan `/appNotifications` hanya kepada admin serta pengguna dengan lisensi aktif yang belum kedaluwarsa; penulisan tetap khusus admin.


## v2.4.2 — Package ID dan Device Info

- Android applicationId dan namespace diganti menjadi `com.ryuzaofficialscriptml`.
- Seluruh deklarasi Kotlin dan AIDL dipindahkan ke package baru.
- Presence mengirim info perangkat versi 1: merek, model, nama perangkat, Android release/API, baterai, status pengisian, versi dan versionCode aplikasi.
- Dashboard admin tidak lagi menyembunyikan sesi presence yang UID-nya belum cocok dengan daftar lisensi; sesi tersebut ditampilkan sebagai diagnostik.
- Dashboard menghitung ulang perangkat ketika data lisensi tiba, sehingga urutan event Firebase tidak menyebabkan daftar perangkat kosong.
- Rules Realtime Database diperluas untuk memvalidasi field info perangkat baru.

**Catatan perubahan package:** Android memperlakukan `com.ryuzaofficialscriptml` sebagai aplikasi berbeda dari `com.zipbuddy.extractor`. Pengguna perlu memasang APK baru dan memasukkan serial key kembali. Data lokal/cache dan izin Shizuku pada package lama tidak otomatis berpindah. Jangan hapus aplikasi lama sampai aplikasi baru berhasil login dan diuji. Jika API key Firebase dibatasi berdasarkan package/SHA-1, tambahkan aplikasi Android baru di Firebase Console dengan package `com.ryuzaofficialscriptml` dan fingerprint sertifikat APK baru.
