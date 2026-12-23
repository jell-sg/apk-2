# Firebase backend Ryuza Official

Project ID: `skinml-8871f`

Dashboard Admin utama tetap tersedia di root project sebagai `admiserial-live-stats.html`. Dashboard ini mempertahankan login admin, pengelolaan serial key, pemantauan perangkat, total HP unik yang pernah login, dan pengiriman pengumuman. Hanya tab Admin Update Center yang dihapus. Folder Firebase Hosting ini hanya memuat konfigurasi rules/backend.

## Mengatur versi terbaru
Buka Firebase Console → Realtime Database → Data → `/appControl`, kemudian ubah `latestVersionCode` dan `latestVersionName`. Untuk v2.4.8 gunakan `48` dan `2.4.8`. Pastikan `minSupportedVersionCode` bernilai `0` selama transisi agar APK lama tidak terjebak pada layar update wajib lama.

## Mengirim pemberitahuan ke APK lama
Buka `/appNotifications` lalu tambahkan child baru ber-ID unik, dengan `title`, `body`, `url`, `createdAtMs` (angka Unix milidetik saat ini), dan `active: true`. Contoh lengkap ada di `../docs/VERSION-NOTICE-SETUP-ID.md`. APK lama v2.3.4 ke atas dapat menerima broadcast saat aplikasi sedang aktif.

## Aturan database
Gunakan `database.rules.json` yang sudah ada. File rules sengaja dipertahankan supaya login serial key dan presence yang sudah terhubung tidak berubah.

## Pengelolaan lisensi
Tidak ada halaman Admin di project ini. Pengelolaan autentikasi dan data lisensi dilakukan melalui Firebase Console. Jangan menghapus node `/licenses`, `/presence`, atau `/admins` yang sudah dipakai.


Pengaturan batas minimum versi sekarang dilakukan melalui menu **Versi Minimum** di dashboard Admin. Menu ini menyimpan `minSupportedVersionCode` bersama `latestVersionCode`, `latestVersionName`, dan `updateMessage` di `/appControl`.
