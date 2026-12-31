# 📺 TVT Launcher - BETA1 untuk Android TV / TV Box

Launcher yang ringan, cepat, dan sepenuhnya fokus pada kenyamanan penggunaan untuk Android TV dan TV Box. Dikembangkan agar intuitif dengan remote control, tanpa lag, dan visual yang bersih.

## ✨ Fitur Utama

- **Navigasi 100% via D-Pad (Remote Control):** Tanpa panah mouse yang tersangkut.Fokus mengalir dengan mulus di antara aplikasi.



- **Pintasan Kustom:** Tahan tombol "OK" pada salah satu dari 3 kartu utama untuk memilih aplikasi yang ingin Anda sematkan di sana!



- **Opsi Aplikasi Lanjutan:** Tahan tombol "OK" pada aplikasi di grid bagian bawah untuk membuka menu penghapusan cepat,
- **Pendengar Sistem Cerdas:** Daftar aplikasi diperbarui otomatis secara real-time saat Anda memasang atau menghapus aplikasi (tanpa perlu merestart TV).
- **Banner Kustom:** Klik banner di bagian atas untuk mengganti gambar latar dengan salah satu dari galeri Anda,

- **Proteksi Anti-Crash:** Tombol Wi-Fi dan Bluetooth yang cerdas, menyesuaikan diri dengan berbagai merek TV Box tanpa menutup aplikasi,
- **Pembaruan Otomatis (OTA):** Launcher memeriksa rilis baru dan menampilkan popup pembaruan sendiri. Tekan "Perbarui sekarang", APK diunduh lalu pemasang Android terbuka.

## 🖼️ Tampilan Aplikasi
<img width="1280" height="720" alt="Screenshot_20260806-135036" src="https://github.com/user-attachments/assets/536947d3-da68-4b6c-93cf-2c77841abeff" />
<img width="1280" height="720" alt="Screenshot_20260806-135045" src="https://github.com/user-attachments/assets/70183053-437f-457e-acad-9d93ce12124e" />

## 📥 Cara Mengunduh dan Memasang di TV Box Anda

Anda tidak perlu memahami kode untuk menggunakannya! Ikuti langkah-langkah berikut:



1. Buka tab **[Releases](https://github.com/kdsmedia/TVT2/releases)** di sisi kanan halaman ini,
2. Unduh file `.apk` dari versi terbaru (contoh: `TVT-v1.0.0.apk`),
3. Pindahkan file ke **Flashdisk** atau kirim ke TV Anda via Wi-Fi menggunakan aplikasi *Send Files to TV*,
4. Di TV Box Anda, buka **Pengelola File**(File Manager), klik `.apk`, lalu klik **Instal**,
5. Tekan tombol "Home" (ikon rumah) di remote Anda, lalu pilih TVT Launcher sebagai launcher bawaan!

## 🛠️ Teknologi yang Digunakan
- **Kotlin**
- **Android Studio / SDK Android TV**
- **ConstraintLayout & GridView (dioptimalkan untuk D-Pad)**

## 🔄 Pembaruan Otomatis (OTA)

Launcher mengecek rilis terbaru di GitHub Releases saat dibuka, lalu mengulanginya
setiap 6 jam selama aplikasi berjalan. Bila ada versi lebih baru, popup pembaruan
muncul sendiri.

Rilis aktif: **[v1.0.1](https://github.com/kdsmedia/TVT2/releases/latest)**.
Unduh `TVT-v1.0.1.apk` dari halaman rilis tersebut. Berkas `.aab` **tidak bisa
dipasang manual** — kalau dibuka di TV box, Android akan bilang "Paket tidak valid".

Alur yang dilihat pengguna:

1. Popup **"Pembaruan tersedia vX.Y.Z"** berisi catatan rilis.
2. Tekan **Perbarui sekarang** → APK diunduh di latar belakang (notifikasi unduhan muncul).
3. Setelah selesai, pemasang Android terbuka. Pada pemasangan pertama, TV akan meminta
   izin **"Instal aplikasi tidak dikenal"** untuk TVT — izinkan sekali saja.
4. Tekan **Nanti** → versi tersebut tidak ditanya lagi; popup muncul kembali hanya
   saat ada versi yang lebih baru lagi.

Catatan teknis:

- Sumber pembaruan: `kdsmedia/TVT2` (diatur lewat `OTA_REPOSITORY` di `app/build.gradle.kts`).
- Pengecekan memakai GitHub API tanpa token (kuota 60 permintaan/jam per IP), di-throttle
  minimal 1 jam antar pengecekan dalam satu sesi.
- Pemasangan senyap hanya bisa untuk aplikasi *device owner*; build biasa selalu
  meminta konfirmasi pengguna.
- APK diunduh ke penyimpanan privat aplikasi, jadi tidak perlu izin storage.

### Cara merilis versi baru agar OTA berjalan

1. Naikkan `versionCode` dan `versionName` di `app/build.gradle.kts`.
2. Build: `./scripts/build_release.sh` (menghasilkan APK + AAB).
3. Buat GitHub Release dengan tag `vX.Y.Z` (harus lebih tinggi dari `versionName`).
4. Lampirkan APK hasil build sebagai **asset** rilis — aset pertama berakhiran `.apk`
   yang akan diunduh perangkat.

Tanpa tag yang naik atau tanpa asset `.apk`, popup tidak akan pernah muncul.

## ℹ️ Menu Tentang

Kartu **Info** (ikon paling kanan pada baris kartu) membuka dialog Tentang yang berisi:

| Menu | Isi |
|---|---|
| Tentang Aplikasi | Deskripsi singkat TVT Launcher dan pengembangnya |
| Kebijakan Privasi | Data apa yang dibaca/disimpan, akses internet, izin, tanpa iklan dan analitik |
| Disclaimer | Status "as is", tidak berafiliasi dengan pihak ketiga, batasan tanggung jawab |
| Hubungi Kami | Membuka aplikasi email perangkat; alamat email tidak pernah ditampilkan di layar |
| Beri Rating di Play Store | Membuka halaman Play Store aplikasi, dengan fallback ke browser |
| Versi Build Aplikasi | Nama paket, versi, kode versi, minSdk, targetSdk, dan versi Android perangkat |

Teks panjang disimpan di `app/src/main/res/raw/` (`tentang.txt`, `kebijakan_privasi.txt`,
`disclaimer.txt`) supaya mudah diperbarui tanpa menyentuh kode. Versi yang tampil dibaca
dari `BuildConfig`, jadi otomatis ikut saat `versionName`/`versionCode` dinaikkan.

## 👨‍💻 Kontribusi
Segera hadir versi baru...