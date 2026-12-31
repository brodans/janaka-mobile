package com.janaka.presensi.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant

class TeamTest {
    private fun at(iso: String) =
        LocalDateTime.parse(iso).toInstant(Clock.ZONE).toEpochMilliseconds()

    private val schedule =
        ScheduleData(mapOf("s" to Shift("s", "Reguler", "08:00", "16:00")), defaultShiftId = "s")

    private fun member(id: String, unit: String = "Umum") =
        Member(Profile(id, displayName = id), unit = unit)

    private val day = "2025-12-03"

    private fun board(now: String) =
        TeamBoard.of(
            TeamDay(
                day,
                listOf("tepat", "telat", "belum", "izin", "kendala").map { member(it) } +
                    member("bebas"),
                mapOf(
                    "tepat" to Attendance("a", day, "07:50"),
                    "telat" to Attendance("b", day, "08:30", flagged = true),
                ),
                mapOf(
                    "izin" to
                        listOf(
                            Permission(
                                "p",
                                typeName = "Cuti",
                                startDate = day,
                                endDate = day,
                                status = "APPROVED",
                            )
                        )
                ),
                mapOf("kendala" to DayExemption(day, "KENDALA")),
                listOf("tepat", "telat", "belum", "izin", "kendala").associateWith { schedule },
            ),
            at(now),
        )

    @Test
    fun groupsEveryMemberOnce() {
        val s = board("2025-12-03T09:00")
        assertEquals(5, s.scheduled)
        assertEquals(3, s.present)
        assertEquals(1, s.count(TeamGroup.LATE))
        assertEquals(1, s.count(TeamGroup.ABSENT))
        assertEquals(1, s.count(TeamGroup.NO_SCHEDULE))
        assertEquals(75, s.percent)
        assertEquals("telat", s.flagged.single().member.name)
    }

    @Test
    fun beforeWorkNobodyIsAbsent() {
        val s = board("2025-12-03T07:55")
        assertEquals(0, s.count(TeamGroup.ABSENT))
        assertEquals(1, s.count(TeamGroup.WAITING))
    }
}
