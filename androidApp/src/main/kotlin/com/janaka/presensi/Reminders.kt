package com.janaka.presensi

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.LocalStore
import com.janaka.presensi.domain.Schedule
import com.janaka.presensi.domain.ScheduleData
import com.janaka.presensi.domain.Session
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.WorkRepository
import com.janaka.presensi.ui.displayMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.context.GlobalContext

/** Hanya satu alarm aktif: pengingat berikutnya. Setelah berbunyi, alarm sesudahnya dipasang. */
object Reminders {
    private const val DAY = "day"
    private const val OUT = "out"
    private val koin
        get() = GlobalContext.get()

    private class Event(val day: String, val out: Boolean, val atMillis: Long)

    private fun nextEvent(data: ScheduleData, now: Long, before: Int): Event? {
        val today = Clock.dayKey(now)
        val midnight =
            now -
                Clock.local(now).let { (it.hour * 3600L + it.minute * 60 + it.second) * 1000 } -
                now % 1000
        return (-1..7)
            .flatMap { n ->
                val day = Clock.plusDays(today, n)
                val shift = Schedule.of(day, data).shift ?: return@flatMap emptyList()
                val w = Schedule.window(shift)
                fun at(minute: Int) = midnight + (n * 1440L + minute) * 60_000
                listOf(Event(day, false, at(w.start - before)), Event(day, true, at(w.end)))
            }
            .filter { it.atMillis > now + 1_000 }
            .minByOrNull { it.atMillis }
    }

    private fun pending(context: Context, event: Event?) =
        PendingIntent.getBroadcast(
            context,
            1,
            Intent(context, ReminderReceiver::class.java)
                .putExtra(DAY, event?.day)
                .putExtra(OUT, event?.out),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    suspend fun reschedule(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val prefs = koin.get<LocalStore>().preferences.value
        val session =
            withTimeoutOrNull(8_000) {
                koin.get<AuthRepository>().session.first { it !is Session.Loading }
            }
        if (!prefs.reminders || session is Session.SignedOut)
            return alarms.cancel(pending(context, null))
        val data =
            withTimeoutOrNull(8_000) {
                koin.get<WorkRepository>().schedule().first { it.shifts.isNotEmpty() }
            } ?: return
        val now = koin.get<TrustedClock>().displayMillis()
        val event = nextEvent(data, now, prefs.reminderMinutes) ?: return
        // Tanpa izin alarm eksak; Android dapat menggesernya beberapa menit saat HP tidur.
        alarms.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + event.atMillis - now,
            pending(context, event),
        )
    }

    suspend fun fire(context: Context, intent: Intent) {
        val day = intent.getStringExtra(DAY) ?: return
        val out = intent.getBooleanExtra(OUT, false)
        val row =
            withTimeoutOrNull(5_000) { koin.get<WorkRepository>().attendance(day, day).first() }
                ?.get(day)
        val store = koin.get<LocalStore>()
        when {
            !out && row?.checkInTime.isNullOrBlank() ->
                Notifications.post(
                    context,
                    store,
                    Notifications.REMINDER,
                    "in-$day",
                    "Waktunya presensi masuk",
                    "Jam kerja mulai ${store.preferences.value.reminderMinutes} menit lagi.",
                )
            out && row != null && row.checkInTime.isNotBlank() && row.checkOutTime.isBlank() ->
                Notifications.post(
                    context,
                    store,
                    Notifications.REMINDER,
                    "out-$day",
                    "Waktunya presensi pulang",
                    "Jam kerja selesai. Jangan lupa presensi pulang.",
                )
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        GlobalContext.get().get<CoroutineScope>().launch {
            try {
                withTimeoutOrNull(9_000) {
                    if (intent.action == null) Reminders.fire(context, intent)
                    Reminders.reschedule(context)
                }
            } finally {
                result.finish()
            }
        }
    }
}
