# Pengaturan versi APK Ryuza Official

## Mengatur dari Dashboard Admin

1. Buka dashboard Admin dan login.
2. Pilih menu **Versi Minimum**.
3. Isi **Versi Terbaru (Version Code)** dan **Nama Versi Terbaru** sesuai APK resmi yang dirilis.
4. Isi **Versi Minimum yang Diizinkan**. Angka `0` menonaktifkan kewajiban update.
5. Isi pesan notifikasi jika diperlukan, lalu tekan **SIMPAN PENGATURAN VERSI**.

Pengaturan ditulis ke Firebase Realtime Database pada `/appControl`, dengan field `latestVersionCode`, `latestVersionName`, `minSupportedVersionCode`, dan `updateMessage`. Firebase Rules v2.4.5 yang sudah dipakai sebelumnya mendukung field tersebut; tidak perlu diubah jika Rules masih sama.

## Perbedaan versi terbaru dan versi minimum

- **Versi terbaru**: jika aplikasi terpasang lebih rendah, tampil notifikasi update yang dapat ditutup dengan tombol **NANTI**.
- **Versi minimum**: jika aplikasi terpasang lebih rendah dari angka minimum, tampil dialog **UPDATE WAJIB DIPERLUKAN**. Tombol **UNDUH VERSI TERBARU** membuka Saluran WhatsApp Ryuza Official.
- Angka minimum `0`: tidak ada batas versi wajib.

Contoh setelah APK v2.4.9 dirilis (versionCode 49):

| Pengaturan | Nilai |
|---|---:|
| Versi terbaru | 49 |
| Nama versi terbaru | 2.4.9 |
| Versi minimum | 48 |

Build 47 dan lebih rendah wajib update. Build 48 mendapat pengingat biasa karena masih sama dengan batas minimum tetapi belum terbaru. Build 49 tidak mendapat pemberitahuan. Jika ingin semua versi di bawah 49 diwajibkan update, atur minimum menjadi `49`.

## Contoh data Firebase

```json
{
  "latestVersionCode": 49,
  "latestVersionName": "2.4.9",
  "minSupportedVersionCode": 48,
  "updateMessage": "Versi APK kamu sudah terlalu lama. Tekan tombol UNDUH VERSI TERBARU untuk membuka Saluran WhatsApp Ryuza Official."
}
```

Tautan Saluran WhatsApp: https://whatsapp.com/channel/0029VbAR6qO8kyyWG2te832B

## Kompatibilitas APK lama

Fitur pembacaan `minSupportedVersionCode` dan dialog versi ini tersedia mulai v2.4.8 / versionCode 48. Label tombol **UNDUH VERSI TERBARU** berlaku pada build v2.4.9 / versionCode 49. APK lama yang masih memiliki tombol **UNDUH & PERBARUI APLIKASI** tidak dapat mengubah teks atau aksi tombol dari jarak jauh melalui Firebase. Jangan mengisi `updateUrl` lama dengan link WhatsApp, karena APK versi lama memperlakukan field tersebut sebagai URL file APK. APK lama perlu diperbarui atau pengguna diarahkan melalui pengumuman WhatsApp.

## Build dan tanda tangan

Package aplikasi: `com.ryuzaofficialscriptml`. Untuk mengizinkan update tanpa uninstall, gunakan keystore tetap yang sama dengan APK sebelumnya.
