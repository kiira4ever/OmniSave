# OmniSave Android Wrapper (APK + Menu Share Langsung)

Project Android ini membungkus aplikasi web lokal **OmniSave** menjadi aplikasi Android asli (`.apk`) sehingga:
- Ikon **OmniSave** muncul di menu **Bagikan (Share)** pada Facebook, Instagram, Threads, TikTok, YouTube, dan aplikasi media sosial lainnya.
- Begitu Anda pilih **Bagikan &rarr; OmniSave**, aplikasi otomatis terbuka ke layar pilihan **Simpan Video (MP4)** atau **Simpan Musik / Suara (MP3)**.
- Terhubung otomatis ke server OmniSave di **Termux** (`http://127.0.0.1:8765`, bahkan dapat menyalakan server Termux secara otomatis jika `allow-external-apps = true` aktif) atau ke PC lewat Wi-Fi.

---

## Cara Membuat File `.apk` Gratis Lewat GitHub Actions (Tanpa Android Studio)

Anda tidak perlu menginstal Android Studio di PC. Cukup upload folder `android-app` ke GitHub lalu biarkan GitHub membuat file `OmniSave-Android.apk` secara otomatis:

### Langkah 1 — Buat Repository Baru di GitHub
1. Buka https://github.com dan login (atau buat akun gratis).
2. Klik ikon **`+`** di pojok kanan atas &rarr; **New repository**.
3. Isi nama repository, misalnya `omnisave-android`, pilih **Private** atau **Public**, lalu klik **Create repository**.

### Langkah 2 — Upload Isi Folder `android-app` ke GitHub
Anda bisa memakai cara **Git di terminal** (jika Git terpasang) atau **Upload langsung lewat web**:

**Cara A — Lewat Web GitHub (Paling Mudah):**
1. Di halaman repository baru Anda, klik **uploading an existing file**.
2. Buka folder `c:\Users\LENOVO\Videos\Captures\YOUTUBE KONTEN\social-downloader\android-app\` di Explorer.
3. **Drag & drop seluruh isi** folder `android-app` ke halaman GitHub — **pastikan folder tersembunyi `.github` ikut terupload** (aktifkan *Hidden items* di menu *View* Windows Explorer jika belum terlihat).
4. Klik **Commit changes**.

**Cara B — Lewat Terminal PowerShell (`git`):**
```powershell
cd "c:\Users\LENOVO\Videos\Captures\YOUTUBE KONTEN\social-downloader\android-app"
git init
git add .
git commit -m "Initial OmniSave Android wrapper"
git branch -M main
git remote add origin https://github.com/USERNAME_ANDA/omnisave-android.git
git push -u origin main
```

### Langkah 3 — Unduh File `OmniSave-Android.apk`
1. Buka tab **Actions** di repository GitHub Anda.
2. Klik workflow **Build OmniSave Android APK** (jika belum berjalan otomatis, klik **Run workflow**).
3. Tunggu sekitar 2–4 menit sampai centang hijau muncul.
4. Scroll ke bawah ke bagian **Artifacts** &rarr; klik **`OmniSave-Android-APK`** untuk mengunduh file ZIP, lalu ekstrak untuk mendapatkan **`OmniSave-Android.apk`**.

---

## Cara Memasang & Memakai di HP Android

1. Pindahkan `OmniSave-Android.apk` ke HP Anda, lalu ketuk untuk menginstal (izinkan *Install unknown apps* jika diminta Android).
2. Pastikan Anda sudah menjalankan update OmniSave terbaru di **Termux** HP (agar fitur otomatis menyalakan server aktif):
   - Di PC jalankan `Buka Aplikasi.bat` sebentar (satu Wi-Fi dengan HP).
   - Di Termux jalankan: `curl -sL http://192.168.1.12:8765/api/termux-update.sh | bash` *(sesuaikan IP PC Anda)*.
3. **Di Pengaturan Android &rarr; Aplikasi &rarr; OmniSave &rarr; Izin (Permissions)**: jika ada izin tambahan *"Run commands in Termux environment"*, aktifkan agar OmniSave bisa menyalakan server Termux otomatis di latar belakang.
4. Sekarang buka **Facebook / Instagram / Threads / TikTok / YouTube** &rarr; tekan **Bagikan (Share)** &rarr; pilih ikon **OmniSave** &rarr; langsung pilih **Simpan Video (MP4)** atau **Simpan Musik / Suara (MP3)**!
