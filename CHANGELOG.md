# Changelog WalletME — by Himang_dg

## Android 2.0.0 — ditulis ulang dari nol
- Saldo **dihitung dari transaksi** (ledger tunggal), bukan angka statis → saldo tidak bisa "kacau" lagi.
- Tidak ada cascade delete: menghapus/arsip rekening atau kategori **tidak merusak** riwayat.
- 100% offline: **tanpa izin INTERNET**. APK 3,2 MB (v1: 18,6 MB).

## Bug v1 yang diperbaiki
- Backup v1 hanya file kosong → kini backup lengkap semua tabel (JSON).
- Login sidik jari v1 crash (Activity salah tipe) → kini FragmentActivity + BiometricPrompt.
- PIN v1 SHA-256 polos tanpa batas percobaan → PBKDF2 + salt + jeda setelah 5x salah.
- Ikon launcher v1 memakai `<text>` di vector (tidak valid) → ikon adaptif dari logo Himang_dg.

## Jawaban untuk masukan Play Store
| Masukan | Solusi v2 |
|---|---|
| Angka desimal, titik ribuan | Input nominal otomatis `1.250.000,50` |
| Dark mode | Default gelap + AMOLED + terang + 6 warna aksen |
| Kartu kredit & PayLater | Tipe rekening dengan limit, terpakai, sisa limit, bayar tagihan |
| Kategori terhapus bikin kacau | Arsip & pulihkan, gabung kategori, hapus hanya jika belum dipakai |
| Laporan mulai tanggal tertentu (mis. 20) | Tanggal mulai periode 1–28 untuk beranda, laporan, anggaran |
| Ekspor PDF / Excel | PDF siap cetak, Excel .xlsx asli, CSV |
| Widget saldo/pengeluaran | Widget layar utama + tombol catat cepat |
| Tab rekening, klik lihat mutasi | Detail rekening: saldo, masuk/keluar periode, semua riwayat |
| Backup salah tanggal saat restore | Dialog restore menampilkan tanggal pembuatan, perangkat, jumlah data, transaksi terakhir |
| Sinkron/pindah HP | Auto-backup harian + folder pilihan + bagikan ke Drive/WA + panduan pindah HP |
| Undo / akun terhapus | Geser hapus + URUNGKAN, Tong Sampah 30 hari, arsip rekening |
| Fitur anggaran per kategori | Anggaran per kategori/total, peringatan 80% & notifikasi lewat batas |
| Catatan dibatasi pendek | Catatan multi-baris tanpa batas |
| Bunga & biaya hutang | Bunga %, biaya admin, cicilan, tambah pinjaman, jatuh tempo |
| Grafik pemasukan + pengeluaran gabung | Grafik batang 6 periode + rasio % + donat per kategori |
| Ikon marketplace, pinjol, dll. | 64 ikon (marketplace, pinjol, bensin, motor, zakat, dll.) |
| Pos tabungan terpisah | Rekening Tabungan tidak dihitung di "saldo tersedia" + Target Tabungan |
| Pindah dari DompetKu | Impor langsung database DompetKu (MyWallet.db) |

## Fitur baru lainnya
Transaksi berulang otomatis • pengingat harian • pencarian & filter • duplikat transaksi •
koreksi saldo • wawasan (rata-rata harian, banding periode lalu, rasio menabung) • kunci otomatis.

## v2.0.1
- Tautan **Dukung Pengembangan** ke profil developer (s.id/himang): kartu di menu Lainnya, tombol di halaman Tentang, dan di kaki laporan PDF. Dibuka lewat browser HP; aplikasi tetap tanpa izin internet.

## iPhone (PWA) 2.0.1
- Versi iPhone berupa aplikasi web yang dipasang dari Safari dan berjalan offline.
- Fitur utama sama dengan Android: rekening, kategori, anggaran, hutang-piutang, target, transaksi berulang, laporan, ekspor PDF/Excel/CSV, PIN, tong sampah.
- Format file cadangan sama dengan Android.
