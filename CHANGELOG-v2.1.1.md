# Ryuza Official Script v2.1.1

## Auto Scan ZIP di Download
- Tab Simpan Skin kini dapat memindai file `.zip` dari folder Download dan subfolder hingga 4 tingkat.
- Akses folder diberikan sekali melalui Android Storage Access Framework dan disimpan sebagai izin URI persisten.
- Setiap membuka tab Simpan Skin, daftar ZIP dipindai ulang agar file baru ikut terdeteksi.
- Pengguna dapat memilih ZIP langsung dari daftar tanpa membuka file picker berulang kali.
- Nama file otomatis diisikan sebagai nama skin jika kolom nama masih kosong.
- Tombol pilih file manual tetap tersedia sebagai alternatif untuk folder lain.
- Pemindaian dibatasi 500 ZIP per proses agar penggunaan memori tetap terkendali.

## Keamanan & privasi
- Aplikasi hanya membaca folder yang secara eksplisit dipilih pengguna.
- Tidak meminta izin akses seluruh penyimpanan.
- ZIP tetap disalin ke penyimpanan privat aplikasi ketika tombol Simpan Skin ditekan.
