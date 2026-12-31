package com.janaka.presensi.domain

import kotlinx.serialization.Serializable

enum class ReviewStatus(val code: String, val label: String) {
    APPROVED("APPROVED", "Setujui"),
    REJECTED("REJECTED", "Tolak"),
    PENDING("PENDING", "Kembalikan"),
}

@Serializable
data class Member(
    val profile: Profile,
    val agency: String = "",
    val unit: String = "",
) {
    val id: String
        get() = profile.uid

    val name: String
        get() = profile.displayName

    val hasDevice: Boolean
        get() = profile.boundDeviceId.isNotBlank()

    fun matches(query: String): Boolean =
        query.isBlank() ||
            name.contains(query, true) ||
            profile.employeeNumber.contains(query) ||
            unit.contains(query, true)
}

data class PhotoRequest(
    val userId: String,
    val name: String,
    val employeeNumber: String,
    val url: String,
    val currentUrl: String,
)

/** Semua yang dibutuhkan untuk menilai satu hari kerja seluruh pegawai. */
data class TeamDay(
    val day: String,
    val members: List<Member>,
    val attendance: Map<String, Attendance>,
    val permissions: Map<String, List<Permission>>,
    val exemptions: Map<String, DayExemption>,
    val schedules: Map<String, ScheduleData>,
)

enum class TeamGroup(val label: String) {
    ON_TIME("Tepat waktu"),
    LATE("Terlambat"),
    WAITING("Belum presensi"),
    ABSENT("Tanpa keterangan"),
    LEAVE("Izin dan cuti"),
    EXEMPT("Dispensasi"),
    OFF("Libur"),
    NO_SCHEDULE("Tanpa jadwal"),
}

data class TeamRow(
    val member: Member,
    val recap: DayRecap,
    val group: TeamGroup,
    val attendance: Attendance?,
)

data class UnitSummary(
    val name: String,
    val scheduled: Int,
    val present: Int,
    val late: Int,
    val leave: Int,
) {
    val percent: Int
        get() = if (scheduled - leave <= 0) 0 else present * 100 / (scheduled - leave)
}

data class TeamSummary(
    val day: String,
    val rows: List<TeamRow>,
    val units: List<UnitSummary>,
    val buckets: List<TimeBucket>,
) {
    private fun n(vararg g: TeamGroup) = rows.count { it.group in g }

    val scheduled =
        n(
            TeamGroup.ON_TIME,
            TeamGroup.LATE,
            TeamGroup.WAITING,
            TeamGroup.ABSENT,
            TeamGroup.LEAVE,
            TeamGroup.EXEMPT,
        )
    val present = n(TeamGroup.ON_TIME, TeamGroup.LATE, TeamGroup.EXEMPT)
    val leave = n(TeamGroup.LEAVE)
    val percent = if (scheduled - leave <= 0) 0 else present * 100 / (scheduled - leave)

    fun count(g: TeamGroup) = n(g)

    val flagged = rows.filter { it.attendance?.flagged == true }
}

/** Padanan `susunDasbor()` Admin. */
object TeamBoard {
    fun of(data: TeamDay, nowMillis: Long): TeamSummary {
        val rows =
            data.members.map { m ->
                val schedule = data.schedules[m.id] ?: ScheduleData()
                val a = data.attendance[m.id]
                val r =
                    Recap.day(
                        data.day,
                        schedule,
                        a,
                        data.permissions[m.id].orEmpty(),
                        listOfNotNull(data.exemptions[m.id]),
                        nowMillis,
                    )
                TeamRow(m, r, group(r, data.day, nowMillis), a)
            }
        val units =
            rows
                .filter { it.recap.shift != null }
                .groupBy { it.member.unit.ifBlank { "Belum ditempatkan" } }
                .map { (name, list) ->
                    UnitSummary(
                        name,
                        list.size,
                        list.count {
                            it.group in setOf(TeamGroup.ON_TIME, TeamGroup.LATE, TeamGroup.EXEMPT)
                        },
                        list.count { it.group == TeamGroup.LATE },
                        list.count { it.group == TeamGroup.LEAVE },
                    )
                }
                .sortedWith(compareBy({ it.percent }, { it.name }))
        return TeamSummary(
            data.day,
            rows.sortedWith(compareBy({ it.group.ordinal }, { it.member.name })),
            units,
            buckets(rows),
        )
    }

    private fun group(r: DayRecap, day: String, now: Long): TeamGroup =
        when (r.status) {
            DayStatus.LIBUR ->
                if (r.note == "Jadwal belum diatur") TeamGroup.NO_SCHEDULE else TeamGroup.OFF
            DayStatus.IZIN -> TeamGroup.LEAVE
            DayStatus.KENDALA,
            DayStatus.KEGIATAN -> TeamGroup.EXEMPT
            DayStatus.HADIR -> if (r.late > 0) TeamGroup.LATE else TeamGroup.ON_TIME
            DayStatus.ALPA -> TeamGroup.ABSENT
            DayStatus.BELUM -> {
                val start = r.shift?.let { Schedule.window(it).start } ?: 0
                if (day == Clock.dayKey(now) && Clock.minuteOfDay(now) > start) TeamGroup.ABSENT
                else TeamGroup.WAITING
            }
        }

    private fun buckets(rows: List<TeamRow>): List<TimeBucket> {
        val groups =
            rows
                .filter { it.recap.status == DayStatus.HADIR }
                .mapNotNull { r ->
                    Clock.toMinutes(r.recap.checkIn)?.let { it / 15 * 15 to (r.recap.late > 0) }
                }
                .groupBy({ it.first }, { it.second })
        if (groups.isEmpty()) return emptyList()
        val first = groups.keys.min()
        return (first..minOf(groups.keys.max(), first + 15 * 15) step 15).map { m ->
            TimeBucket(
                Clock.fromMinutes(m),
                groups[m].orEmpty().count { !it },
                groups[m].orEmpty().count { it },
            )
        }
    }

    /** Kode kendala yang sama dengan pilihan pada dashboard. */
    val DISPENSATIONS =
        mapOf(
            1 to "Tidak ada sinyal",
            2 to "Handphone hilang",
            3 to "Tidak bisa presensi atau aplikasi tertutup",
            4 to "Penugasan",
            5 to "Pemeliharaan server",
        )
}
