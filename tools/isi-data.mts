/**
 * Mengisi Firestore dengan instansi percobaan yang lengkap: akun, jadwal, riwayat, pengajuan, dan
 * penilaian, sehingga semua fitur aplikasi dapat dicoba dengan data sungguhan di server.
 *
 * Hanya membuat dokumen yang belum ada. Tidak ada yang ditimpa atau dihapus, kecuali titik lokasi
 * zona percobaan bila `--lokasi` diberikan.
 *
 *   ../JANAKA-Admin/node_modules/.bin/tsx tools/isi-data.mts             hanya menampilkan rencana
 *   ... tools/isi-data.mts --tulis [--lokasi=-7.8651,111.4696]
 *
 * Kredensial dibaca dari `.env` JANAKA-Admin. Kata sandi akun baru dan daftar dokumen yang dibuat
 * disimpan di folder RAHASIA, di luar repo.
 */
import { execFileSync } from 'node:child_process';
import { randomInt } from 'node:crypto';
import { appendFileSync, chmodSync, existsSync, mkdtempSync, readFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';

const ROOT = resolve(import.meta.dirname, '..');
const ADMIN = resolve(ROOT, '../JANAKA-Admin');
const RAHASIA = resolve(ROOT, '../janaka-kunci-rilis');
const require = createRequire(join(ADMIN, 'package.json'));
const { initializeApp, cert } = require('firebase-admin/app');
const { getAuth } = require('firebase-admin/auth');
const { getFirestore, Timestamp } = require('firebase-admin/firestore');

const TULIS = process.argv.includes('--tulis');
const lokasi = process.argv.find((a) => a.startsWith('--lokasi='))?.slice(9).split(',').map(Number);
if (lokasi && !(lokasi.length === 2 && Math.abs(lokasi[0]) <= 90 && Math.abs(lokasi[1]) <= 180)) throw new Error('Tulis --lokasi=lintang,bujur');
if (!existsSync(RAHASIA)) throw new Error(`Folder ${RAHASIA} tidak ada.`);

const env = (file: string) =>
  Object.fromEntries(
    readFileSync(file, 'utf8')
      .split('\n')
      .filter((l) => /^[A-Z_0-9]+=/.test(l))
      .map((l) => [l.slice(0, l.indexOf('=')), l.slice(l.indexOf('=') + 1).trim().replace(/^(['"])(.*)\1$/, '$2')]),
  );
initializeApp({ credential: cert(JSON.parse(env(join(ADMIN, '.env')).FIREBASE_SERVICE_ACCOUNT)) });
const db = getFirestore();
const auth = getAuth();

// ─── Waktu (WIB) ─────────────────────────────────────────────────────────────
const hariKe = (day: string, n: number) => new Date(Date.parse(`${day}T00:00:00Z`) + n * 864e5).toISOString().slice(0, 10);
const HARI_INI = new Date(Date.now() + 7 * 36e5).toISOString().slice(0, 10);
const jam = (day: string, hhmm: string) => new Date(`${day}T${hhmm}:00+07:00`);
const hhmm = (menit: number) => `${String(Math.floor(menit / 60)).padStart(2, '0')}:${String(menit % 60).padStart(2, '0')}`;
const isoHari = (day: string) => new Date(`${day}T00:00:00Z`).getUTCDay() || 7;
/** Angka tetap untuk kunci yang sama, sehingga jalan ulang menghasilkan data yang sama. */
const acak = (kunci: string, n: number) => {
  let h = 2166136261;
  for (const c of kunci) h = Math.imul(h ^ c.charCodeAt(0), 16777619);
  return ((h ^ (h >>> 13)) >>> 0) % n;
};

type Data = Record<string, unknown>;
const rencana = new Map<string, Data>();
const tambah = (col: string, id: string, data: Data, at = new Date()) =>
  rencana.set(`${col}/${id}`, { createdAt: Timestamp.fromDate(at), updatedAt: Timestamp.fromDate(at), ...data });

// ─── Referensi yang sudah ada ────────────────────────────────────────────────
const semua = async (col: string) => (await db.collection(col).get()).docs.map((d: any) => ({ ...d.data(), id: d.id }));
const [jenisIzin, tipe, kelas, kegiatan, libur, users] = await Promise.all(
  ['permission_types', 'reference_master_tipeskpd', 'reference_master_kelas-jabatan', 'reference_master_kegiatan', 'reference_master_hari-libur', 'users'].map(semua),
);
const izin = (pola: RegExp) => jenisIzin.find((t: any) => t.isActive && pola.test(t.name)) ?? jenisIzin.find((t: any) => t.isActive);
const TIPE = tipe.find((t: any) => t.code === 'BADAN').id;
const KELAS = kelas.find((k: any) => k.code === 'KJ08').id;

// ─── Instansi, lokasi, jadwal ────────────────────────────────────────────────
const KODE = 'COBA';
const NAMA = 'Instansi Percobaan';
const ZONA = { id: 'uji-zona', name: 'Kantor Percobaan', address: 'Lokasi percobaan', latitude: lokasi?.[0] ?? -7.8651, longitude: lokasi?.[1] ?? 111.4696, radiusMeters: 2000 };
const SHIFT = { id: 'uji-shift-pagi', name: 'Jam Kerja Percobaan', startTime: '07:30', endTime: '16:00' };
const ROLE = 'uji-role-normal';
const aktif = { isActive: true, aktif: true };
const master = (kode: string, nama: string, more: Data = {}) => ({ kode, code: kode, nama, name: nama, ...aktif, ...more });

tambah('master_instansi', 'uji-instansi', master(KODE, NAMA, { idTipe: TIPE, description: 'Tempat mencoba fitur aplikasi', tampilDashboard: true, tampilTpp: true }));
tambah('master_unor', 'uji-unor-umum', master('COBA.01', 'Bidang Umum', { kodeInstansi: KODE, instansiCode: KODE }));
tambah('master_unor', 'uji-unor-sekretariat', master('COBA.02', 'Sekretariat', { kodeInstansi: KODE, instansiCode: KODE }));
const { id: zonaId, ...zona } = ZONA;
tambah('zones', zonaId, { ...master('ZCOBA', ZONA.name), ...zona, radius: ZONA.radiusMeters });
tambah('instansi_lokasi', 'uji-lokasi', { kodeInstansi: KODE, idLokasi: zonaId, induk: true });
// Tanpa jendela presensi, supaya masuk dan pulang bisa dicoba kapan saja.
const { id: shiftId, ...shift } = SHIFT;
tambah('shifts', shiftId, { ...shift, nama: shift.name, daysOfWeek: [1, 2, 3, 4, 5], lateThresholdMinutes: 5, earlyLeaveThresholdMinutes: 5, weh: '07:30', ...aktif });
tambah('shifts', 'uji-shift-siang', { name: 'Jam Siang Percobaan', nama: 'Jam Siang Percobaan', startTime: '13:00', endTime: '21:00', daysOfWeek: [1, 2, 3, 4, 5], lateThresholdMinutes: 5, earlyLeaveThresholdMinutes: 5, ...aktif });
tambah('reference_absensi_role-jam-kerja', ROLE, master('COBA-5HK', 'Lima Hari Kerja Percobaan', { hari: Object.fromEntries([1, 2, 3, 4, 5].map((n) => [String(n), shiftId])) }));
tambah('reference_absensi_jenis-roster', 'uji-roster-siang', master('COBA-S', 'Jaga Siang', { kodeInstansi: KODE, status: 1, idJamKerja: 'uji-shift-siang' }));
tambah('reference_absensi_jenis-roster', 'uji-roster-libur', master('COBA-L', 'Lepas Jaga', { kodeInstansi: KODE, status: 0, idJamKerja: '' }));
const tahunBaru = `${Number(HARI_INI.slice(0, 4)) + 1}-01-01`;
if (!libur.some((l: any) => l.tanggal === tahunBaru)) tambah('reference_master_hari-libur', `uji-libur-${tahunBaru}`, { tanggal: tahunBaru, nama: 'Tahun Baru Masehi', keterangan: 'Libur nasional' });
const LIBUR = new Set(libur.map((l: any) => l.tanggal));

// ─── TPP ─────────────────────────────────────────────────────────────────────
const jenjang = [{ sampai: 30, persen: 0.5 }, { sampai: 60, persen: 1 }, { sampai: 90, persen: 1.25 }, { sampai: null, persen: 1.5 }];
tambah('setting_aplikasi', 'uji-setting', {
  tmtBerlaku: '2026-01-01',
  intervalTrackingMenit: 120,
  tarif: { telat: jenjang, pulangCepat: jenjang, tanpaPulang: 1.5, alpa: 3, izin: { SAKIT: 0.5, KELUARGA: 1, CUTI: 0, LUAR_DAERAH: 0, DALAM_DAERAH: 0, DIKLAT: 0 }, iwp: 1, bpjs: 4 },
});
tambah('master_tpp', 'uji-tpp', { idJabatan: 'ANALIS', idKelasJabatan: KELAS, idTipe: TIPE, tukin: 2_500_000, kehadiran: 1_500_000 });
tambah('reference_master_pajaktpp', 'uji-pajak', master('PPH5', 'PPh 21 - 5%', { persen: 5 }));
tambah('master_pajak_tpp', 'uji-pajak-3b', { kodeGolonganAkhir: 'III/b', idPajak: 'uji-pajak', tahunAwal: 2025, tahunAkhir: null, tanggal: '2025-01-01' });
tambah('master_cuti_tpp', 'uji-cuti', { nama: izin(/cuti tahunan/i).name, skor: 0 });
['Memeriksa berkas kepegawaian', 'Menyusun laporan kehadiran', 'Melayani konsultasi pegawai', 'Memperbarui data kepegawaian'].forEach((t, i) =>
  tambah('reference_system_setting-tupoksi', `uji-tupoksi-${i + 1}`, { kodeInstansi: KODE, kodeUnor: '', tupoksi: t, nama: t, name: t, ...aktif }),
);
tambah('posting_kunci', `${KODE}_2026-10`, { kodeInstansi: KODE, period: '2026-10', locked: true });

// ─── Info ────────────────────────────────────────────────────────────────────
const info = (id: string, jenis: string, judul: string, isi: string, more: Data = {}) =>
  tambah('panduan', id, { jenis, judul, isi, status: 'TERBIT', tujuan: 'TERTENTU', instansi: [KODE], prioritas: 'NORMAL', sematkan: false, tautan: [], lampiran: [], mulaiTayang: '', selesaiTayang: '', ...more });
info('uji-info-apel', 'PENGUMUMAN', 'Apel pagi hari Senin', '<p>Apel dimulai pukul <b>07.15</b> di halaman kantor.</p><ul><li>Presensi masuk sebelum apel</li><li>Bawa kartu pegawai</li></ul>', { prioritas: 'PENTING', sematkan: true });
info('uji-info-libur', 'PENGUMUMAN', 'Libur Tahun Baru', '<p>Kantor libur pada 1 Januari. Presensi dibuka lagi pada hari kerja berikutnya.</p>');
info('uji-panduan-presensi', 'PANDUAN', 'Cara presensi', '<ol><li>Buka tombol presensi di Beranda.</li><li>Tunggu lokasi terbaca di dalam area kantor.</li><li>Hadapkan wajah ke kamera, lalu <b>kedipkan mata</b>.</li></ol>');
info('uji-panduan-izin', 'PANDUAN', 'Cara mengajukan izin', '<p>Buka menu <b>Izin</b>, pilih jenis dan tanggal, lalu kirim. Lampiran foto atau PDF diperlukan untuk jenis tertentu.</p>');
tambah('ucapan', 'uji-ucapan', { teks: 'Selamat bekerja, tetap semangat melayani.', name: 'Selamat bekerja', isActive: true });

// ─── Akun ────────────────────────────────────────────────────────────────────
interface Orang { username: string; nama: string; nip: string; role: string; jabatan: string; unor: [string, string]; uid: string; baru: boolean }
const UMUM: [string, string] = ['COBA.01', 'Bidang Umum'];
const SEKRETARIAT: [string, string] = ['COBA.02', 'Sekretariat'];
const orang: Orang[] = (
  [
    ['pegawai', 'Bima Percobaan', '990000000000000001', 'PEGAWAI', 'Analis Kepegawaian', UMUM],
    ['adminopd', 'Sekar Percobaan', '990000000000000002', 'ADMIN_OPD', 'Kepala Subbagian Kepegawaian', SEKRETARIAT],
    ['pegawai2', 'Raka Percobaan', '990000000000000003', 'PEGAWAI', 'Pranata Komputer', UMUM],
    ['pegawai3', 'Laras Percobaan', '990000000000000004', 'PEGAWAI', 'Pengadministrasi Umum', SEKRETARIAT],
    ['pegawai4', 'Dimas Percobaan', '990000000000000005', 'PEGAWAI', 'Petugas Jaga', UMUM],
  ] as const
).map(([username, nama, nip, role, jabatan, unor]) => ({ username, nama, nip, role, jabatan, unor: unor as [string, string], uid: '', baru: false }));

const sandi = () => Array.from({ length: 3 }, () => Array.from({ length: 4 }, () => 'abcdefghjkmnpqrstuvwxyz23456789'[randomInt(31)]).join('')).join('-');
const berkasAkun = join(RAHASIA, 'akun-percobaan.txt');
for (const o of orang) {
  const email = `${o.username}@janaka.id`;
  const ada = await auth.getUserByEmail(email).catch(() => null);
  if (ada) {
    const profil = users.find((u: any) => u.id === ada.uid);
    if (profil && profil.kodeInstansi !== KODE) throw new Error(`Akun ${o.username} sudah dipakai di luar data percobaan.`);
    o.uid = ada.uid;
  } else if (TULIS) {
    const password = sandi();
    // Dicatat lebih dulu: kata sandi yang tidak tersimpan tidak dapat dibaca lagi dari server.
    appendFileSync(berkasAkun, `${o.role.padEnd(10)} username: ${o.username.padEnd(10)} kata sandi: ${password}\n`, { mode: 0o600 });
    chmodSync(berkasAkun, 0o600);
    o.uid = (await auth.createUser({ email, password, displayName: o.nama, emailVerified: true })).uid;
    o.baru = true;
  } else o.uid = `baru-${o.username}`;
  tambah('users', o.uid, {
    uid: o.uid, email, username: o.username, displayName: o.nama, employeeNumber: o.nip, role: o.role,
    jenisUser: 'WEB, ANDROID', isActive: true, jabatan: o.jabatan, unitKerja: o.unor[1], kodeUnor: o.unor[0],
    kodeInstansi: KODE, instansiId: 'uji-instansi', instansiName: NAMA, idJabatan: 'ANALIS', idKelasJabatan: KELAS,
    kodeGolonganAkhir: 'III/b', golonganId: 'gol-iiib', golonganName: 'III/b', statusPegawaiId: 'sp-pns', statusPegawaiName: 'PNS',
    zoneId: zonaId, shiftId, idRoleJamKerja: ROLE, noHp: '080000000000',
    accessiblePages: ['dashboard', 'attendance', 'activities', 'permissions', 'reports', 'profile'],
  });
}

// ─── Foto contoh ─────────────────────────────────────────────────────────────
async function foto(nama: string, tulisan: string, warna: string): Promise<string> {
  if (!TULIS) return 'https://res.cloudinary.com/contoh/image/upload/contoh.jpg';
  const env2 = env(join(ROOT, '.env'));
  const berkas = join(mkdtempSync(join(tmpdir(), 'janaka-')), `${nama}.jpg`);
  execFileSync('magick', ['-size', '720x960', `gradient:${warna}`, '-gravity', 'center', '-fill', 'white', '-pointsize', '52', '-annotate', '0', tulisan, '-quality', '85', berkas]);
  const form = new FormData();
  form.append('file', new Blob([readFileSync(berkas)], { type: 'image/jpeg' }), `${nama}.jpg`);
  form.append('upload_preset', env2.CLOUDINARY_UPLOAD_PRESET);
  form.append('folder', 'janaka_uji');
  const res = await fetch(`https://api.cloudinary.com/v1_1/${env2.CLOUDINARY_CLOUD_NAME}/image/upload`, { method: 'POST', body: form });
  const isi: any = await res.json();
  if (!res.ok) throw new Error(`Cloudinary: ${isi?.error?.message}`);
  return isi.secure_url;
}

// Jalan ulang memakai foto yang sudah ada.
const lama = (await db.collection('attendance').doc(`${orang[0].uid}_2026-12-30`).get()).data();
const lamaLog = (await db.collection('activity_logs').doc(`uji-${orang[0].username}-2026-12-30-1`).get()).data();
const [FOTO_MASUK, FOTO_PULANG, FOTO_KERJA] = lama && lamaLog
  ? [lama.checkInPhotoUrl, lama.checkOutPhotoUrl, lamaLog.photoUrl]
  : await Promise.all([
      foto('masuk', 'Foto contoh\nPresensi masuk', '#1d4ed8-#0f766e'),
      foto('pulang', 'Foto contoh\nPresensi pulang', '#b45309-#7c2d12'),
      foto('kegiatan', 'Foto contoh\nKegiatan kerja', '#4338ca-#1e293b'),
    ]);

// ─── Riwayat harian ──────────────────────────────────────────────────────────
const [bima, sekar, raka, laras, dimas] = orang;
const milik = (o: Orang) => ({ userId: o.uid, userName: o.nama, employeeNumber: o.nip });
const absenKhusus = new Set<string>();
const kosongkan = (o: Orang, ...hari: string[]) => hari.forEach((h) => absenKhusus.add(`${o.uid}_${h}`));

const ajukan = (o: Orang, id: string, t: any, mulai: string, selesai: string, alasan: string, status: string, dibuat: string) => {
  const hari = Math.round((Date.parse(selesai) - Date.parse(mulai)) / 864e5) + 1;
  tambah('permissions', `uji-izin-${id}`, {
    ...milik(o), permissionTypeId: t.id, permissionTypeName: t.name, startDate: mulai, endDate: selesai, dayCount: hari, reason: alasan,
    attachmentUrl: t.requiresAttachment ? FOTO_KERJA : null, status,
    ...(status === 'PENDING' ? {} : { reviewedBy: sekar.nama, reviewedAt: jam(dibuat, '14:00').toISOString() }),
  }, jam(dibuat, '10:00'));
  if (status === 'APPROVED') for (let i = 0; i < hari; i++) kosongkan(o, hariKe(mulai, i));
};
const [CUTI, SAKIT, DINAS, KHUSUS] = [izin(/cuti tahunan/i), izin(/sakit/i), izin(/dinas/i), izin(/khusus/i)];
ajukan(bima, 'bima-1', CUTI, '2026-08-20', '2026-08-21', 'Acara keluarga di luar kota', 'APPROVED', '2026-08-12');
ajukan(bima, 'bima-2', SAKIT, '2026-11-12', '2026-11-12', 'Demam, surat dokter terlampir', 'APPROVED', '2026-11-12');
ajukan(bima, 'bima-3', DINAS, '2026-12-09', '2026-12-10', 'Koordinasi data kepegawaian tingkat provinsi', 'APPROVED', '2026-12-07');
ajukan(bima, 'bima-4', KHUSUS, '2026-12-17', '2026-12-17', 'Mengurus dokumen kependudukan', 'REJECTED', '2026-12-15');
ajukan(bima, 'bima-5', CUTI, '2027-01-07', '2027-01-08', 'Keperluan keluarga', 'PENDING', '2026-12-30');
ajukan(raka, 'raka-1', CUTI, '2027-01-11', '2027-01-13', 'Cuti tahunan bersama keluarga', 'PENDING', '2026-12-30');
ajukan(laras, 'laras-1', SAKIT, HARI_INI, HARI_INI, 'Berobat ke puskesmas', 'APPROVED', HARI_INI);
ajukan(laras, 'laras-2', KHUSUS, '2027-01-05', '2027-01-05', 'Mengantar orang tua berobat', 'PENDING', '2026-12-29');

const kendala = (o: Orang, id: string, tanggal: string, dispensasi: number, keterangan: string) => {
  tambah('dispensasi_presensi', `uji-dispensasi-${id}`, { ...milik(o), tanggal, jam: '', dispensasi, keterangan, lampiran: '', status: 'APPROVED' }, jam(tanggal, '09:00'));
  kosongkan(o, tanggal);
};
kendala(bima, 'bima', '2026-12-03', 1, 'Tidak ada sinyal di lokasi tugas');
kendala(raka, 'raka', '2026-12-15', 5, 'Pemeliharaan server');
const hadirKegiatan = (o: Orang, tanggal: string, k: any) => {
  tambah('kehadiran_kegiatan', `uji-kegiatan-${o.username}`, { ...milik(o), tanggal, jam: '08:00', idKegiatan: k.id, namaKegiatan: k.nama ?? k.name, keterangan: '', lampiran: '', status: 'APPROVED', reviewedBy: sekar.nama }, jam(tanggal, '08:00'));
  kosongkan(o, tanggal);
};
hadirKegiatan(bima, '2026-12-18', kegiatan[0]);
hadirKegiatan(raka, '2026-12-18', kegiatan[0]);
// Satu hari tanpa keterangan, supaya potongan TPP terlihat.
kosongkan(bima, '2026-11-24');

for (const bulan of ['2026-12', '2027-01']) {
  const hari: Record<string, string> = {};
  for (let d = `${bulan}-01`; d.startsWith(bulan); d = hariKe(d, 1)) hari[d.slice(8)] = Number(d.slice(8)) % 4 === 0 ? 'uji-roster-libur' : 'uji-roster-siang';
  tambah('roster', `${dimas.uid}_${bulan}`, { ...milik(dimas), bulan, hari });
}

const titik = (kunci: string) => ({ lat: ZONA.latitude + (acak(`${kunci}a`, 20) - 10) / 1e5, lng: ZONA.longitude + (acak(`${kunci}b`, 20) - 10) / 1e5 });
const jarak = (t: { lat: number; lng: number }) => Math.round(Math.hypot((t.lat - ZONA.latitude) * 111_320, (t.lng - ZONA.longitude) * 110_300));
function hadir(o: Orang, day: string, mulai: number, selesai: number, namaShift: string, idShift: string) {
  const k = `${o.username}${day}`;
  const telat = acak(`${k}t`, 9) === 0;
  const cepat = acak(`${k}c`, 19) === 0;
  const masuk = telat ? mulai + 8 + acak(k, 35) : mulai - 3 - acak(k, 25);
  const pulang = cepat ? selesai - 20 - acak(k, 30) : selesai + 1 + acak(`${k}p`, 30);
  const sudahPulang = day < HARI_INI || jam(day, hhmm(pulang)).getTime() < Date.now();
  if (jam(day, hhmm(masuk)).getTime() > Date.now()) return;
  const a = titik(`${k}m`);
  const b = titik(`${k}k`);
  tambah('attendance', `${o.uid}_${day}`, {
    ...milik(o), recordDate: day, zoneId: zonaId, zoneName: ZONA.name, shiftId: idShift, shiftName: namaShift,
    checkInTime: hhmm(masuk), checkInAt: jam(day, hhmm(masuk)).toISOString(), checkInPhotoUrl: FOTO_MASUK, checkInAddress: ZONA.address,
    checkInLat: a.lat, checkInLng: a.lng, checkInDistanceMeters: jarak(a), checkInZoneRadiusMeters: ZONA.radiusMeters, checkInAccuracyMeters: 5 + acak(k, 12),
    checkInDeviceId: 'data-percobaan', livenessVerified: true, deviceIntegrityFlagged: false,
    ...(sudahPulang
      ? {
          checkOutTime: hhmm(pulang), checkOutAt: jam(day, hhmm(pulang)).toISOString(), checkOutPhotoUrl: FOTO_PULANG, checkOutAddress: ZONA.address,
          checkOutLat: b.lat, checkOutLng: b.lng, checkOutDistanceMeters: jarak(b), checkOutZoneRadiusMeters: ZONA.radiusMeters,
          checkOutAccuracyMeters: 5 + acak(`${k}q`, 12), checkOutDeviceId: 'data-percobaan', checkOutLivenessVerified: true,
          status: cepat ? 'EARLY_LEAVE' : 'COMPLETED',
        }
      : { status: telat ? 'LATE' : 'CHECKED_IN' }),
  }, jam(day, hhmm(masuk)));
}
const menit = (t: string) => Number(t.slice(0, 2)) * 60 + Number(t.slice(3));
const LAPORAN = ['Memeriksa berkas usulan kenaikan pangkat', 'Menyusun rekap kehadiran bulanan', 'Melayani konsultasi pegawai', 'Memperbarui data riwayat jabatan'];
const mulaiKerja = '2026-12-17';
for (const o of orang) {
  // Riwayat satu tahun untuk akun utama; peta tahunan dan statistiknya jadi terisi.
  for (let day = o === bima ? '2026-01-02' : '2026-11-02'; day <= HARI_INI; day = hariKe(day, 1)) {
    // Hari ini dikosongkan pada dua akun login, supaya presensinya bisa dicoba.
    if (absenKhusus.has(`${o.uid}_${day}`) || (day === HARI_INI && (o === bima || o === sekar))) continue;
    if (o === dimas && day >= '2026-12-01') {
      if (Number(day.slice(8)) % 4 !== 0) hadir(o, day, 13 * 60, 21 * 60, 'Jam Siang Percobaan', 'uji-shift-siang');
      continue;
    }
    if (isoHari(day) > 5 || LIBUR.has(day)) continue;
    hadir(o, day, menit(SHIFT.startTime), menit(SHIFT.endTime), SHIFT.name, shiftId);
    if (day < mulaiKerja || day === HARI_INI || o === dimas) continue;
    [1, 2].forEach((n) => {
      const id = `uji-${o.username}-${day}-${n}`;
      const at = jam(day, n === 1 ? '10:00' : '14:00');
      const t = titik(id);
      tambah('activity_logs', id, {
        id, ...milik(o), actorUid: o.uid, attendanceId: `${o.uid}_${day}`, recordDate: day, activityAt: at.toISOString(), activityTime: n === 1 ? '10:00' : '14:00',
        note: LAPORAN[acak(id, 4)], photoUrl: FOTO_KERJA, address: ZONA.address, lat: t.lat, lng: t.lng, accuracyMeters: 8, sequence: n,
      }, at);
      if (day < '2026-12-28') tambah('verifikasi_aktivitas', id, { userId: o.uid, recordDate: day, status: acak(id, 11) === 0 ? 'REJECTED' : 'APPROVED', reviewedBy: sekar.nama, reviewedAt: jam(day, '15:30').toISOString() }, jam(day, '15:30'));
    });
    const status = day < '2026-12-28' ? (acak(day + o.nip, 12) === 0 ? 'REJECTED' : 'APPROVED') : 'PENDING';
    ([['Tupoksi', '08:00', '12:00'], ['Penunjang', '13:00', '15:30']] as const).forEach(([jenis, dari, sampai], n) =>
      tambah('tukin', `uji-tugas-${o.username}-${day}-${n + 1}`, {
        ...milik(o), tanggal: day, jenis, tugas: LAPORAN[acak(`${day}${o.nip}${n}`, 4)], keterangan: 'Selesai sesuai rencana', noSurat: '',
        tglMulai: `${day}T${dari}`, tglSelesai: `${day}T${sampai}`, lampiran: '', status,
        ...(status === 'PENDING' ? {} : { reviewedBy: sekar.nama, reviewedAt: jam(day, '16:00').toISOString() }),
      }, jam(day, '15:45')),
    );
  }
  tambah('skor_skp', o.uid, { userId: o.uid, skor: { 2026: 90, 2027: 90 } });
  tambah('pegawai_unit_kerja_histori', `uji-unit-${o.username}`, { idPegawai: o.uid, tglMulai: '2024-01-02', kodeUnor: o.unor[0], idLokasi: zonaId, noSk: '800/001/2024', keterangan: 'Penempatan' });
  tambah('pegawai_role_jam_kerja_histori', `uji-jam-${o.username}`, { idPegawai: o.uid, tglMulai: '2024-01-02', idRoleJamKerja: ROLE, keterangan: '' });
}
tambah('skor_hukuman', `${bima.uid}_2026`, { userId: bima.uid, tahun: 2026, skor: { '09': 2 } });
tambah('pegawai_plt_histori', 'uji-plt-bima', { idPegawai: bima.uid, tglMulai: '2025-03-01', tglSelesai: '2025-06-30', kodeUnor: 'COBA.02', idLokasi: null, aktif: false, noSk: '800/045/2025', keterangan: 'Pelaksana tugas' });
tambah('pegawai_foto', raka.uid, { userId: raka.uid, url: FOTO_KERJA, status: 'PENDING' });

// ─── Tulis ───────────────────────────────────────────────────────────────────
const refs = [...rencana.keys()].map((p) => db.doc(p));
const ada = new Set<string>();
for (let i = 0; i < refs.length; i += 300) (await db.getAll(...refs.slice(i, i + 300), { fieldMask: [] })).forEach((d: any) => d.exists && ada.add(d.ref.path));
const baru = [...rencana].filter(([p]) => !ada.has(p));
const hitung: Record<string, number> = {};
baru.forEach(([p]) => (hitung[p.split('/')[0]] = (hitung[p.split('/')[0]] ?? 0) + 1));
console.log(TULIS ? 'Ditulis' : 'Rencana (belum ada yang ditulis)', baru.length, 'dokumen baru,', ada.size, 'sudah ada');
console.table(hitung);

// Akun admin yang sudah dipakai masuk belum punya lokasi dan jam kerja, jadi belum bisa presensi.
const lengkapi = users.filter((u: any) => ['ADMIN', 'SUPER_ADMIN'].includes(u.role) && /@janaka\.id$/.test(u.email ?? '') && u.kodeInstansi !== KODE && (!u.zoneId || !u.shiftId));
console.log('Akun admin yang dilengkapi zona dan shift:', lengkapi.length);

if (TULIS) {
  const berkas = join(RAHASIA, 'data-percobaan-dibuat.txt');
  for (let i = 0; i < baru.length; i += 400) {
    const potong = baru.slice(i, i + 400);
    const batch = db.batch();
    // `create` gagal bila dokumennya muncul di antara pemeriksaan dan penulisan.
    potong.forEach(([p, data]) => batch.create(db.doc(p), data));
    await batch.commit();
    appendFileSync(berkas, potong.map(([p]) => p).join('\n') + '\n', { mode: 0o600 });
  }
  for (const u of lengkapi) {
    const isi = { ...(u.zoneId ? {} : { zoneId: zonaId }), ...(u.shiftId ? {} : { shiftId }) };
    await db.doc(`users/${u.id}`).update({ ...isi, updatedAt: Timestamp.now() });
    appendFileSync(berkas, `# users/${u.id}: ditambah ${Object.keys(isi).join(', ')}\n`);
  }
  if (lokasi && ada.has(`zones/${zonaId}`)) {
    await db.doc(`zones/${zonaId}`).update({ latitude: ZONA.latitude, longitude: ZONA.longitude, updatedAt: Timestamp.now() });
    console.log('Titik Kantor Percobaan dipindahkan.');
  }
  console.log('Akun:', berkasAkun);
}
