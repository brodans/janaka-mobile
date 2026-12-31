package com.janaka.presensi.domain

import kotlin.math.roundToInt

data class MonthPoint(val month: String, val recap: MonthRecap)

data class TimeBucket(val label: String, val onTime: Int, val late: Int) {
    val total: Int
        get() = onTime + late
}

data class WeekdayStat(val weekday: Int, val present: Int, val late: Int, val averageMinute: Int?)

data class Statistics(
    val months: List<MonthPoint>,
    val averageIn: Int?,
    val averageOut: Int?,
    val averageWork: Int,
    val earliest: DayRecap?,
    val currentStreak: Int,
    val longestStreak: Int,
    val onTimePercent: Int,
    val buckets: List<TimeBucket>,
    val weekdays: List<WeekdayStat>,
) {
    companion object {
        private const val STEP = 15

        fun of(months: List<MonthPoint>, today: String): Statistics {
            val days =
                months.flatMap { it.recap.days }.filter { it.day <= today }.sortedBy { it.day }
            val present = days.filter { it.status == DayStatus.HADIR && it.checkIn.isNotBlank() }
            val ins = present.mapNotNull { Clock.toMinutes(it.checkIn) }
            // Pulang setelah tengah malam tidak boleh menarik rata-rata ke pagi hari.
            val outs = present.mapNotNull { d ->
                val start = Clock.toMinutes(d.checkIn) ?: return@mapNotNull null
                Clock.toMinutes(d.checkOut)?.let { if (it < start) it + 1440 else it }
            }
            val worked = present.filter { it.workMinutes > 0 }
            return Statistics(
                months = months,
                averageIn = ins.averageOrNull(),
                averageOut = outs.averageOrNull(),
                averageWork = worked.map { it.workMinutes }.averageOrNull() ?: 0,
                earliest = present.minByOrNull { Clock.toMinutes(it.checkIn) ?: Int.MAX_VALUE },
                currentStreak = streaks(days).lastOrNull() ?: 0,
                longestStreak = streaks(days).maxOrNull() ?: 0,
                onTimePercent =
                    if (present.isEmpty()) 0
                    else present.count { it.late == 0 } * 100 / present.size,
                buckets = buckets(present),
                weekdays =
                    (1..7).map { n ->
                        val rows = present.filter { Clock.isoWeekday(it.day) == n }
                        WeekdayStat(
                            n,
                            rows.size,
                            rows.count { it.late > 0 },
                            rows.mapNotNull { Clock.toMinutes(it.checkIn) }.averageOrNull(),
                        )
                    },
            )
        }

        private fun List<Int>.averageOrNull(): Int? =
            if (isEmpty()) null else average().roundToInt()

        /**
         * Panjang deret tepat waktu setelah setiap hari kerja; libur dan izin tidak memutus deret.
         */
        private fun streaks(days: List<DayRecap>): List<Int> {
            var run = 0
            return days.mapNotNull { d ->
                when (d.status) {
                    DayStatus.HADIR -> {
                        run = if (d.late == 0) run + 1 else 0
                        run
                    }
                    DayStatus.ALPA -> {
                        run = 0
                        run
                    }
                    else -> null
                }
            }
        }

        private fun buckets(present: List<DayRecap>): List<TimeBucket> {
            val groups =
                present
                    .mapNotNull { d ->
                        Clock.toMinutes(d.checkIn)?.let { it / STEP * STEP to (d.late > 0) }
                    }
                    .groupBy({ it.first }, { it.second })
            if (groups.isEmpty()) return emptyList()
            // Rentang diisi penuh supaya jeda tetap terlihat sebagai jeda; ekor yang jauh dipotong.
            val first = groups.keys.min()
            val last = minOf(groups.keys.max(), first + STEP * 15)
            return (first..last step STEP).map { m ->
                TimeBucket(
                    Clock.fromMinutes(m),
                    groups[m].orEmpty().count { !it },
                    groups[m].orEmpty().count { it },
                )
            }
        }
    }
}
