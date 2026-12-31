package com.janaka.presensi.ui

import com.janaka.presensi.ui.account.CareerViewModel
import com.janaka.presensi.ui.account.ProfileViewModel
import com.janaka.presensi.ui.account.ReadinessViewModel
import com.janaka.presensi.ui.activity.ActivityViewModel
import com.janaka.presensi.ui.home.HomeViewModel
import com.janaka.presensi.ui.info.InfoViewModel
import com.janaka.presensi.ui.info.ZoneViewModel
import com.janaka.presensi.ui.leave.LeaveViewModel
import com.janaka.presensi.ui.performance.PerformanceViewModel
import com.janaka.presensi.ui.performance.TasksViewModel
import com.janaka.presensi.ui.records.ActivityDetailViewModel
import com.janaka.presensi.ui.records.DayDetailViewModel
import com.janaka.presensi.ui.records.MonthViewModel
import com.janaka.presensi.ui.records.StatisticsViewModel
import com.janaka.presensi.ui.records.YearViewModel
import com.janaka.presensi.ui.team.ApprovalViewModel
import com.janaka.presensi.ui.team.MembersViewModel
import com.janaka.presensi.ui.team.TeamViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val uiModule = module {
    single { PhotoMarker(get(), get(), get(), get()) }
    viewModelOf(::AppViewModel)
    viewModelOf(::HomeViewModel)
    viewModelOf(::MonthViewModel)
    viewModelOf(::YearViewModel)
    viewModelOf(::StatisticsViewModel)
    viewModelOf(::ActivityViewModel)
    viewModelOf(::LeaveViewModel)
    viewModelOf(::ZoneViewModel)
    viewModelOf(::InfoViewModel)
    viewModelOf(::ProfileViewModel)
    viewModelOf(::CareerViewModel)
    viewModelOf(::ReadinessViewModel)
    viewModelOf(::PerformanceViewModel)
    viewModelOf(::TasksViewModel)
    viewModelOf(::TeamViewModel)
    viewModelOf(::ApprovalViewModel)
    viewModelOf(::MembersViewModel)
    viewModelOf(::PunchViewModel)
    viewModel { (day: String) -> DayDetailViewModel(day, get(), get(), get()) }
    viewModel { (day: String, id: String) -> ActivityDetailViewModel(day, id, get()) }
}
