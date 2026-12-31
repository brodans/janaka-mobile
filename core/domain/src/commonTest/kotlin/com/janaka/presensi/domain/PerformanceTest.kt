package com.janaka.presensi.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant

class PerformanceTest {
    private fun at(iso: String) =
        LocalDateTime.parse(iso).toInstant(Clock.ZONE).toEpochMilliseconds()

    private val shift = Shift("s", "Reguler", "08:00", "16:00", daysOfWeek = listOf(1, 2, 3, 4, 5))
    private val schedule = ScheduleData(shifts = mapOf("s" to shift), defaultShiftId = "s")

    private fun att(day: String, a: String, b: String) = day to Attendance("u_$day", day, a, b)

    // Desember 2025: 23 hari kerja, tanggal 1 adalah Senin.
    private val full =
        Clock.monthDays("2025-12")
            .filter { Clock.isoWeekday(it) <= 5 }
            .associate { att(it, "07:55", "16:00") }

    private fun recap(rows: Map<String, Attendance>, leave: List<Permission> = emptyList()) =
        Recap.month("2025-12", schedule, rows, leave, emptyList(), at("2026-01-05T09:00"))

    private val tariff =
        Tariff(
            late = listOf(Tier(15, 0.5), Tier(60, 1.0), Tier(null, 2.0)),
            early = listOf(Tier(30, 0.5), Tier(null, 1.5)),
            missingCheckOut = 1.5,
            absent = 3.0,
            leave = mapOf("SAKIT" to 1.0, "CUTI" to 2.0),
        )
    private val rules = PerformanceRules(tariff, skp = 90.0, penalties = mapOf("12" to 10.0))

    @Test
    fun tiersPickTheFirstMatchingLimit() {
        assertEquals(0.0, Tariff.cut(0, tariff.late))
        assertEquals(0.5, Tariff.cut(15, tariff.late))
        assertEquals(1.0, Tariff.cut(16, tariff.late))
        assertEquals(2.0, Tariff.cut(300, tariff.late))
        assertEquals(0.0, Tariff.cut(10, emptyList()))
    }

    @Test
    fun perfectMonthGetsFullAttendance() {
        val d = Performance.discipline(recap(full), "2025-12", rules)
        assertEquals(80.0, d.attendance)
        assertEquals(16.0, d.skpPart)
        assertEquals(96.0, d.total)
    }

    @Test
    fun cutsAddUpAcrossTheMonth() {
        val rows =
            full +
                att("2025-12-01", "08:10", "16:00") +
                att("2025-12-02", "07:50", "15:00") +
                att("2025-12-03", "08:00", "") - "2025-12-04" - "2025-12-05"
        val sick =
            Permission(
                "p",
                typeName = "Izin sakit",
                startDate = "2025-12-05",
                endDate = "2025-12-05",
                status = "APPROVED",
            )
        val d = Performance.discipline(recap(rows, listOf(sick)), "2025-12", rules)
        assertEquals(0.5, d.late)
        assertEquals(3.0, d.early)
        assertEquals(3.0, d.absent)
        assertEquals(1.0, d.leave)
        assertEquals(0.0, d.annualLeave)
        assertEquals(74.0, d.attendance)
    }

    @Test
    fun noWorkDaysMeansNoAttendanceScore() {
        val empty =
            Recap.month(
                "2025-12",
                ScheduleData(),
                emptyMap(),
                emptyList(),
                emptyList(),
                at("2026-01-05T09:00"),
            )
        assertEquals(0.0, Performance.discipline(empty, "2025-12", rules).attendance)
    }

    private fun task(start: String, end: String, status: String = "APPROVED") =
        WorkTask(
            "$start$end",
            start.take(10),
            title = "T",
            start = start,
            end = end,
            status = status,
        )

    @Test
    fun overlappingTasksCountOnceAndStopAtTheDailyLimit() {
        val p =
            Performance.productivity(
                recap(full),
                listOf(
                    task("2025-12-01T08:00", "2025-12-01T10:00"),
                    task("2025-12-01T09:00", "2025-12-01T11:00"),
                    task("2025-12-02T06:00", "2025-12-02T20:00"),
                    task("2025-12-03T08:00", "2025-12-03T09:00", "PENDING"),
                ),
            )
        assertEquals(180, p.days[0].minutes)
        assertEquals(480, p.days[1].minutes)
        assertEquals(0, p.days[2].minutes)
        assertEquals(23 * 480, p.target)
    }

