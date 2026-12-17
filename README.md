# Gesture Launcher

Launcher Android tanpa ikon & tanpa drawer. Aplikasi dibuka dengan menggambar gestur di layar.

- Tekan-tahan di area kosong: Wallpaper, Widget, Pengaturan
- Pengaturan -> "Daftarkan aplikasi": gambar gestur lalu pilih aplikasi. Gestur boleh multi-goresan (mis. "GT" = G 1 goresan + T 2 goresan = 3 goresan); tombol "Urungkan" menghapus goresan terakhir
- Di layar utama: gambar goresan satu per satu; setelah jeda ~0,6 detik tanpa goresan baru, seluruhnya dikenali sebagai satu gestur. Jumlah & urutan goresan harus sama dengan saat didaftarkan
- Daftar gestur (dengan gambar tinta) bisa dihapus di Pengaturan; ada slider toleransi
- Ikon status/navigasi otomatis gelap/terang mengikuti wallpaper

## Build
Push ke GitHub -> tab Actions -> "Build APK" -> unduh artifact `GestureLauncher-debug`.
Lokal: `gradle assembleDebug` (Gradle 8.9, JDK 17).

## Jejak gestur (Pengaturan -> Jejak gestur)
Pratinjau langsung di kotak coba; pilih salah satu dari lima:
1. Tinta Sumi - kuas hitam ala kaligrafi Jepang (tebal saat pelan, tipis saat cepat, ujung terangkat)
2. Riak Air - riak melebar seperti menulis di permukaan air
3. Cahaya Neon - garis bercahaya (bawaan)
4. Bara Api - percikan bara naik dan berubah warna
5. Kilau Bintang - bintang kecil berkelip

## UI
Material Design 3 (library `com.google.android.material`): warna dinamis Material You di Android 12+,
palet baseline di bawahnya, tema terang/gelap otomatis. Komponen: MaterialButton, MaterialCardView,
BottomSheetDialog, Chip, Slider, TextInputLayout, MaterialAlertDialog. Ikon vektor Material Symbols,
ikon aplikasi adaptive + monochrome (themed icon Android 13+), transisi layar & animasi masuk bergaya
emphasized easing. Token warna diambil dari tema lewat `Ui.kt`.
