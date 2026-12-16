<p align="center">
  <img src="ios/icons/logo.jpg" alt="WalletME" width="200">
</p>

<h1 align="center">WalletME</h1>
<p align="center">Aplikasi pencatat keuangan pribadi yang <b>offline</b>, ringan, dan bertema gelap.<br>
Dibuat oleh <b>Himang_dg</b> · <a href="https://s.id/himang">s.id/himang</a></p>



<div align="center">
<h3>Support Me</h3>
<table>
  <tr>
    <td align="center">
      <a href="https://paypal.me/DogGhozt" target="_blank" rel="noopener noreferrer">
        <img src="https://raw.githubusercontent.com/maurodesouza/profile-readme-generator/master/src/assets/icons/social/paypal/default.svg" width="52" height="40" alt="PayPal" />
      </a>
    </td>
    <td align="center">
      <a href="https://tako.id/himang" target="_blank" rel="noopener noreferrer">
        <img src="https://img.icons8.com/?size=100&id=13013&format=png&color=000000" width="52" height="40" alt="Tako" />
      </a>
    </td>
  </tr>
</table>
</div>


## Isi repositori

| Folder | Isi |
|---|---|
| `android/` | Aplikasi Android asli (Kotlin, Jetpack Compose, Material 3, Room) |
| `ios/` | Versi iPhone berupa aplikasi web (PWA) yang dipasang lewat Safari dan berjalan offline |
| `netlify.toml` | Pengaturan Netlify agar yang dipublikasikan hanya folder `ios/` |
| `PANDUAN.md` | Panduan pemakaian aplikasi |
| `CHANGELOG.md` | Riwayat perubahan |

Kedua versi memakai **format file cadangan (.json) yang sama**, jadi data bisa dipindah dari Android ke iPhone dan sebaliknya.

## Fitur

- Offline sepenuhnya — data hanya tersimpan di perangkat, tanpa server, tanpa iklan, tanpa pelacak
- Tema gelap, AMOLED, terang, dan 6 warna aksen
- Pemasukan, pengeluaran, transfer antar rekening + biaya admin
- Nominal desimal dengan pemisah ribuan otomatis, catatan panjang tanpa batas
- Rekening: tunai, bank, e-wallet, tabungan, kartu kredit, PayLater, investasi
  - Tabungan/investasi bisa dipisah dari "saldo tersedia"
  - Kartu kredit/PayLater dengan limit dan sisa limit
- Periode pembukuan bisa dimulai tanggal berapa saja (misal tanggal gajian 20 atau 25)
- Anggaran per kategori dan total, dengan tanda peringatan saat hampir habis
- Hutang & piutang dengan bunga, biaya admin, cicilan, dan jatuh tempo
- Target tabungan
- Transaksi berulang (gaji, tagihan, langganan)
- Laporan: grafik pemasukan vs pengeluaran 6 periode, diagram per kategori, wawasan
- Hapus dengan Urungkan + Tong Sampah 30 hari, arsip rekening & kategori
- Ekspor PDF, Excel (.xlsx), dan CSV
- Kunci PIN
- Khusus Android: widget layar utama, sidik jari, pengingat harian, cadangan otomatis ke folder pilihan, impor data DompetKu

## Android

### Pasang
Unduh file APK dari halaman **Releases** lalu pasang di HP (izinkan "instal dari sumber tidak dikenal").

### Build sendiri
Kebutuhan: JDK 17 dan Android SDK (platform 35). Cara termudah memakai Android Studio:

1. Buka folder `android/` di Android Studio.
2. Tunggu proses sinkronisasi Gradle selesai.
3. Menu **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.

Lewat command line:

```bash
cd android
./gradlew assembleRelease     # Windows: gradlew.bat assembleRelease
```

Di Windows juga bisa klik dua kali `android/BUILD_APK.cmd`. Hasilnya `android/WalletMe-v2.0.1.apk`.

> Build release ditandatangani dengan kunci debug lokal agar langsung bisa dipasang. Untuk dibagikan luas, buat kunci rilis sendiri.

## iPhone (PWA)

Folder `ios/` berisi aplikasi web statis (HTML, CSS, JavaScript murni) tanpa proses build.

### Publikasi lewat Netlify
1. Di Netlify: **Add new project → Import an existing project → GitHub**, pilih repo `WalletME`.
2. Netlify membaca `netlify.toml` dan otomatis memakai folder `ios` sebagai *publish directory*. Klik **Deploy**.
3. Setiap ada push ke GitHub, Netlify memperbarui situsnya otomatis.

### Pasang di iPhone
1. Buka alamat situs Netlify di **Safari**.
2. Ketuk **Bagikan → Tambahkan ke Layar Utama**.
3. Buka dari ikon di layar utama. Setelah itu aplikasi berjalan tanpa internet.

### Coba di komputer
```bash
cd ios
python -m http.server 8080
# buka http://localhost:8080
```

## Privasi

WalletME tidak mengirim data ke mana pun. Versi Android tidak meminta izin internet. Versi iPhone hanya memuat file aplikasinya sekali dari hosting, setelah itu semua data disimpan di perangkat (IndexedDB). Simpan file cadangan secara rutin.

## Pembuat

**Himang_dg** — dukung pengembangan dan kenali pembuatnya di **[s.id/himang](https://s.id/himang)**.

---

<p align="right">
  <a href="#top">
    <img src="https://img.icons8.com/?size=100&id=114041&format=png" alt="Back to top" width="70" height="70">
  </a>
</p>
<p align="center">
  Dibuat dengan ❤️ oleh <strong>HIMANG</strong>
</p>
