# JANAKA Mobile Implementation Plan

**Goal:** Aplikasi presensi Android native yang cocok dengan JANAKA-Admin.
**Architecture:** `core/domain` murni, `core/data` Android, `composeApp` UI, `androidApp` pembungkus.
**Tech Stack:** Kotlin 2.4, Compose Multiplatform 1.13, Firebase, CameraX, ML Kit, Koin, WorkManager.
**Spec:** `docs/superpowers/specs/2026-12-31-janaka-mobile-design.md`

## Global Constraints
- `applicationId` `com.janaka.presensi`, minSdk 26, compileSdk 37.
- Payload presensi hanya memuat kunci yang diizinkan `validPunchFields`.
- Rahasia tidak masuk git.

## Review Focus
- Jam HP diubah: jam presensi tetap waktu server.
- Shift malam: pulang setelah tengah malam memakai dokumen hari sebelumnya.
- Kirim ulang antrean setelah timeout: tidak menggandakan presensi.
- Akun terikat HP lain: login ditolak, sesi ditutup.
- Akurasi atau radius persis di batas: diterima.

## Tasks
- [ ] 1. Domain: geo, waktu, jadwal, rekap, validasi, versi + tes
- [ ] 2. Rules Admin: pengunci perangkat + tes emulator
- [ ] 3. Data: Firebase, Cloudinary, antrean, lokasi, keamanan, updater
- [ ] 4. UI: tema, navigasi, login, beranda
- [ ] 5. Kamera, liveness, watermark, alur presensi
- [ ] 6. Riwayat, aktivitas, izin, jadwal, rekap, zona, informasi, profil, pengaturan
- [ ] 7. Aplikasi Android, CI, rilis, updater
- [ ] 8. Verifikasi dan penghapusan JANAKA-Tauri
