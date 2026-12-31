package com.janaka.presensi.domain

data class DaySchedule(val shift: Shift?, val note: String = "")

/** Menit sejak tengah malam hari kerja; [end] melewati 1440 pada shift malam. */
data class ShiftWindow(val start: Int, val end: Int) {
    val overnight: Boolean
        get() = end > 1440
}

/** Padanan `jadwal()` dan `jamShift()` pada `JANAKA-Admin/src/lib/parity/hitung.ts`. */
object Schedule {
    /** Urutan penentu: roster, hari libur, role jam kerja, lalu shift bawaan. */
    fun of(day: String, d: ScheduleData): DaySchedule {
        d.roster[day]
            ?.let { d.rosterTypes[it] }
            ?.let { type ->
                if (type.libur) return DaySchedule(null, type.nama.ifBlank { "Libur" })
                d.shifts[type.idJamKerja]?.let {
                    return DaySchedule(it, type.nama)
                }
            }
        d.holidays[day]?.let {
            return DaySchedule(null, it.ifBlank { "Hari libur" })
        }
        val n = Clock.isoWeekday(day)
        d.roleDays?.let { days ->
            val shift = d.shifts[days[n].orEmpty()]
            return DaySchedule(shift, if (shift == null) "Bukan hari kerja" else "")
        }
        val shift = d.shifts[d.defaultShiftId] ?: return DaySchedule(null, "Jadwal belum diatur")
        return if (n in shift.daysOfWeek) DaySchedule(shift)
        else DaySchedule(null, "Bukan hari kerja")
    }

    fun window(s: Shift): ShiftWindow {
        val start = Clock.toMinutes(s.startTime) ?: 0
        val end = Clock.toMinutes(s.endTime) ?: 0
        return ShiftWindow(start, if (end <= start || s.pulangHariBerikutnya) end + 1440 else end)
    }

    fun lateMinutes(s: Shift, checkInMinute: Int): Int {
        val late = (checkInMinute - window(s).start).coerceAtLeast(0)
        return if (late > s.lateThresholdMinutes) late else 0
    }

    /** [checkOutMinute] relatif terhadap hari kerja: lewat tengah malam berarti di atas 1440. */
    fun earlyMinutes(s: Shift, checkOutMinute: Int): Int {
        val early = (window(s).end - checkOutMinute).coerceAtLeast(0)
        return if (early > s.earlyLeaveThresholdMinutes) early else 0
    }
}
