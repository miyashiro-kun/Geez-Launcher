<div align="center">

<img src="https://raw.githubusercontent.com/miyashiro-kun/Ss-galery-/refs/heads/main/7632b64f-bbcd-4e42-b4dc-478cf8fefa2d.jpg" width="200"></br> Geez Launcher

**Tanpa ikon. Tanpa drawer. Cukup gambar.**

Launcher Android minimalis yang membuka aplikasi lewat coretan gestur di layar utama,
lengkap dengan 35 efek jejak animasi, tampilan Material You, dan 5 pilihan bahasa.

![Android](https://img.shields.io/badge/Android-8.1%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-100%25-7F52FF?logo=kotlin&logoColor=white)
![Material 3](https://img.shields.io/badge/Material%203-Dynamic%20Color-6750A4?logo=materialdesign&logoColor=white)
![License](https://img.shields.io/badge/License-GPLv3-blue)

</div>

---

## ✨ Ide dasarnya

Layar utama Geez kosong, hanya wallpaper dan widget pilihanmu. Mau buka WhatsApp? Gambar **W**.
Mau buka kamera? Gambar lingkaran. Setiap aplikasi punya coretan sendiri yang kamu tentukan, boleh satu goresan atau beberapa.

```mermaid
flowchart LR
    A[Gambar goresan<br/>di layar utama] --> B{Jeda ~0,6 dtk<br/>tanpa goresan baru?}
    B -- belum --> A
    B -- ya --> C[Coretan dinormalisasi<br/>dan dicocokkan]
    C -- cocok --> D[Aplikasi terbuka 🚀]
    C -- tidak cocok --> E[Edge light berkedip merah]
```

## 📸 Tangkapan layar

<div align="center">
<table>
  <tr>
    <td align="center"><img src="https://raw.githubusercontent.com/miyashiro-kun/Ss-galery-/refs/heads/main/Screenshot_20261218_131953.jpg" width="200"><br><sub>Tampilan 1 </sub></td>
    <td align="center"><img src="https://raw.githubusercontent.com/miyashiro-kun/Ss-galery-/refs/heads/main/Screenshot_20261218_131835.jpg" width="200"><br><sub>Tampilan 2</sub></td>
    <td align="center"><img src="https://raw.githubusercontent.com/miyashiro-kun/Ss-galery-/refs/heads/main/Screenshot_20261218_131857.jpg" width="200"><br><sub>Tampilan 3</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="https://raw.githubusercontent.com/miyashiro-kun/Ss-galery-/refs/heads/main/Screenshot_20261218_131906.jpg" width="200"><br><sub>Tampilan 4</sub></td>
    <td align="center"><img src="https://raw.githubusercontent.com/miyashiro-kun/Ss-galery-/refs/heads/main/Screenshot_20261218_125250.jpg" width="200"><br><sub>Tampilan 5</sub></td>
    <td align="center"><img src="https://raw.githubusercontent.com/miyashiro-kun/Ss-galery-/refs/heads/main/Screenshot_20261218_131953.jpg" width="200"><br><sub>Tampilan 6</sub></td>
  </tr>
</table>
</div>

## 🎯 Fitur

### Gestur
- **Multi-goresan.** Contoh: `G` + `T` dihitung sebagai satu gestur. Jumlah dan urutan goresan harus sama dengan saat mendaftar.
- **Daftarkan gestur** dengan kanvas khusus, tombol *Ulangi* dan *Urungkan goresan terakhir*, serta pemilih aplikasi dengan pencarian.
- **Penolak gestur kembar.** Gestur yang terlalu mirip dengan milik aplikasi lain ditolak saat disimpan.
- **Ketepatan gestur** bisa diatur: *Ketat*, *Seimbang*, atau *Longgar*.
- **Jeda antar goresan** bisa diatur (0,3 sampai 1,5 detik).
- **Gestur terdaftar** tampil sebagai kartu grid. Tiap kartu memutar ulang goresannya satu per satu dengan garis neon putih di atas latar gelap, seperti diagram urutan goresan, dan bisa dihapus dari situ.

### Pembaruan
- **Cek pembaruan otomatis** dari GitHub Releases saat launcher dibuka (maks. tiap 6 jam), lengkap dengan pop up *Abaikan* / *Download*.
- **Unduh dengan progres** dan tombol *Batal*. Dialog boleh ditutup, progres tetap terlihat di *Tentang*. Setelah selesai: *Install* atau *Nanti*.

### 🌈 35 jejak gestur
Efek visual saat kamu menggambar, dengan pratinjau animasi langsung di layar pemilihan.

| | | | | |
|---|---|---|---|---|
| Tinta Sumi | Riak Air | Cahaya Neon *(bawaan)* | Bara Api | Kilau Bintang |
| Aurora | Komet | Gelembung | Petir | Sakura |
| Kunang-kunang | Hati | Piksel | Hujan Digital | Asap |
| Salju | Kembang Api | Konfeti | Glitch | DNA Heliks |
| Rasi Bintang | Jejak Kaki | Cipratan Cat | Sirkuit | Hujan |
| Kristal Es | Orbit Planet | Pusaran | Cat Air | Kapur |
| Equalizer | Kaca Retak | Pita Satin | Kupu-kupu | Sarang Lebah |

### 🧩 Widget
- Tekan-tahan layar kosong, pilih **Widget**, lalu tempatkan di grid.
- Ukuran grid bisa diatur (3 sampai 5 kolom, 3 sampai 6 baris), plus latar semi-transparan di belakang widget.
- Seret widget ke area hapus di dasar layar. Kubahnya semi transparan, membuka tutup tempat sampah saat didekati, dan berubah merah saat siap dilepas.

### 🎨 Tampilan
- **Material Design 3** dengan warna dinamis Material You (Android 12+), mode terang/gelap otomatis.
- Ikon status bar dan navigasi menyesuaikan terang/gelap wallpaper secara otomatis.
- **Gradasi bilah sistem** (atas/bawah) agar ikon tetap terbaca di wallpaper cerah, dengan ukuran dan kekuatan yang bisa diatur.
- **Redupkan layar saat gestur** dengan fade lembut, kekuatan dan durasinya bisa diatur.
- **Edge light.** Kedipan cahaya di tepi layar sebagai pengganti toast: warna berbeda untuk *gestur tidak dikenali* dan *gestur berhasil ditambahkan*.
- Ikon adaptive + monochrome (themed icon Android 13+), serta transisi layar dengan emphasized easing.

### 🌐 Bahasa
Pilih di **Pengaturan → Sistem → Bahasa** (paling atas), berlaku langsung tanpa restart manual:

| Bahasa | Tampilan |
|---|---|
| Indonesia *(bawaan)* | Bahasa Indonesia |
| Jawa | Basa Jawa |
| Jepang | 日本語 |
| Jepang (romaji) | Nihongo (Romaji) |
| Inggris | English |

Terjemahan ada di satu tempat, yaitu `I18n.kt`. Untuk memperbaiki kata atau menambah bahasa baru, cukup edit tabelnya.

### 🛠️ Alat bantu
- **Rekam log** untuk menelusuri masalah, bisa dibagikan atau disalin langsung dari Pengaturan.
- **Tentang aplikasi** (paling bawah di tab Sistem): versi, lisensi, dan cara kerja singkat.

## ⚙️ Pengaturan

Tekan-tahan layar kosong → **Pengaturan**. Menu dibagi tiga tab yang bisa digeser:

| Tab | Isi |
|---|---|
| **Gestur** | Jejak gestur · Gestur terdaftar · Ketepatan · Jeda antar goresan |
| **Tampilan** | Tata letak widget · Redupkan layar · Gradasi bilah sistem · Edge light |
| **Sistem** | Bahasa · Rekam log · Semua aplikasi · Jadikan launcher default · Tentang aplikasi |

## 🚀 Memulai

1. Pasang APK, lalu tekan tombol Home dan pilih **Geez Launcher** (*Selalu*).
2. Tekan-tahan layar kosong → **Pengaturan** → **Gestur terdaftar** → **Daftarkan gestur**.
3. Gambar coretanmu, pilih aplikasinya, lalu simpan.
4. Kembali ke layar utama dan gambar coretan itu.

> 💡 **Tips:** gambar yang agak besar dan khas lebih mudah dikenali. Coretan yang terlalu pendek akan ditolak.
> Gestur banyak goresan sering terpotong? Perpanjang *Jeda antar goresan*.

## 🏗️ Build

### Lewat GitHub Actions (disarankan)

Workflow `Build APK` menandatangani APK dengan keystore tetap, supaya setiap build bisa menimpa versi yang sudah terpasang.

1. Buat keystore sekali saja:
   ```bash
   keytool -genkeypair -v -keystore release.jks -alias geez \
     -keyalg RSA -keysize 2048 -validity 10000
   base64 -w0 release.jks   # salin hasilnya
   ```
2. Di repo: **Settings → Secrets and variables → Actions**, tambahkan:

   | Secret | Isi |
   |---|---|
   | `KEYSTORE_BASE64` | hasil `base64` dari `release.jks` |
   | `KEYSTORE_PASSWORD` | password keystore |
   | `KEY_ALIAS` | alias kunci (contoh: `geez`) |
   | `KEY_PASSWORD` | password kunci |

3. Buka tab **Actions → Build APK → Run workflow**, lalu unduh artifact `GeezLauncher-debug`.

### Lokal

Butuh JDK 17 dan Gradle 8.9:

```bash
gradle assembleDebug
```

APK ada di `app/build/outputs/apk/debug/`. Tanpa variabel keystore, build lokal memakai debug keystore bawaan Android.

## 🗂️ Struktur kode

Semua kode ada di `app/src/main/java/com/ian/geezlauncher/`.

| File | Tugas |
|---|---|
| `LauncherActivity` | Layar utama, menu tekan-tahan, widget, area hapus |
| `GestureLayer` · `GestureRecognizer` · `GestureStore` | Menangkap goresan, mengenali, dan menyimpan gestur |
| `RegisterGestureActivity` · `RegisteredGesturesActivity` | Mendaftarkan gestur dan melihat/mengelolanya |
| `Trails` · `TrailPreviewView` · `TrailSettingsActivity` | 35 efek jejak dan pratinjaunya |
| `WidgetGrid` · `WidgetPicker` · `TrashView` | Grid widget, pemilih widget, dan area hapus |
| `SettingsActivity` · `AboutActivity` | Pengaturan bertab dan layar Tentang aplikasi |
| `I18n` | Mesin terjemahan dan tabel 5 bahasa |
| `Scrim` · `EdgeFlashView` | Gradasi bilah sistem, redup layar, dan edge light |
| `Ui` | Pembantu Material 3: warna tema, tombol, kartu, sheet, animasi |
| `LogRecorder` | Perekam log |

## 📋 Persyaratan

- Android 8.1 (API 27) atau lebih baru
- Target SDK 34

## 📄 Lisensi

Dirilis di bawah [GNU GPL v3](LICENSE).
