@file:OptIn(ExperimentalCoroutinesApi::class)

package com.janaka.presensi.ui.leave

import androidx.compose.foundation.lazy.items
import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.LeaveUsage
import com.janaka.presensi.domain.OutboxRepository
import com.janaka.presensi.domain.Payload
import com.janaka.presensi.domain.PerformanceRepository
import com.janaka.presensi.domain.Permission
import com.janaka.presensi.domain.PermissionType
import com.janaka.presensi.domain.SendResult
import com.janaka.presensi.domain.Session
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.UserError
import com.janaka.presensi.domain.Validation
import com.janaka.presensi.domain.WorkRepository
import com.janaka.presensi.ui.ActionViewModel
import com.janaka.presensi.ui.Attachment
import com.janaka.presensi.ui.PhotoMarker
import com.janaka.presensi.ui.displayMillis
import com.janaka.presensi.ui.share
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class LeaveViewModel(
    private val auth: AuthRepository,
    private val work: WorkRepository,
    private val outbox: OutboxRepository,
    private val clock: TrustedClock,
    private val marker: PhotoMarker,
    performance: PerformanceRepository,
) : ActionViewModel() {
    val attachment = MutableStateFlow<Attachment?>(null)

    fun attach(picked: Attachment) = act { attachment.value = marker.mark(picked) }

    val items: StateFlow<List<Permission>?> = share(work.permissions(), null)
    val locked = share(performance.lockedMonths(), emptySet())
    val types = share(work.permissionTypes(), emptyList<PermissionType>())
    val today: String
        get() = Clock.dayKey(clock.displayMillis())

    fun submit(
        type: PermissionType?,
        start: String,
        end: String,
        reason: String,
        done: (String) -> Unit,
    ) = act {
        val profile = (auth.session.value as? Session.Active)?.profile ?: return@act
        Validation.permission(type, start, end, reason, attachment.value != null)?.let {
            throw UserError(it)
        }
        Validation.locked(start, end, locked.value)?.let { throw UserError(it) }
        val clash =
            items.value.orEmpty().any {
                it.status in setOf("PENDING", "APPROVED", "QUEUED") &&
                    it.startDate <= end &&
                    it.endDate >= start
            }
        if (clash) throw UserError("Sudah ada pengajuan pada tanggal tersebut.")
        val payload =
            Payload.Leave(
                type!!.id,
                type.name,
                start,
                end,
                Clock.dayCount(start, end),
                reason.trim(),
            )
        val result = outbox.submit(profile, payload, attachment.value?.bytes)
        done(
            if (result == SendResult.SENT) "Pengajuan terkirim ke admin."
            else "Pengajuan masuk antrean dan terkirim saat online."
        )
    }

    /** Hari izin yang disetujui per jenis pada tahun ini. */
    fun usage(items: List<Permission>): List<Pair<String, Int>> =
        LeaveUsage.byType(items, Clock.year(today))

    fun cancel(item: Permission) = act {
        if (item.status == "QUEUED" || item.status == "FAILED") outbox.discard(item.id)
        else work.cancelPermission(item.id)
        messages.emit("Pengajuan dibatalkan.")
    }
}
