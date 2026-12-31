package com.janaka.presensi.ui.info

import androidx.lifecycle.ViewModel
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.Info
import com.janaka.presensi.domain.LocalStore
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.WorkRepository
import com.janaka.presensi.ui.displayMillis
import com.janaka.presensi.ui.share
import kotlinx.coroutines.flow.StateFlow

class InfoViewModel(
    work: WorkRepository,
    private val store: LocalStore,
    private val clock: TrustedClock,
) : ViewModel() {
    val infos: StateFlow<List<Info>?> = share(work.infos(), null)
    val notices = store.notices
    val today: String
        get() = Clock.dayKey(clock.displayMillis())

    fun markRead() = store.markNoticesRead()

    fun remove(id: String) = store.removeNotice(id)

    fun clear() = store.clearNotices()
}
