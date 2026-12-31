package com.janaka.presensi.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant

class DomainTest {
    private fun at(iso: String) =
        LocalDateTime.parse(iso).toInstant(Clock.ZONE).toEpochMilliseconds()

    private val pagi = Shift("pagi", "Pagi", "07:30", "16:00", lateThresholdMinutes = 10)
    private val malam = Shift("malam", "Malam", "22:00", "06:00", daysOfWeek = (1..7).toList())
    private val data =
        ScheduleData(shifts = mapOf("pagi" to pagi, "malam" to malam), defaultShiftId = "pagi")
    private val dataMalam = data.copy(defaultShiftId = "malam")
    private val zone =
        Zone("z", "Kantor", latitude = -7.871, longitude = 111.462, radiusMeters = 100)

    private fun att(day: String, masuk: String, pulang: String = "") =
        Attendance("u_$day", day, masuk, pulang)

    // 2026-12-30 adalah Rabu.

    @Test
    fun hariMengikutiWaktuJakarta() {
        assertEquals(
            "2026-12-31",
            Clock.dayKey(kotlin.time.Instant.parse("2026-12-30T17:30:00Z").toEpochMilliseconds()),
        )
        assertEquals("Rabu, 30 Desember 2026", Clock.longDate("2026-12-30"))
        assertEquals(29, Clock.monthDays("2028-02").size)
        assertEquals("2027-01", Clock.shiftMonth("2026-12", 1))
    }

    @Test
    fun jarakDanKoordinat() {
        assertEquals(111_195.0, Geo.distanceMeters(0.0, 0.0, 1.0, 0.0), 1.0)
        assertEquals("-7.871000", Geo.formatCoord(-7.871))
        assertEquals("0.000001", Geo.formatCoord(0.000001))
        assertEquals("1,5 km", Geo.formatDistance(1500.0))
        assertEquals(-7.871, Geo.latOf(Geo.tileY(-7.871, 17), 17), 1e-9)
        assertEquals(111.462, Geo.lngOf(Geo.tileX(111.462, 17), 17), 1e-9)
    }

    @Test
    fun urutanJadwalSamaDenganAdmin() {
        val libur = RosterType("L", "Lepas piket", libur = true)
        val piket = RosterType("P", "Piket", idJamKerja = "malam")
        val d =
            data.copy(
                rosterTypes = mapOf("L" to libur, "P" to piket),
                roster = mapOf("2026-12-30" to "L", "2026-12-25" to "P"),
                holidays = mapOf("2026-12-25" to "Natal", "2026-12-24" to "Cuti bersama"),
            )
        assertEquals("Lepas piket", Schedule.of("2026-12-30", d).note)
        assertEquals("malam", Schedule.of("2026-12-25", d).shift?.id)
        assertEquals("Cuti bersama", Schedule.of("2026-12-24", d).note)
        assertEquals("pagi", Schedule.of("2026-12-29", d).shift?.id)
        assertNull(Schedule.of("2026-12-27", d).shift)
        val role = d.copy(roleDays = mapOf(7 to "malam"))
        assertEquals("malam", Schedule.of("2026-12-27", role).shift?.id)
        assertEquals("Bukan hari kerja", Schedule.of("2026-12-29", role).note)
        assertEquals("Jadwal belum diatur", Schedule.of("2026-12-29", ScheduleData()).note)
    }

    @Test
    fun toleransiTerlambatDanPulangCepat() {
        assertEquals("CHECKED_IN", PunchRules.checkInStatus(pagi, 7 * 60 + 40))
        assertEquals("LATE", PunchRules.checkInStatus(pagi, 7 * 60 + 41))
        assertEquals(
            "EARLY_LEAVE",
            PunchRules.checkOutStatus(pagi, "2026-12-30", at("2026-12-30T15:59")),
        )
        assertEquals(
            "COMPLETED",
            PunchRules.checkOutStatus(pagi, "2026-12-30", at("2026-12-30T16:00")),
        )
        assertEquals(
            "COMPLETED",
            PunchRules.checkOutStatus(malam, "2026-12-30", at("2026-12-31T06:05")),
        )
        assertEquals(
            "EARLY_LEAVE",
            PunchRules.checkOutStatus(malam, "2026-12-30", at("2026-12-31T05:00")),
        )
    }

