# Ryuza Official Script v2.5.8 — Complete UI Redesign

Version code: 58  
Package: `com.ryuzaofficialscriptml`

## Pembaruan UI
- Merombak Home menjadi dashboard premium dengan hierarki informasi, CTA, status koneksi, patch unggulan, metrik, dan akses cepat yang lebih teratur.
- Mengganti palet lama menjadi tema Obsidian Aurora: navy/graphite, cyan, dan blue-violet yang lebih konsisten.
- Memperbarui sistem kartu, label, pill, tombol, header halaman, dan jarak layout agar seluruh halaman terasa satu desain.
- Merombak navigasi bawah menjadi dock ringkas yang tetap mempertahankan tujuh tujuan halaman.
- Merapikan halaman Katalog dengan header koleksi, pencarian, kategori, filter, dan kartu skin yang lebih mudah dipindai.
- Memperbarui dialog umum, dialog progres ekstraksi, dialog hasil berhasil/gagal, dan modal unduhan patch dengan permukaan premium dan transisi lebih tenang.
- Menyesuaikan layout untuk layar ponsel kecil melalui lebar responsif dan ukuran kontrol yang konsisten.

## Fitur yang dipertahankan
- Aktivasi serial key dan verifikasi Firebase.
- Presence/heartbeat serta Device Intelligence.
- Notifikasi pengumuman dan aktivitas pemasangan komunitas.
- Katalog skin, pilihan replace, favorit, riwayat, dan cache gambar.
- Scanner ZIP, preview konflik, pemeriksaan ruang, dan ekstraksi Shizuku.
- Folder Download dan pemasangan patch Fix Ikon Hero & Skill.
- Pemulihan koneksi Shizuku/Extractor, diagnostik, dan riwayat error.
- Pemeriksaan sertifikat APK resmi dan signing bundle `RYUZA_SIGNING_BUNDLE`.

## Firebase
- Tidak ada perubahan skema database pada pembaruan UI ini. Rules v2.5.7 tetap dapat digunakan.
- Setelah rilis, ubah `/appControl`: `latestVersionCode: 58`, `latestVersionName: "2.5.8"`.

## Validasi
- Struktur source, version metadata, JSON, XML, dan referensi drawable diperiksa.
- Kompilasi Android final perlu dijalankan melalui GitHub Actions.
