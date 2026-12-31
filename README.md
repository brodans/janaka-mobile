# JANAKA Presensi

Aplikasi presensi pegawai untuk Android, dibuat dengan Kotlin Multiplatform dan Compose. Data dan aturannya mengikuti dashboard JANAKA Admin.

## Fitur

- Presensi masuk dan pulang dengan bukti kedipan, lokasi presisi, dan watermark kecil permanen (logo, nama, waktu, alamat)
- Penolakan lokasi palsu, emulator, akurasi di atas 100 m, dan posisi di luar radius
- Satu akun terikat ke satu HP; hanya Admin yang dapat mereset
- Antrean offline dengan waktu server
- Riwayat, kalender, rekap bulanan (PDF dan CSV), rekap tahunan, dan statistik
- Kinerja: SKP, disiplin, kegiatan tupoksi, produktivitas, dan perkiraan TPP
- Aktivitas kerja, izin dan cuti beserta sisa jatahnya, jadwal, dan informasi
- Kartu pegawai dengan QR dan riwayat kepegawaian
- Untuk admin instansi: kehadiran pegawai, persetujuan, reset perangkat, dan dispensasi
- Kunci aplikasi dengan PIN atau biometrik (Android 11 ke atas)
- Widget layar utama, pintasan ikon, pengingat, dan cek kesiapan HP
- Lampiran foto atau PDF, foto terkompresi, dan pemantauan Wi-Fi atau data seluler
- Pembaruan dari GitHub Releases yang diunduh, diperiksa, dan dipasang dari dalam aplikasi

## Susunan

| Modul | Isi |
| --- | --- |
| `core/domain` | Aturan presensi, jadwal, dan rekap; Kotlin murni dengan tes |
| `core/data` | Firebase, Cloudinary, lokasi, antrean, dan pembaruan |
| `composeApp` | Layar bersama, kamera, dan watermark |
| `androidApp` | Aplikasi Android, notifikasi, dan sinkronisasi latar |

## Membangun

Butuh JDK 21 dan Android SDK. Isi `.env` di folder utama:

```properties
FIREBASE_API_KEY=
FIREBASE_APP_ID=
FIREBASE_PROJECT_ID=
FIREBASE_SENDER_ID=
CLOUDINARY_CLOUD_NAME=
CLOUDINARY_UPLOAD_PRESET=
CLOUDINARY_LEAVE_PRESET=
```

```bash
./gradlew :core:domain:jvmTest
./gradlew :androidApp:assembleGithubDebug
```

| Varian | Hasil | Pembaruan |
| --- | --- | --- |
| `github` | APK di GitHub Releases | Dari dalam aplikasi |
| `play` | AAB untuk Play Store | Lewat Play Store |

## Data percobaan

`tools/isi-data.mts` mengisi Firestore dengan satu instansi percobaan lengkap: akun, jadwal, riwayat, pengajuan, dan penilaian. Alat ini hanya membuat dokumen yang belum ada.

```bash
../JANAKA-Admin/node_modules/.bin/tsx tools/isi-data.mts                              # lihat rencana
../JANAKA-Admin/node_modules/.bin/tsx tools/isi-data.mts --tulis --lokasi=-7.86,111.46 # tulis, dengan titik kantor
```

Kata sandi akun tersimpan di `../janaka-kunci-rilis/akun-percobaan.txt`, di luar repo.

## Merilis

1. Naikkan `version-name` dan `version-code` di `gradle/libs.versions.toml`. Rumus `version-code`: mayor × 1000000 + minor × 1000 + tambalan.
2. Dorong tag yang sama, misalnya `v1.1.1`.

GitHub Actions menguji, menandatangani, memasang APK itu di emulator (Android 11, 14, dan 16), lalu menerbitkan APK serta AAB. Secret repo yang dibutuhkan: tujuh nilai di atas, `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, dan `KEY_ALIAS`.

Kunci penandatanganan harus tetap sama. Bila berganti, pembaruan ditolak dan ID perangkat pegawai ikut berubah. Play App Signing juga mengganti kunci, jadi pegawai yang pindah dari APK ke versi Play Store perlu memasang ulang dan perangkatnya direset admin.

## Lisensi pihak ketiga

Font Plus Jakarta Sans memakai SIL Open Font License (`assets/PlusJakartaSans-OFL.txt`). Peta © kontributor OpenStreetMap.