    @Test
    fun shiftMalamPulangPadaDokumenHariSebelumnya() {
        val rows = mapOf("2026-12-30" to att("2026-12-30", "21:55"))
        val pulang = PunchRules.state(at("2026-12-31T06:10"), dataMalam, rows::get)
        assertEquals("2026-12-30", assertIs<PunchState.CanCheckOut>(pulang).recordDate)
        assertIs<PunchState.CanCheckIn>(
            PunchRules.state(at("2026-12-31T21:50"), dataMalam, rows::get)
        )
        // Lupa presensi pulang pada shift pagi tidak menghalangi hari berikutnya.
        assertIs<PunchState.CanCheckIn>(PunchRules.state(at("2026-12-31T07:00"), data, rows::get))
    }

    @Test
    fun jendelaScanDariAdmin() {
        val s =
            pagi.copy(
                checkInOpensBefore = 60,
                checkInClosesAfter = 120,
                checkOutOpensBefore = 0,
                checkOutClosesAfter = 180,
            )
        fun check(mode: PunchMode, now: String, shift: Shift? = s) =
            PunchRules.checkWindow(mode, "2026-12-30", shift, at(now))
        assertEquals(
            "06:30",
            assertIs<PunchProblem.TooEarly>(check(PunchMode.IN, "2026-12-30T06:29")).opens,
        )
        assertNull(check(PunchMode.IN, "2026-12-30T06:30"))
        assertNull(check(PunchMode.IN, "2026-12-30T09:30"))
        assertIs<PunchProblem.TooLate>(check(PunchMode.IN, "2026-12-30T09:31"))
        assertIs<PunchProblem.TooEarly>(check(PunchMode.OUT, "2026-12-30T15:59"))
        assertNull(check(PunchMode.IN, "2026-12-30T03:00", null))
        assertNull(check(PunchMode.IN, "2026-12-30T03:00", pagi))
        val m = malam.copy(checkOutOpensBefore = 30, checkOutClosesAfter = 60)
        assertNull(check(PunchMode.OUT, "2026-12-31T06:59", m))
        assertEquals(
            "07:00",
            assertIs<PunchProblem.TooLate>(check(PunchMode.OUT, "2026-12-31T07:01", m)).closed,
        )
    }

    @Test
    fun urutanMasukPulangSelesai() {
        val now = at("2026-12-30T16:10")
        assertIs<PunchState.CanCheckIn>(PunchRules.state(now, data) { null })
        assertIs<PunchState.CanCheckOut>(
            PunchRules.state(now, data) { d -> att(d, "07:30").takeIf { d == "2026-12-30" } }
        )
        assertIs<PunchState.Done>(
            PunchRules.state(now, data) { d ->
                att(d, "07:30", "16:05").takeIf { d == "2026-12-30" }
            }
        )
    }

    @Test
    fun lokasiDitolakAtauDiterima() {
        fun fix(meters: Double, acc: Double = 10.0, mock: Boolean = false, age: Long = 0) =
            Fix(zone.latitude + meters / 111_194.93, zone.longitude, acc, mock, 1_000_000 - age)
        fun check(f: Fix, z: Zone? = zone) = PunchRules.checkLocation(z, f, 1_000_000)
        assertNull(check(fix(99.9)))
        assertNull(check(fix(0.0, acc = 100.0)))
        assertIs<PunchProblem.OutOfRange>(check(fix(101.0)))
        assertIs<PunchProblem.Inaccurate>(check(fix(0.0, acc = 100.5)))
        assertIs<PunchProblem.Inaccurate>(check(fix(0.0, acc = 0.0)))
        assertIs<PunchProblem.Mock>(check(fix(0.0, mock = true)))
        assertIs<PunchProblem.StaleFix>(check(fix(0.0, age = 61_000)))
        assertIs<PunchProblem.NoZone>(check(fix(0.0), null))
        assertIs<PunchProblem.ZoneInactive>(check(fix(0.0), zone.copy(isActive = false)))
        assertTrue(PunchRules.isImpossibleJump(fix(0.0, age = 5000), fix(5000.0)))
        assertFalse(PunchRules.isImpossibleJump(fix(0.0, age = 60_000), fix(500.0)))
    }

