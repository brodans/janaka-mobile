# JANAKA Presensi

Aplikasi presensi pegawai untuk Android, dibuat dengan Kotlin Multiplatform dan Compose. Data dan aturannya mengikuti dashboard JANAKA Admin.

## Fitur

- Presensi masuk dan pulang dengan bukti kedipan, lokasi presisi, dan watermark permanen (nama, NIP, waktu, alamat, koordinat, peta)
- Penolakan lokasi palsu, emulator, akurasi di atas 100 m, dan posisi di luar radius
- Satu akun terikat ke satu HP; hanya Admin yang dapat mereset
- Antrean offline dengan waktu server
- Aktivitas kerja, izin dan cuti, jadwal, riwayat, rekap PDF, informasi, dan pengingat
- Pembaruan dari GitHub Releases yang diunduh, diperiksa, dan dipasang dari dalam aplikasi

## Susunan

| Modul | Isi |
| --- | --- |
| `core/domain` | Aturan presensi, jadwal, dan rekap; Kotlin murni dengan tes |
| `core/data` | Firebase, Cloudinary, lokasi, antrean, dan pembaruan |
| `composeApp` | Layar bersama, kamera, dan watermark |
| `androidApp` | Aplikasi Android, notifikasi, dan sinkronisasi latar |

## Membangun

Butuh JDK 21 dan Android SDK. Isi `secrets.properties` di folder utama:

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
./gradlew :androidApp:assembleDebug
```

## Merilis

1. Naikkan `version-name` dan `version-code` di `gradle/libs.versions.toml`.
2. Dorong tag yang sama, misalnya `v1.0.1`.

GitHub Actions menguji, menandatangani, dan menerbitkan APK. Secret repo yang dibutuhkan: tujuh nilai di atas, `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, dan `KEY_ALIAS`.

Kunci penandatanganan harus tetap sama. Bila berganti, pembaruan ditolak dan ID perangkat pegawai ikut berubah.

## Lisensi pihak ketiga

Font Plus Jakarta Sans memakai SIL Open Font License (`assets/PlusJakartaSans-OFL.txt`). Peta © kontributor OpenStreetMap.