    @Test
    fun multiDayTaskFillsWorkingHoursOnly() {
        val p =
            Performance.productivity(
                recap(full),
                listOf(task("2025-12-01T10:00", "2025-12-03T12:00")),
            )
        assertEquals(listOf(360, 480, 240), p.days.take(3).map { it.minutes })
    }

    @Test
    fun zonedTimesAreReadInJakarta() {
        assertEquals("2025-12-01T08:00", Clock.parse("2025-12-01T01:00:00.000Z").toString())
        assertEquals("2025-12-01T08:00", Clock.parse("2025-12-01T08:00").toString())
        assertNull(Clock.parse("bukan waktu"))
    }

    @Test
    fun tppFollowsTheReportFormula() {
        val t = Performance.tpp(Allowance(2_000_000, 1_000_000), 90.0, 5.0, Tariff())
        assertEquals(2_700_000, t.gross)
        assertEquals(135_000, t.tax)
        assertEquals(27_000, t.iwp)
        assertEquals(108_000, t.bpjs)
        assertEquals(2_430_000, t.net)
        assertEquals(94.0, Performance.total(100.0, 90.0))
    }

    @Test
    fun effectiveTimeAcceptsAllAdminFormats() {
        assertEquals(450, Performance.parseEffective("7:30"))
        assertEquals(450, Performance.parseEffective("7,5"))
        assertEquals(450, Performance.parseEffective("450"))
        assertNull(Performance.parseEffective(""))
    }

    @Test
    fun categoryFallsBackToTheName() {
        assertEquals(LeaveCategory.DIKLAT, LeaveCategory.of("", "Pelatihan dasar"))
        assertEquals(LeaveCategory.DALAM_DAERAH, LeaveCategory.of("", "Dinas dalam daerah"))
        assertEquals(LeaveCategory.LUAR_DAERAH, LeaveCategory.of("", "Dinas luar"))
        assertEquals(LeaveCategory.SAKIT, LeaveCategory.of("SAKIT", "Cuti"))
    }

    @Test
    fun moneyIsGrouped() {
        assertEquals("Rp2.430.000", Money.rupiah(2_430_000))
        assertEquals("Rp0", Money.rupiah(0))
        assertEquals("96,5%", Money.percent(96.5))
        assertEquals("80%", Money.percent(80.0))
    }

    @Test
    fun streakSurvivesWeekendsAndBreaksOnLate() {
        val rows = full + att("2025-12-10", "08:20", "16:00")
        val s = Statistics.of(listOf(MonthPoint("2025-12", recap(rows))), "2025-12-31")
        assertEquals(15, s.currentStreak)
        assertEquals(15, s.longestStreak)
        assertEquals(22 * 100 / 23, s.onTimePercent)
        assertEquals("07:45", s.buckets.first().label)
        assertEquals(1, s.buckets.sumOf { it.late })
    }

    @Test
    fun statisticsOfNothingAreEmpty() {
        val s = Statistics.of(emptyList(), "2025-12-31")
        assertEquals(0, s.currentStreak)
        assertNull(s.averageIn)
        assertTrue(s.buckets.isEmpty())
    }

    private val form =
        TaskForm(title = "Menyusun laporan", startDay = "2025-12-10", endDay = "2025-12-10")

    @Test
    fun taskFormRejectsImpossibleInput() {
        assertNull(Validation.task(form, "2025-12-10", emptySet()))
        assertTrue(
            Validation.task(form.copy(endTime = "08:00"), "2025-12-10", emptySet())!!.contains(
                "selesai"
            )
        )
        assertTrue(Validation.task(form, "2025-12-09", emptySet())!!.contains("belum terjadi"))
        assertTrue(Validation.task(form, "2025-12-10", setOf("2025-12"))!!.contains("dikunci"))
        // Rentang yang berakhir atau melewati bulan terkunci juga ditolak.
        assertNotNull(Validation.locked("2025-11-30", "2025-12-01", setOf("2025-12")))
        assertNotNull(Validation.locked("2025-11-30", "2026-01-02", setOf("2025-12")))
        assertNull(Validation.locked("2025-11-01", "2025-11-30", setOf("2025-12")))
        assertEquals(1560, form.copy(endDay = "2025-12-11").minutes)
    }

    @Test
    fun weakPinsAreRefused() {
        assertNull(Validation.pin("482913"))
        listOf("12345", "111111", "123456", "987654", "12a456").forEach {
            assertTrue(Validation.pin(it) != null, it)
        }
    }
}
