/**
 * Membuat data acuan untuk AdminParityTest dari rumus asli JANAKA-Admin.
 * Jalankan ulang setiap `hitung.ts` berubah:
 *   cd ../JANAKA-Admin && TZ=Asia/Jakarta npx tsx ../JANAKA-Mobile/tools/acuan-admin.mts
 */
import { writeFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { pathToFileURL } from 'node:url';

if (process.env.TZ !== 'Asia/Jakarta') throw new Error('Jalankan dengan TZ=Asia/Jakarta');
const h: any = await import(pathToFileURL(resolve('src/lib/parity/hitung.ts')).href);

// Acak yang selalu sama, supaya berkas acuan hanya berubah bila rumusnya berubah.
let seed = 20261231;
const rnd = () => ((seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0) / 2 ** 32);
const int = (a: number, b: number) => a + Math.floor(rnd() * (b - a + 1));
const pick = <T>(l: T[]): T => l[int(0, l.length - 1)];
const p2 = (n: number) => String(n).padStart(2, '0');
const clock = (m: number) => `${p2(Math.floor((((m % 1440) + 1440) % 1440) / 60))}:${p2((((m % 1440) + 1440) % 1440) % 60)}`;
const minutes = (s: string) => +s.slice(0, 2) * 60 + +s.slice(3);

const SHIFTS: any[] = [
  { id: 'pagi', name: 'Pagi', startTime: '07:30', endTime: '16:00', daysOfWeek: [1, 2, 3, 4, 5], lateThresholdMinutes: 5, earlyLeaveThresholdMinutes: 5, weh: '7:30' },
  { id: 'jumat', name: 'Jumat', startTime: '07:30', endTime: '14:30', daysOfWeek: [5], lateThresholdMinutes: 0, earlyLeaveThresholdMinutes: 10, weh: '6,5' },
  { id: 'malam', name: 'Malam', startTime: '21:00', endTime: '06:00', daysOfWeek: [1, 2, 3, 4, 5, 6, 7], lateThresholdMinutes: 15, earlyLeaveThresholdMinutes: 0, pulangHariBerikutnya: true, weh: '' },
];
const JENIS = [
  { id: 'j1', nama: 'Cuti tahunan' }, { id: 'j2', nama: 'Izin sakit' }, { id: 'j3', nama: 'Dinas luar daerah' },
  { id: 'j4', nama: 'Bimtek' }, { id: 'j5', nama: 'Keperluan keluarga' }, { id: 'j6', nama: 'Tugas khusus', kategori: 'DALAM_DAERAH' },
];

const cases = Array.from({ length: 60 }, (_, n) => {
  const y = 2026, m = int(1, 12), month = `${y}-${p2(m)}`;
  const last = new Date(y, m, 0).getDate();
  const day = (d: number) => `${month}-${p2(d)}`;
  const mode = pick(['shift', 'role', 'roster']);
  const role = mode === 'role' ? { 1: 'pagi', 2: 'pagi', 3: 'pagi', 4: 'pagi', 5: 'jumat', 6: 'malam' } : null;
  const roster: Record<string, string> = {};
  if (mode === 'roster') for (let d = 1; d <= last; d++) if (rnd() < 0.8) roster[p2(d)] = pick(['kerja', 'malam', 'libur']);
  const jenisRoster = { kerja: { nama: 'Kerja', status: 1, idJamKerja: 'pagi' }, malam: { nama: 'Malam', status: 1, idJamKerja: 'malam' }, libur: { nama: 'Lepas', status: 0, idJamKerja: '' } };
  const holidays: Record<string, string> = {};
  for (let i = 0; i < int(0, 2); i++) holidays[day(int(1, last))] = 'Libur nasional';
  const person: any = { id: 'u', shiftId: pick(['pagi', 'malam']), idRoleJamKerja: role ? 'r' : '' };
  const kini = new Date(y, m - 1, int(1, last + 6), int(0, 23), int(0, 59));

  const izin: any[] = Array.from({ length: int(0, 2) }, () => {
    const a = int(1, last), t = pick(JENIS);
    return { permissionTypeId: t.id, permissionTypeName: t.nama, startDate: day(a), endDate: day(Math.min(last, a + int(0, 3))) };
  });
  const kendala = new Map<string, any>(), kegiatan = new Map<string, any>();
  if (rnd() < 0.6) kendala.set(day(int(1, last)), { dispensasi: 'Server gangguan' });
  if (rnd() < 0.6) kegiatan.set(day(int(1, last)), { kegiatan: 'Upacara' });
  if (rnd() < 0.2) { const d = day(int(1, last)); kendala.set(d, { dispensasi: 'Server gangguan' }); kegiatan.set(d, { kegiatan: 'Upacara' }); }

  const d: any = {
    shifts: new Map(SHIFTS.map((s) => [s.id, s])), roleJam: new Map(role ? [['r', { hari: role }]] : []), jenisRoster: new Map(Object.entries(jenisRoster)),
    roster: new Map([[`u_${month}`, { hari: roster }]]), libur: new Map(Object.entries(holidays)), presensi: new Map(), izin: new Map([['u', izin]]),
    jenisIzin: new Map(JENIS.map((j) => [j.id, j])), kendala: new Map([...kendala].map(([k, v]) => [`u_${k}`, v])), kegiatan: new Map([...kegiatan].map(([k, v]) => [`u_${k}`, v])), aktivitas: new Map(), kini,
  };
  const rows: Record<string, { in: string; out: string }> = {};
  for (let i = 1; i <= last; i++) {
    const s = h.jadwal(person, day(i), d).shift;
    if (!s || rnd() < 0.12) continue;
    rows[day(i)] = { in: clock(minutes(s.startTime) + int(-40, 50)), out: rnd() < 0.1 ? '' : clock(minutes(s.endTime) + int(-60, 60)) };
    d.presensi.set(`u_${day(i)}`, { checkInTime: rows[day(i)].in, checkOutTime: rows[day(i)].out });
  }
  const tasks = Array.from({ length: int(5, 30) }, () => {
    const a = int(1, last), b = rnd() < 0.15 ? Math.min(last, a + int(1, 3)) : a, from = int(360, 1000);
    return { tugas: pick(['Berkas', 'Laporan', 'Rapat']), tglMulai: `${day(a)}T${clock(from)}`, tglSelesai: `${day(b)}T${clock(Math.min(1439, from + int(-20, 300)))}` };
  });
  const { tarif } = h.bacaTarif({
    telat: [{ sampai: 30, persen: 0.5 }, { sampai: 60, persen: 1 }, { persen: 1.5 }], pulangCepat: [{ sampai: 30, persen: 0.5 }, { persen: 1.25 }],
    tanpaPulang: 1.5, alpa: 3, izin: { SAKIT: 1, KELUARGA: 2, CUTI: 2.5, DIKLAT: 0.5 }, iwp: pick([undefined, 0, 1]), bpjs: pick([undefined, 4]),
  });
  const cuti = rnd() < 0.5 ? { 'cuti tahunan': 0.75 } : {};
  const skp = pick([0, 75, 90, 100]), hukuman = pick([0, 0, 10, 25]), pajak = pick([0, 5, 15]);
  const besaran = { bk: int(1_000_000, 6_000_000), pk: int(1_000_000, 4_000_000) };

  const r = h.rekap(person, day(1), day(last), d);
  const dis = h.disiplin(r, tarif, skp, hukuman, new Map(Object.entries(cuti)));
  const pro = h.produktivitas(r, tasks);
  const total = h.persenTotal(dis.jumlah, pro.persen);
  const tpp = h.hitungTpp(besaran, total, pajak, tarif);
  return {
    id: n, month, now: +kini, shiftId: person.shiftId, role, roster, holidays, rows, izin,
    exemptions: [...[...kegiatan.keys()].map((k) => [k, 'KEGIATAN']), ...[...kendala.keys()].map((k) => [k, 'KENDALA'])],
    tasks, tarif, cuti, skp, hukuman, pajak, besaran,
    expect: {
      days: r.hari.map((x: any) => `${x.status} ${x.telat} ${x.cepat} ${x.tanpaPulang ? 1 : 0}`),
      minutes: pro.hari.map((x: any) => `${x.menit}/${x.weh}`),
      discipline: [dis.telat, dis.cepat, dis.izin, dis.alpa, dis.cuti, dis.kehadiran, dis.skpPersen, dis.jumlah],
      productivity: pro.persen, total, tpp: [tpp.bk, tpp.pk, tpp.pajak, tpp.iwp, tpp.bpjs, tpp.diterima],
    },
  };
});
const out = new URL('../core/domain/src/jvmTest/resources/acuan-admin.json', import.meta.url);
writeFileSync(out, JSON.stringify({ shifts: SHIFTS, categories: Object.fromEntries(JENIS.filter((j: any) => j.kategori).map((j: any) => [j.id, j.kategori])), cases }));
console.log(`${cases.length} kasus ditulis`);
