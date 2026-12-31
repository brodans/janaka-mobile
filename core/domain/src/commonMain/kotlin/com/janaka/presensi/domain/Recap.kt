package com.janaka.presensi.domain

enum class DayStatus(val label: String) {
    HADIR("Hadir"),
    IZIN("Izin"),
    KENDALA("Kendala teknis"),
    KEGIATAN("Kegiatan"),
    ALPA("Tanpa keterangan"),
    LIBUR("Libur"),
    BELUM("Belum"),
}

data class DayRecap(
    val day: String,
    val status: DayStatus,
    val shift: Shift?,
    val checkIn: String = "",
    val checkOut: String = "",
    val late: Int = 0,
    val early: Int = 0,
    val missingCheckOut: Boolean = false,
    val workMinutes: Int = 0,
    val note: String = "",
    val leaveType: String = "",
    val leaveTypeId: String = "",
)

data class MonthRecap(val days: List<DayRecap>) {
    private fun count(s: DayStatus) = days.count { it.status == s }

    val workDays = days.count { it.shift != null && it.status != DayStatus.BELUM }
    val present = count(DayStatus.HADIR)
    val leave = count(DayStatus.IZIN)
    val exempt = count(DayStatus.KENDALA) + count(DayStatus.KEGIATAN)
    val absent = count(DayStatus.ALPA)
    val lateDays = days.count { it.late > 0 }
    val earlyDays = days.count { it.early > 0 }
    val lateMinutes = days.sumOf { it.late }
    val workMinutes = days.sumOf { it.workMinutes }
    val percent = if (workDays == 0) 0 else (workDays - absent) * 100 / workDays
}

/** Padanan `hitungHari()` Admin, agar angka di HP sama dengan laporan. */
object Recap {
    fun month(
        month: String,
        data: ScheduleData,
        attendance: Map<String, Attendance>,
        permissions: List<Permission>,
        exemptions: List<DayExemption>,
        nowMillis: Long,
    ) =
        MonthRecap(
            Clock.monthDays(month).map {
                day(it, data, attendance[it], permissions, exemptions, nowMillis)
            }
        )

    fun day(
        day: String,
        data: ScheduleData,
        a: Attendance?,
        permissions: List<Permission>,
        exemptions: List<DayExemption>,
        nowMillis: Long,
    ): DayRecap {
        val plan = Schedule.of(day, data)
        val inTime = a?.checkInTime.orEmpty()
        val outTime = a?.checkOutTime.orEmpty()
        val shift =
            plan.shift
                ?: return DayRecap(day, DayStatus.LIBUR, null, inTime, outTime, note = plan.note)
        val base = DayRecap(day, DayStatus.BELUM, shift, inTime, outTime)

        permissions
            .firstOrNull { it.status == "APPROVED" && day in it.startDate..it.endDate }
            ?.let {
                return base.copy(
                    status = DayStatus.IZIN,
                    note = it.typeName.ifBlank { "Izin" },
                    leaveType = it.typeName,
                    leaveTypeId = it.typeId,
                )
            }
        exemptions
            // Bila keduanya tercatat, kendala teknis didahulukan seperti pada Admin.
            .filter { it.tanggal == day }
            .minByOrNull { if (it.jenis == "KEGIATAN") 1 else 0 }
            ?.let {
                val status = if (it.jenis == "KEGIATAN") DayStatus.KEGIATAN else DayStatus.KENDALA
                return base.copy(status = status, note = it.keterangan.ifBlank { status.label })
            }

        val window = Schedule.window(shift)
        val today = Clock.dayKey(nowMillis)
        val nowMinute =
            Clock.minuteOfDay(nowMillis) +
                if (day < today) 1440 * (Clock.dayCount(day, today) - 1) else 0
        val over = day <= today && nowMinute > window.end
        val inMinute =
            Clock.toMinutes(inTime)
                ?: return if (over) base.copy(status = DayStatus.ALPA, note = DayStatus.ALPA.label)
                else base

        val late = Schedule.lateMinutes(shift, inMinute)
        val outMinute =
            Clock.toMinutes(outTime)?.let {
                if (it < inMinute || (window.end >= 1440 && it < window.start)) it + 1440 else it
            }
        val early = outMinute?.let { Schedule.earlyMinutes(shift, it) } ?: 0
        val missing = outMinute == null && over
        val note =
            listOfNotNull(
                    "Terlambat".takeIf { late > 0 },
                    "Pulang cepat".takeIf { early > 0 },
                    "Tidak presensi pulang".takeIf { missing },
                )
                .joinToString(", ")
                .ifBlank { "Hadir" }
        return base.copy(
            status = DayStatus.HADIR,
            late = late,
            early = early,
            missingCheckOut = missing,
            workMinutes = outMinute?.minus(inMinute) ?: 0,
            note = note,
        )
    }
}
