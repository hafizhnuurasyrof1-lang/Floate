# Melayang

Aplikasi Android orisinal berbasis **bubble mengambang** (floating app). Ketuk bubble untuk membuka menu cepat tanpa keluar dari aplikasi yang sedang dipakai.

## Fitur (v0.1)

- **Bubble** yang bisa digeser ke mana saja
- **Browser mengambang** (WebView) dengan kolom URL / pencarian Google
- **Terjemah** lewat Google Translate di browser mengambang
- **Pintasan** ke aplikasi (package name) atau link, bisa ditambah dan dihapus dari layar utama
- Notifikasi dengan tombol "Matikan"

## Cara build

### Opsi 1: Android Studio
1. Buka folder ini lewat **File > Open**.
2. Tunggu Gradle sync selesai, lalu jalankan di HP atau emulator.
3. Saat pertama dibuka, beri izin **Tampil di atas aplikasi lain**, lalu tekan **Nyalakan bubble**.

### Opsi 2: GitHub Actions (tanpa install apa pun)
Setiap `git push` menjalankan workflow `.github/workflows/build.yml` yang membuat debug APK.
Unduh dari tab **Actions > run terbaru > Artifacts > melayang-debug-apk**.

## Upload ke GitHub

```bash
cd melayang
git init
git add .
git commit -m "Melayang v0.1"
git branch -M main
git remote add origin https://github.com/<username>/melayang.git
git push -u origin main
```

Ganti `<NAMA KAMU>` di `LICENSE`, dan ubah `applicationId` / `namespace` di `app/build.gradle.kts` bila ingin nama paket sendiri.

## Struktur

```
app/src/main/java/com/example/melayang/
  MainActivity.kt     layar pengaturan (izin, nyala/mati, kelola pintasan)
  FloatingService.kt  bubble, menu cepat, browser mengambang
  ShortcutStore.kt    penyimpanan pintasan
```

## Ide pengembangan berikutnya

- Asisten AI mengambang (butuh API key dari penyedia AI pilihanmu; simpan jangan di repo)
- Crop layar dengan MediaProjection, lalu OCR (ML Kit) untuk terjemah layar
- Memindahkan dan mengubah ukuran jendela browser
- Pengaturan ukuran dan warna bubble

## Catatan

- Android 14+ mewajibkan foreground service untuk overlay seperti ini, sehingga notifikasi akan selalu tampil saat bubble aktif.
- Sebelum rilis ke Play Store, siapkan deskripsi penggunaan izin overlay dan penjelasan foreground service (tipe `specialUse`).
- Proyek ini tidak menyalin kode, desain, atau nama aplikasi lain.
