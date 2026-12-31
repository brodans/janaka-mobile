@file:OptIn(ExperimentalCoroutinesApi::class)

package com.janaka.presensi.ui.info

import androidx.lifecycle.ViewModel
import com.janaka.presensi.domain.Fix
import com.janaka.presensi.domain.LocationSource
import com.janaka.presensi.domain.WorkRepository
import com.janaka.presensi.domain.Zone
import com.janaka.presensi.ui.share
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class ZoneViewModel(work: WorkRepository, private val location: LocationSource) : ViewModel() {
    val zone = share(work.zone().map { Loaded(it) }, null)
    val fix =
        share(
            flow<Fix?> {
                emit(null)
                location.fixes().collect { emit(it) }
            },
            null,
        )

    fun gpsOn() = location.isEnabled()

    class Loaded(val zone: Zone?)
}
