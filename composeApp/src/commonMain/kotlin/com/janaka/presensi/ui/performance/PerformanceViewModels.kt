@file:OptIn(ExperimentalCoroutinesApi::class)

package com.janaka.presensi.ui.performance

import androidx.lifecycle.ViewModel
import com.janaka.presensi.domain.Activity
import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.Duty
import com.janaka.presensi.domain.MonthPerformance
import com.janaka.presensi.domain.OutboxRepository
import com.janaka.presensi.domain.Payload
import com.janaka.presensi.domain.Performance
import com.janaka.presensi.domain.PerformanceRepository
import com.janaka.presensi.domain.PerformanceRules
import com.janaka.presensi.domain.SendResult
import com.janaka.presensi.domain.Session
import com.janaka.presensi.domain.TaskForm
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.UserError
import com.janaka.presensi.domain.Validation
import com.janaka.presensi.domain.WorkRepository
import com.janaka.presensi.domain.WorkTask
import com.janaka.presensi.ui.ActionViewModel
import com.janaka.presensi.ui.Attachment
import com.janaka.presensi.ui.PhotoMarker
import com.janaka.presensi.ui.displayMillis
import com.janaka.presensi.ui.recap
import com.janaka.presensi.ui.share
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart

data class PerformanceState(
    val month: String,
    val today: String,
    val result: MonthPerformance,
    val rules: PerformanceRules,
    val tasks: List<WorkTask>,
    val locked: Boolean,
)

/**
 * Aktivitas yang dilaporkan lewat HP dihitung selama satu selang laporan, sama seperti di
 * dashboard.
 */
internal fun Activity.asTask(intervalMinutes: Int): WorkTask? {
    val start =
        runCatching { kotlin.time.Instant.parse(activityAt).toEpochMilliseconds() }.getOrNull()
            ?: return null
    return WorkTask(
        id,
        recordDate,
        "Aktivitas",
        note,
        address,
        start = activityAt,
        end = Clock.iso(start + intervalMinutes * 60_000L),
        attachmentUrl = photoUrl,
        status = status,
        fromActivity = true,
    )
}

internal fun allTasks(
    work: WorkRepository,
    performance: PerformanceRepository,
    from: String,
    to: String,
): Flow<List<WorkTask>> =
    combine(performance.tasks(from, to), work.activities(from, to), work.settings()) {
        tasks,
        activities,
        settings ->
        (tasks + activities.mapNotNull { it.asTask(settings.activity.intervalMinutes) })
            .sortedByDescending { Clock.parse(it.start)?.toString() ?: it.recordDate }
    }

class PerformanceViewModel(
    work: WorkRepository,
    performance: PerformanceRepository,
    private val clock: TrustedClock,
) : ViewModel() {
    val month = MutableStateFlow(Clock.dayKey(clock.displayMillis()).take(7))

    val state: StateFlow<PerformanceState?> =
        share(
            month.flatMapLatest { m ->
                combine(
                    work.recap(m, clock),
                    allTasks(work, performance, "$m-01", "$m-31"),
                    performance.rules(Clock.year(m)),
                    performance.lockedMonths().onStart { emit(emptySet()) },
                ) { (recap, _), tasks, rules, locked ->
                    PerformanceState(
                        m,
                        Clock.dayKey(clock.displayMillis()),
                        Performance.month(m, recap, tasks, rules),
                        rules,
                        tasks,
                        m in locked,
                    )
                }
            },
            null,
        )

    fun move(n: Int) {
        month.value = Clock.shiftMonth(month.value, n)
    }
}

data class TasksState(
    val month: String,
    val today: String,
    val tasks: List<WorkTask>,
    val locked: Boolean,
)

class TasksViewModel(
    private val auth: AuthRepository,
    work: WorkRepository,
    performance: PerformanceRepository,
    private val outbox: OutboxRepository,
    private val clock: TrustedClock,
    private val marker: PhotoMarker,
) : ActionViewModel() {
    val attachment = MutableStateFlow<Attachment?>(null)

    fun attach(picked: Attachment) = act { attachment.value = marker.mark(picked) }

    val month = MutableStateFlow(Clock.dayKey(clock.displayMillis()).take(7))
    val today: String
        get() = Clock.dayKey(clock.displayMillis())

    val duties: StateFlow<List<Duty>> = share(performance.duties(), emptyList())
    private val locked = share(performance.lockedMonths(), emptySet())

    val state: StateFlow<TasksState?> =
        share(
            month.flatMapLatest { m ->
                combine(allTasks(work, performance, "$m-01", "$m-31"), locked) { tasks, l ->
                    TasksState(m, today, tasks, m in l)
                }
            },
            null,
        )

    fun move(n: Int) {
        month.value = Clock.shiftMonth(month.value, n)
    }

    fun submit(form: TaskForm, done: (String) -> Unit) = act {
        val profile = (auth.session.value as? Session.Active)?.profile ?: return@act
        Validation.task(form, today, locked.value)?.let { throw UserError(it) }
        val payload =
            Payload.Task(
                form.startDay,
                form.kind,
                form.title.trim(),
                form.note.trim(),
                form.letterNumber.trim(),
                form.start,
                form.end,
            )
        val result = outbox.submit(profile, payload, attachment.value?.bytes)
        done(
            if (result == SendResult.SENT) "Kegiatan terkirim dan menunggu verifikasi."
            else "Kegiatan masuk antrean dan terkirim saat online."
        )
    }

    fun discard(task: WorkTask) = act {
        outbox.discard(task.id)
        messages.emit("Kegiatan dihapus dari antrean.")
    }
}
