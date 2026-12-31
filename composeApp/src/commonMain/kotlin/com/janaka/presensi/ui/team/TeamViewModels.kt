@file:OptIn(ExperimentalCoroutinesApi::class)

package com.janaka.presensi.ui.team

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.lifecycle.ViewModel
import com.janaka.presensi.domain.Activity
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.Member
import com.janaka.presensi.domain.Permission
import com.janaka.presensi.domain.PhotoRequest
import com.janaka.presensi.domain.ReviewStatus
import com.janaka.presensi.domain.TeamBoard
import com.janaka.presensi.domain.TeamRepository
import com.janaka.presensi.domain.TeamSummary
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.UserError
import com.janaka.presensi.domain.WorkTask
import com.janaka.presensi.ui.ActionViewModel
import com.janaka.presensi.ui.displayMillis
import com.janaka.presensi.ui.share
import com.janaka.presensi.ui.ticks
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest

class TeamViewModel(private val team: TeamRepository, private val clock: TrustedClock) :
    ViewModel() {
    val today: String
        get() = Clock.dayKey(clock.displayMillis())

    val day = MutableStateFlow(today)
    val state: StateFlow<TeamSummary?> =
        share(
            day.flatMapLatest { d ->
                combine(team.day(d), clock.ticks(60_000)) { data, now -> TeamBoard.of(data, now) }
            },
            null,
        )

    fun move(n: Int) {
        day.value = Clock.plusDays(day.value, n)
    }
}

/** Jumlah yang menunggu keputusan, dipakai juga di Beranda. */
data class Pending(
    val leave: Int = 0,
    val activities: Int = 0,
    val tasks: Int = 0,
    val photos: Int = 0,
) {
    val total: Int
        get() = leave + activities + tasks + photos
}

class ApprovalViewModel(private val team: TeamRepository, clock: TrustedClock) : ActionViewModel() {
    private val today = Clock.dayKey(clock.displayMillis())
    private val from = Clock.plusDays(today, -30)

    val leave: StateFlow<List<Permission>?> = share(team.leaveRequests(), null)
    val activities: StateFlow<List<Activity>?> = share(team.activityReviews(from, today), null)
    val tasks: StateFlow<List<WorkTask>?> = share(team.taskReviews(from, today), null)
    val photos: StateFlow<List<PhotoRequest>?> = share(team.photoRequests(), null)

    val pending: StateFlow<Pending> =
        share(
            combine(leave, activities, tasks, photos) { l, a, t, p ->
                Pending(
                    l.orEmpty().count { it.status == "PENDING" },
                    a.orEmpty().count { it.status == "PENDING" },
                    t.orEmpty().count { it.status == "PENDING" },
                    p.orEmpty().size,
                )
            },
            Pending(),
        )

    private fun done(status: ReviewStatus, count: Int = 1) =
        when (status) {
            ReviewStatus.APPROVED -> if (count == 1) "Disetujui." else "$count data disetujui."
            ReviewStatus.REJECTED -> if (count == 1) "Ditolak." else "$count data ditolak."
            ReviewStatus.PENDING -> "Dikembalikan ke menunggu."
        }

    fun review(item: Permission, status: ReviewStatus) = act {
        team.reviewLeave(item, status)
        messages.emit(done(status))
    }

    fun review(item: Activity, status: ReviewStatus) = act {
        team.reviewActivity(item, status)
        messages.emit(done(status))
    }

    fun review(item: WorkTask, status: ReviewStatus) = act {
        team.reviewTask(item, status)
        messages.emit(done(status))
    }

    fun review(item: PhotoRequest, approve: Boolean) = act {
        team.reviewPhoto(item, approve)
        messages.emit(if (approve) "Foto disetujui." else "Foto ditolak.")
    }

    /** Satu per satu, sehingga yang sudah berhasil tidak ikut batal bila satu ditolak server. */
    fun reviewAll(items: List<Activity>, status: ReviewStatus) = act {
        many(items, status) { team.reviewActivity(it, status) }
    }

    fun reviewTasks(items: List<WorkTask>, status: ReviewStatus) = act {
        many(items, status) { team.reviewTask(it, status) }
    }

    private suspend fun <T> many(items: List<T>, status: ReviewStatus, block: suspend (T) -> Unit) {
        var ok = 0
        var problem: String? = null
        for (item in items) try {
            block(item)
            ok++
        } catch (e: UserError) {
            problem = e.message
        }
        messages.emit(
            if (problem == null) done(status, ok)
            else "$ok berhasil, ${items.size - ok} gagal. $problem"
        )
    }
}

class MembersViewModel(private val team: TeamRepository, private val clock: TrustedClock) :
    ActionViewModel() {
    val members: StateFlow<List<Member>?> = share(team.members(), null)
    val today: String
        get() = Clock.dayKey(clock.displayMillis())

    val board: StateFlow<TeamSummary?> =
        share(
            combine(team.day(today), clock.ticks(60_000)) { data, now -> TeamBoard.of(data, now) },
            null,
        )

    fun resetDevice(m: Member) = act {
        team.resetDevice(m)
        messages.emit("Perangkat ${m.name} direset. Pegawai bisa masuk dari HP baru.")
    }

    fun setActive(m: Member, active: Boolean) = act {
        team.setActive(m, active)
        messages.emit(if (active) "Akun ${m.name} diaktifkan." else "Akun ${m.name} dinonaktifkan.")
    }

    fun dispensation(m: Member, day: String, kind: Int, note: String, done: () -> Unit) = act {
        if (day > today) throw UserError("Dispensasi hanya untuk hari ini atau sebelumnya.")
        team.addDispensation(m, day, kind, note)
        messages.emit("Dispensasi ${m.name} tersimpan.")
        done()
    }
}