    @Test
    fun rekapSamaDenganAdmin() {
        val now = at("2026-12-30T12:00")
        val izin =
            Permission(
                "i",
                typeName = "Cuti",
                startDate = "2026-12-28",
                endDate = "2026-12-28",
                status = "APPROVED",
            )
        val tunda =
            izin.copy(
                id = "j",
                startDate = "2026-12-29",
                endDate = "2026-12-29",
                status = "PENDING",
            )
        val hadir =
            mapOf(
                "2026-12-24" to att("2026-12-24", "07:50", "15:00"),
                "2026-12-30" to att("2026-12-30", "07:30"),
            )
        val r =
            Recap.month(
                "2026-12",
                data,
                hadir,
                listOf(izin, tunda),
                listOf(DayExemption("2026-12-23", "KEGIATAN", "Upacara")),
                now,
            )
        val by = r.days.associateBy { it.day }
        assertEquals(DayStatus.IZIN, by["2026-12-28"]!!.status)
        assertEquals(DayStatus.ALPA, by["2026-12-29"]!!.status)
        assertEquals(DayStatus.KEGIATAN, by["2026-12-23"]!!.status)
        assertEquals(20, by["2026-12-24"]!!.late)
        assertEquals(60, by["2026-12-24"]!!.early)
        assertEquals(430, by["2026-12-24"]!!.workMinutes)
        assertEquals(DayStatus.HADIR, by["2026-12-30"]!!.status)
        assertFalse(by["2026-12-30"]!!.missingCheckOut)
        assertEquals(DayStatus.BELUM, by["2026-12-31"]!!.status)
        assertEquals(DayStatus.LIBUR, by["2026-12-27"]!!.status)
        assertEquals(22, r.workDays)
        assertEquals(2, r.present)
    }

    @Test
    fun rekapShiftMalamBelumAlpaSebelumSelesai() {
        fun s(now: String) =
            Recap.day("2026-12-30", dataMalam, null, emptyList(), emptyList(), at(now)).status
        assertEquals(DayStatus.BELUM, s("2026-12-31T05:00"))
        assertEquals(DayStatus.ALPA, s("2026-12-31T06:01"))
        val h =
            Recap.day(
                "2026-12-30",
                dataMalam,
                att("2026-12-30", "21:55", "06:05"),
                emptyList(),
                emptyList(),
                at("2026-12-31T08:00"),
            )
        assertEquals(490, h.workMinutes)
        assertEquals(0, h.early)
    }

    @Test
    fun validasiFormulir() {
        val sakit = PermissionType("s", "Izin sakit", maxDays = 2, requiresAttachment = true)
        assertNull(Validation.permission(sakit, "2026-12-30", "2026-12-31", "Demam tinggi", true))
        assertNotNull(
            Validation.permission(sakit, "2026-12-30", "2027-01-01", "Demam tinggi", true)
        )
        assertNotNull(
            Validation.permission(sakit, "2026-12-30", "2026-12-29", "Demam tinggi", true)
        )
        assertNotNull(Validation.permission(sakit, "2026-12-30", "2026-12-30", "abc", true))
        assertNotNull(
            Validation.permission(sakit, "2026-12-30", "2026-12-30", "Demam tinggi", false)
        )
        assertEquals("1987@janaka.id", Validation.email(" 1987 "))
        assertNotNull(Validation.newPassword("rahasia1!", "rahasia1!"))
        assertNull(Validation.newPassword("Rahasia1!", "Rahasia1!"))
    }

    @Test
    fun aktivitasTerakhirSebelumPulang() {
        val c = ActivityConfig(intervalMinutes = 120)
        assertFalse(c.missingBeforeCheckout(450, emptyList(), 570))
        assertTrue(c.missingBeforeCheckout(450, emptyList(), 571))
        assertFalse(c.missingBeforeCheckout(450, listOf(860), 960))
        assertTrue(c.missingBeforeCheckout(450, listOf(700), 960))
        assertFalse(
            c.copy(requireLastBeforeCheckout = false).missingBeforeCheckout(450, emptyList(), 960)
        )
    }

    @Test
    fun pembaruanWajibHanyaDiBawahVersiMinimum() {
        val s = AppSettings(minVersion = "1.2.0", forceUpdate = true)
        assertTrue(s.mustUpdate("1.1.9"))
        assertFalse(s.mustUpdate("1.2.0"))
        assertFalse(s.copy(forceUpdate = false).mustUpdate("1.0.0"))
    }

    @Test
    fun perbandinganVersi() {
        assertTrue(Version.isNewer("v1.10.0", "1.9.9"))
        assertFalse(Version.isNewer("v1.0.0", "1.0.0"))
        assertFalse(Version.isNewer("0.9", "1.0.0"))
    }
}
