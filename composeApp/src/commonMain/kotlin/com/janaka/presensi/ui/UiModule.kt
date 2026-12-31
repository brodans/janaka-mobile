package com.janaka.presensi.ui

import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val uiModule = module {
    viewModelOf(::AppViewModel)
    viewModelOf(::HomeViewModel)
    viewModelOf(::MonthViewModel)
    viewModelOf(::ActivityViewModel)
    viewModelOf(::LeaveViewModel)
    viewModelOf(::ZoneViewModel)
    viewModelOf(::InfoViewModel)
    viewModelOf(::ProfileViewModel)
    viewModelOf(::PunchViewModel)
}
