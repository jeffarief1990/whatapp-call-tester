# WhatsApp Call Tester v0.1

Proyek eksperimen Android untuk mengevaluasi **satu sentuhan langsung panggilan WhatsApp**, sebelum membuat Senior Home Launcher. Bukan launcher, bukan aplikasi darurat siap pakai.

## Build APK lewat GitHub Actions (tanpa Android Studio)

1. Ekstrak ZIP ke folder baru.
2. Buat repository GitHub **private** kosong (jangan isi README otomatis).
3. Upload semua isi folder proyek ke root repository. Pastikan folder tersembunyi `.github/workflows/` ikut ter-upload. Jangan upload ZIP sebagai satu file.
4. Di GitHub, buka tab **Actions**. Pilih **Build WhatsApp Call Tester APK**. Workflow otomatis berjalan ketika ada push. Jika belum berjalan, klik **Run workflow** → **Run workflow**.
5. Tunggu status hijau. Buka hasil run, kemudian bagian **Artifacts**. Download **WhatsApp_Call_Tester_v0.1** (GitHub membungkus artifact sebagai ZIP).
6. Ekstrak artifact. Instal file `WhatsApp_Call_Tester_v0.1.apk` pada Android target. Android mungkin meminta izin instal dari sumber tersebut.

### Alternatif upload via Git (Windows CMD)

Buka CMD pada folder yang berisi `settings.gradle`, lalu jalankan:

```bat
git init
git add .
git commit -m "WhatsApp Call Tester v0.1"
git branch -M main
git remote add origin https://github.com/USERNAME/NAMA-REPO.git
git push -u origin main
```

Ganti USERNAME dan NAMA-REPO. Pastikan Git sudah terinstal dan Anda memiliki akses push. Repository tidak dibuat otomatis oleh proyek ini.

## Build lokal

- JDK 17, Gradle 8.9, Android SDK Platform 35, Build Tools 35.0.0.
- AGP 8.7.3; minSdk 23 (Android 6); targetSdk 34; tidak ada dependensi library pihak ketiga.
- Buka folder proyek pada Android Studio yang kompatibel atau jalankan dari terminal dengan Gradle 8.9 tersedia di PATH.
- `gradle :app:assembleDebug :app:lintDebug`
- APK ada di `app/build/outputs/apk/debug/app-debug.apk`.
- Proyek tidak menyertakan Gradle wrapper JAR; workflow memasang Gradle 8.9 sendiri. Untuk lokal, gunakan Gradle terinstal atau buat wrapper dengan `gradle wrapper --gradle-version 8.9`.
- APK debug otomatis ditandatangani menggunakan debug key dari mesin builder. Jika build berikutnya memakai key berbeda, Android mungkin tidak bisa memasang sebagai update: uninstall versi lama terlebih dahulu jika diperlukan.

## Cara uji (disarankan)

1. Pastikan WhatsApp sudah login, internet aktif, izin Kontak di WhatsApp aktif, dan calon penerima tersimpan dalam kontak HP. Pilih anggota keluarga yang bersedia menerima panggilan.
2. Buka **WA Call Tester**. Tekan **Pilih nomor dari kontak** lalu berikan izin READ_CONTACTS.
3. Pilih nomor HP milik kontak (gunakan format internasional +62 jika memungkinkan).
4. Log menampilkan jumlah baris MIME voice/video yang ditemukan untuk contact ID terkait. Jika tidak muncul, cek apakah aplikasi Kontak menampilkan opsi panggilan WhatsApp dan apakah kontak tersinkron.
5. Tekan **WhatsApp — Voice Call** sekali. Jika ada lebih dari satu baris yang cocok, atau nomor tidak bisa dicocokkan dengan andal, pilih dan verifikasi tujuan secara manual. Jangan lanjut jika nomor tidak dikenal.
6. Perhatikan: apakah WhatsApp langsung menunjukkan layar memanggil? Apakah HP penerima benar-benar berdering? Apakah ada konfirmasi atau tombol tambahan? Akhiri panggilan.
7. Kembali ke tester dengan tombol Back/Recent. Pilih hasil observasi yang sesuai. Jika salah tujuan, segera akhiri dan tandai gagal.
8. Ulangi untuk **Video Call**, kemudian **Telepon biasa — Direct Call** (meminta CALL_PHONE saat pertama, setelah diizinkan tekan tombol lagi), dan **Buka dialer** (tidak langsung menelepon, pembanding).
9. Tekan **Salin log** lalu kirimkan log ke ChatGPT bila ingin didiagnosis. Tidak ada pengiriman data otomatis.

### Interpretasi hasil

- **PASS:** satu sentuhan pada tombol mengakibatkan panggilan ke kontak yang benar, tanpa konfirmasi tambahan, dan penerima berdering.
- **PARTIAL:** WhatsApp terbuka tetapi masih harus menekan tombol panggil / konfirmasi, atau perlu memilih ulang akun/baris.
- **FAIL:** tidak ada data MIME, activity tidak dapat dibuka, target salah, atau panggilan tidak berjalan.
- Log “Intent dikirim tanpa exception” **bukan** bukti WhatsApp memulai panggilan. Tester tidak dapat membaca status panggilan WhatsApp melalui API publik; observasi harus manual.

Uji beberapa kali dengan Wi-Fi dan data seluler jika tersedia, setelah menutup WhatsApp, dan setelah restart HP. Jangan gunakan aplikasi eksperimen ini sebagai satu-satunya sarana darurat. Sediakan panggilan seluler biasa atau cara lain.

## Teknis

Membaca `ContactsContract.Data` berdasarkan aggregate contact ID terpilih dan dua MIME WhatsApp:

- Voice: `vnd.android.cursor.item/vnd.com.whatsapp.voip.call`
- Video: `vnd.android.cursor.item/vnd.com.whatsapp.video.call`

Mengirim `Intent.ACTION_VIEW` dengan `setDataAndType(content://com.android.contacts/data/<dataId>, mime)` dan pembatasan paket. Paket normal `com.whatsapp`; paket Business `com.whatsapp.w4b` digunakan jika tipe akun pada RawContacts mengindikasikannya. Pemilihan akun kloning/work profile tidak didukung. Intent ini tidak dijamin oleh API publik WhatsApp, bisa berubah atau tidak didukung versi tertentu. Tester tidak melakukan auto-tap atau menggunakan Accessibility Service.

Izin: READ_CONTACTS (untuk data nomor dan row MIME), CALL_PHONE (untuk telepon seluler langsung). Tidak ada izin INTERNET, akses mikrofon, kamera, atau root pada tester; WhatsApp sendiri membutuhkan izin dan koneksi yang sesuai. Log tidak memasukkan nomor/nama atau URI kontak lengkap, tetapi mencantumkan model perangkat, versi aplikasi, kelas resolver, dan kode kegagalan. Nama/nomor ditampilkan di layar untuk verifikasi, tidak ditulis ke log.

Referensi teknis:
- https://stackoverflow.com/questions/38655458/android-make-a-whatsapp-call-via-app-link-intent/46049004
- https://developer.android.com/reference/android/provider/ContactsContract.Data
- https://developer.android.com/build/releases/about-agp

## Status validasi

Proyek sumber dan workflow disediakan. Perlu menjalankan CI untuk memastikan compile APK, lalu menguji secara fisik pada WhatsApp/perangkat target. Tidak ada klaim bahwa panggilan sudah berhasil di perangkat.
