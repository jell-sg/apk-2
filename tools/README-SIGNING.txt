SETUP SINGKAT
1. Ekstrak ZIP di PC Windows.
2. Pastikan Android Studio atau JDK 17 terpasang.
3. Jalankan PowerShell di folder project:
   powershell -ExecutionPolicy Bypass -File .\tools\Create-Ryuza-SigningBundle.ps1
4. Script otomatis membuat keystore permanen baru dan menyalin bundle Base64.
5. Buat tepat satu GitHub Secret: RYUZA_SIGNING_BUNDLE. Paste bundle dari clipboard.
6. Jalankan GitHub Actions lagi.

JANGAN upload ryuza-release.jks atau RYUZA-SIGNING-BACKUP-KEEP-PRIVATE.txt ke GitHub publik. Simpan keduanya dengan aman.

Karena kunci lama tidak tersedia, APK pertama dengan kunci baru memerlukan migrasi manual: catat serial key, uninstall APK lama, instal APK baru, lalu login kembali. Pembaruan berikutnya akan normal selama kunci baru yang sama terus digunakan.
