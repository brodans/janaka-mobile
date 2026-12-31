@file:OptIn(ExperimentalCoroutinesApi::class)

package com.janaka.presensi.ui.records

import androidx.lifecycle.ViewModel
import com.janaka.presensi.domain.Activity
import com.janaka.presensi.domain.Attendance
import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.DayRecap
import com.janaka.presensi.domain.MonthPoint
import com.janaka.presensi.domain.MonthRecap
import com.janaka.presensi.domain.PerformanceRepository
import com.janaka.presensi.domain.RecapCsv
import com.janaka.presensi.domain.ScheduleData
import com.janaka.presensi.domain.Statistics
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.WorkRepository
import com.janaka.presensi.domain.WorkTask
import com.janaka.presensi.domain.Zone
import com.janaka.presensi.ui.ActionViewModel
import com.janaka.presensi.ui.Platform
import com.janaka.presensi.ui.displayMillis
import com.janaka.presensi.ui.profiles
import com.janaka.presensi.ui.recap
import com.janaka.presensi.ui.recaps
import com.janaka.presensi.ui.share
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

data class MonthState(
    val month: String,
    val today: String,
    val recap: MonthRecap,
    val rows: Map<String, Attendance>,
    val activities: List<Activity>,
    val schedule: ScheduleData,
)

class MonthViewModel(
    auth: AuthRepository,
    work: WorkRepository,
    private val clock: TrustedClock,
    private val platform: Platform,
) : ActionViewModel() {
    val month = MutableStateFlow(Clock.dayKey(clock.displayMillis()).take(7))
    private val profile = share(auth.profiles(), null)

    val state: StateFlow<MonthState?> =
        share(
            month.flatMapLatest { m ->
                combine(
                    work.recap(m, clock),
                    work.attendance("$m-01", "$m-31"),
                    work.activities("$m-01", "$m-31"),
                ) { (recap, schedule), rows, activities ->
                    MonthState(
                        m,
                        Clock.dayKey(clock.displayMillis()),
                        recap,
                        rows,
                        activities,
                        schedule,
                    )
                }
            },
            null,
        )

    fun move(n: Int) {
        month.value = Clock.shiftMonth(month.value, n)
    }

    fun export() = act {
        val s = state.value ?: return@act
        platform.shareText("Presensi-${s.month}.csv", "text/csv", RecapCsv.of(s.recap))
    }

    fun sharePdf() = act {
        val s = state.value ?: return@act
        platform.shareRecap(profile.value ?: return@act, s.month, s.recap)
    }
}

data class DayDetail(
    val recap: DayRecap,
    val attendance: Attendance?,
    val activities: List<Activity>,
    val zone: Zone?,
    val tasks: List<WorkTask>,
)

class DayDetailViewModel(
    day: String,
    work: WorkRepository,
    performance: PerformanceRepository,
    clock: TrustedClock,
) : ViewModel() {
    val state: StateFlow<DayDetail?> =
        share(
            combine(
                work.recap(day.take(7), clock),
                work.attendance(day, day),
                work.activities(day, day),
                work.zone(),
                performance.tasks(day, day).onStart { emit(emptyList()) },
            ) { (recap, _), rows, activities, zone, tasks ->
                DayDetail(recap.days.first { it.day == day }, rows[day], activities, zone, tasks)
            },
            null,
        )
}

class ActivityDetailViewModel(day: String, id: String, work: WorkRepository) : ViewModel() {
    val state: StateFlow<Loaded?> =
        share(
            work.activities(day, day).map { list -> Loaded(list.firstOrNull { it.id == id }) },
            null,
        )

    class Loaded(val activity: Activity?)
}

data class YearState(val year: Int, val today: String, val months: List<MonthPoint>) {
    val days: List<DayRecap> = months.flatMap { it.recap.days }
    val total = MonthRecap(days)
}

class YearViewModel(work: WorkRepository, private val clock: TrustedClock) : ViewModel() {
    val year = MutableStateFlow(Clock.year(Clock.dayKey(clock.displayMillis())))
    val state: StateFlow<YearState?> =
        share(
            year.flatMapLatest { y ->
                work.recaps((1..12).map { "$y-${it.toString().padStart(2, '0')}" }, clock).map {
                    YearState(y, Clock.dayKey(clock.displayMillis()), it)
                }
            },
            null,
        )

    fun move(n: Int) {
        year.value += n
    }
}

class StatisticsViewModel(work: WorkRepository, private val clock: TrustedClock) : ViewModel() {
    val span = MutableStateFlow(3)
    val state: StateFlow<Statistics?> =
        share(
            span.flatMapLatest { n ->
                val today = Clock.dayKey(clock.displayMillis())
                work
                    .recaps((n - 1 downTo 0).map { Clock.shiftMonth(today.take(7), -it) }, clock)
                    .map { Statistics.of(it, today) }
            },
            null,
        )
}
