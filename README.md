# CatatanQuu

Aplikasi catatan Android Native berbasis **Kotlin** dengan package name `com.zulhanpedia.catatan.quu`.

## Fitur Utama
- Manajemen catatan lengkap (CRUD) dengan **Room SQLite**
- Input **Tanggal, Bulan, dan Tahun wajib** + `DatePickerDialog`
- Kategori berwarna (*Pribadi, Kerja, Belanja, Ide, Keuangan, Kuliah*)
- Mode **Teks** atau **Checklist (To-Do)** dengan coret selesai
- **Pin catatan**, pencarian real-time, filter Bulan/Tahun/Kategori
- **Dark Mode** otomatis/manual & FAB `+`
- Kunci aplikasi dengan **PIN / Biometrik (`BiometricPrompt`)**
- Salin & bagikan cepat ke **WhatsApp / aplikasi lain**
- **Backup & Restore 1-klik** ke Google Drive `appDataFolder` (`catatanquu_backup.json`)
- **Deteksi Update Otomatis** dari GitHub Releases (`ZulhanPedia/CatatanQuu`)
- **Widget Home Screen** menampilkan 1 catatan utuh agar terbaca jelas dengan tombol `<` / `>` dan **overlay edit langsung** di atas Home Screen

## Build Otomatis & Update Tanpa Hapus Aplikasi (Keystore Permanen)
Tambahkan 4 **Repository Secrets** di GitHub (`Settings > Secrets and variables > Actions`):
- `KEYSTORE_BASE64` — isi file `.jks` hasil `base64 -w 0`
- `KEYSTORE_PASSWORD` — password keystore
- `KEY_ALIAS` — alias key (mis. `catatanquu`)
- `KEY_PASSWORD` — password key

Dengan keystore permanen, setiap APK rilis baru ditandatangani kunci yang sama sehingga user bisa **langsung update tanpa menghapus aplikasi** dan SHA-1 Google Drive tidak berubah.

## Instalasi Baru Selalu Bersih
Database Room (`catatanquu.db`) tidak memiliki data dummy bawaan dan `android:allowBackup="false"` diterapkan sehingga setiap pengguna baru memulai dari **0 catatan**. Backup dilakukan eksplisit 1-klik lewat Google Drive (`appDataFolder`).
