# JANAKA Mobile — Desain

Status: disetujui 2026-12-31.

## Tujuan
Aplikasi Android native untuk pegawai, pengganti JANAKA-Tauri. Presensi sulit dicurangi dan datanya langsung cocok dengan laporan JANAKA-Admin. Kontrak data mengikuti `JANAKA-Admin/firestore.rules` dan `src/lib/parity/*`.

## Bukan tujuan
Fitur admin, target iOS (logika bersama disiapkan, tetapi tidak dibangun), push FCM (backend belum mengirimnya).

## Pendekatan
1. **KMP + Compose Multiplatform, Firebase Android SDK di balik interface (dipilih).** Native penuh, cache offline Firestore, logika bisa diuji di JVM.
2. Firebase REST lewat Ktor: benar-benar lintas platform, tetapi cache offline dan sesi harus ditulis sendiri.
3. Android saja tanpa KMP: paling sederhana, tetapi tidak sesuai permintaan.

## Modul
- `core/domain`: model, geo, jadwal, rekap, validasi, interface repository. Kotlin murni.
- `core/data`: Firebase, Cloudinary, antrean, lokasi, identitas perangkat, updater.
- `composeApp`: tema, komponen, layar, ViewModel, kamera, watermark.
- `androidApp`: manifest, Application, Activity, penandatanganan.

## Aturan
- Hari dan jam memakai `Asia/Jakarta` (sama dengan Cloud Functions Admin).
- Jam presensi berasal dari waktu server + `elapsedRealtime`. Tanpa sinkronisasi sejak boot, presensi ditolak.
- Jadwal: roster, hari libur, role jam kerja, shift bawaan.
- Zona presensi = `users.zoneId`; akurasi maksimal 100 m; jarak <= radius.
- Status masuk `CHECKED_IN` atau `LATE`; pulang `COMPLETED` atau `EARLY_LEAVE`.
- Foto selfie dengan satu wajah dan satu kedipan, diberi watermark.
- Ditolak: lokasi palsu, emulator. Root dan debugger dicatat di `deviceIntegrityCodes`, tidak ditolak.
- Satu akun satu HP: `boundDeviceId` diikat saat login pertama. Rules menolak presensi yang ID-nya berbeda.
- Offline: presensi, aktivitas, dan izin masuk antrean lalu dikirim WorkManager.
- Aktivitas menulis `note` (dibaca Admin), bukan `description`.
- Update: GitHub Releases, unduh dalam aplikasi, cocokkan SHA-256 dan tanda tangan, lalu pemasang Android.

## Batas yang diketahui
Rules tidak dapat membuktikan ID perangkat atau koordinat berasal dari aplikasi asli. HP root yang dimodifikasi tetap bisa memalsukan keduanya; tandanya dicatat untuk ditinjau.
