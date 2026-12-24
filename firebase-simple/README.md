# Firebase backend Ryuza Official

Project ID: `skinml-8871f`

## Versi project
APK Ryuza Official Script `2.5.7` (versionCode `57`), package `com.ryuzaofficialscriptml`.

## Firebase Rules
Gunakan `database.rules.json` atau `Ryuza-Realtime-Database-Rules-v2.5.7.json`. Rules ini mempertahankan autentikasi lisensi, presence perangkat, diagnostik Admin, appControl, pengumuman, serta event pemasangan privat Admin. Rules juga menambahkan `/communityScriptActivity` untuk notifikasi pemasangan script anonim kepada anggota yang memiliki lisensi aktif.

Feed komunitas hanya berisi `fileName` dan `createdAtMs`. UID, serial key, path penyimpanan, isi ZIP, IMEI, dan lokasi tidak dikirim ke feed tersebut. Pengguna aktif dan Admin dapat membaca feed; hanya pengguna dengan lisensi aktif dapat menambahkan event baru.

## Mengatur versi terbaru
Buka Firebase Console → Realtime Database → Data → `/appControl`, kemudian atur `latestVersionCode: 57`, `latestVersionName: "2.5.7"`, dan `minSupportedVersionCode` sesuai kebijakan rilis. Nilai `0` berarti tidak memaksa upgrade minimum.

## Notifikasi aktivitas pemasangan
APK mengirim event setelah proses ekstraksi berhasil. Anggota lain yang sedang membuka aplikasi memeriksa feed secara berkala dan dapat menerima notifikasi sistem. Untuk notifikasi push saat aplikasi tertutup, diperlukan Firebase Cloud Messaging dan backend pengirim; polling aplikasi saat aktif belum memberikan jaminan push di background.

## Pengelolaan lisensi
Pengelolaan autentikasi dan data lisensi tetap dilakukan melalui dashboard Admin/Firebase. Jangan menghapus node `/licenses`, `/presence`, atau `/admins`.
