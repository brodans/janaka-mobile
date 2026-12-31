@file:OptIn(ExperimentalCoroutinesApi::class)

package com.janaka.presensi.ui.home

import androidx.lifecycle.ViewModel
import androidx.savedstate.read
import com.janaka.presensi.domain.Activity
import com.janaka.presensi.domain.AppSettings
import com.janaka.presensi.domain.Attendance
import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.DayExemption
import com.janaka.presensi.domain.DayRecap
import com.janaka.presensi.domain.DaySchedule
import com.janaka.presensi.domain.Info
import com.janaka.presensi.domain.LocalStore
import com.janaka.presensi.domain.MonthRecap
import com.janaka.presensi.domain.Permission
import com.janaka.presensi.domain.Profile
import com.janaka.presensi.domain.PunchRules
import com.janaka.presensi.domain.PunchState
import com.janaka.presensi.domain.Recap
import com.janaka.presensi.domain.Schedule
import com.janaka.presensi.domain.ScheduleData
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.WorkRepository
import com.janaka.presensi.domain.Zone
import com.janaka.presensi.ui.displayMillis
import com.janaka.presensi.ui.profiles
import com.janaka.presensi.ui.recap
import com.janaka.presensi.ui.share
import com.janaka.presensi.ui.ticks
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

data class HomeState(
    val profile: Profile,
    val today: String,
    val schedule: DaySchedule,
    val zone: Zone?,
    val punch: PunchState,
    val attendance: Attendance?,
    val recap: MonthRecap,
    val recent: List<DayRecap>,
    val activities: List<Activity>,
    val pendingLeave: Int,
    val settings: AppSettings,
    val greeting: String?,
    /** Senin sampai Minggu pada pekan ini. */
    val week: List<DayRecap>,
)

class HomeViewModel(
    auth: AuthRepository,
    work: WorkRepository,
    store: LocalStore,
    private val clock: TrustedClock,
) : ViewModel() {
    val unread = share(store.notices.map { list -> list.count { !it.read } }, 0)
    val now = share(clock.ticks(1_000), clock.displayMillis())

    private val day = clock.ticks(5_000).map(Clock::dayKey).distinctUntilChanged()

    val infos = share(work.infos(), emptyList<Info>())

    val state: StateFlow<HomeState?> =
        share(
            day.flatMapLatest { today ->
                val days =
                    combine(
                        work.attendance(Clock.plusDays(today, -7), today),
                        work.activities(today, today),
                        work.permissions(),
                        work.recap(today.take(7), clock),
                        work.exemptions(),
                    ) { rows, activities, permissions, recap, exemptions ->
                        Days(rows, activities, permissions, recap.first, recap.second, exemptions)
                    }
                combine(auth.profiles(), work.zone(), work.settings(), work.greeting(), days) {
                    profile,
                    zone,
                    settings,
                    greeting,
                    d ->
                    val now = clock.displayMillis()
                    HomeState(
                        profile,
                        today,
                        Schedule.of(today, d.schedule),
                        zone,
                        PunchRules.state(now, d.schedule) { d.rows[it] },
                        d.rows[today],
                        d.recap,
                        (1..5)
                            .map { Clock.plusDays(today, -it) }
                            .map {
                                Recap.day(
                                    it,
                                    d.schedule,
                                    d.rows[it],
                                    d.permissions,
                                    d.exemptions,
                                    now,
                                )
                            },
                        d.activities,
                        d.permissions.count { it.status == "PENDING" || it.status == "QUEUED" },
                        settings,
                        greeting,
                        Clock.plusDays(today, 1 - Clock.isoWeekday(today))
                            .let { monday -> (0..6).map { Clock.plusDays(monday, it) } }
                            .map {
                                Recap.day(
                                    it,
                                    d.schedule,
                                    d.rows[it],
                                    d.permissions,
                                    d.exemptions,
                                    now,
                                )
                            },
                    )
                }
            },
            null,
        )

    private class Days(
        val rows: Map<String, Attendance>,
        val activities: List<Activity>,
        val permissions: List<Permission>,
        val recap: MonthRecap,
        val schedule: ScheduleData,
        val exemptions: List<com.janaka.presensi.domain.DayExemption>,
    )
}
