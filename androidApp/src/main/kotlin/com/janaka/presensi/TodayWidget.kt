package com.janaka.presensi

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.Schedule
import com.janaka.presensi.domain.Session
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.WorkRepository
import com.janaka.presensi.ui.displayMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.context.GlobalContext

/** Widget layar utama. Datanya dari cache, sehingga tetap terisi tanpa internet. */
class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val result = goAsync()
        GlobalContext.get().get<CoroutineScope>().launch {
            try {
                withTimeoutOrNull(9_000) { refresh(context) }
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        suspend fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val widget = ComponentName(context, TodayWidget::class.java)
            if (manager.getAppWidgetIds(widget).isEmpty()) return
            manager.updateAppWidget(widget, views(context))
        }

        private suspend fun views(context: Context): RemoteViews {
            val koin = GlobalContext.get()
            val today = Clock.dayKey(koin.get<TrustedClock>().displayMillis())
            val views = RemoteViews(context.packageName, R.layout.widget_today)
            views.setTextViewText(R.id.widget_date, Clock.longDate(today))
            views.setOnClickPendingIntent(R.id.widget_root, open(context, 10, "home"))
            views.setOnClickPendingIntent(R.id.widget_punch, open(context, 11, "punch"))

            val session =
                withTimeoutOrNull(4_000) {
                    koin.get<AuthRepository>().session.first { it !is Session.Loading }
                }
            if (session !is Session.Active) {
                views.setTextViewText(R.id.widget_shift, "Masuk ke akun untuk melihat presensi")
                views.setTextViewText(R.id.widget_in, "--:--")
                views.setTextViewText(R.id.widget_out, "--:--")
                return views
            }
            val work = koin.get<WorkRepository>()
            val plan =
                withTimeoutOrNull(2_000) { work.schedule().first { it.shifts.isNotEmpty() } }
                    ?.let { Schedule.of(today, it) }
            val row = withTimeoutOrNull(2_000) { work.attendance(today, today).first() }?.get(today)
            val shift = plan?.shift
            views.setTextViewText(
                R.id.widget_shift,
                when {
                    shift != null -> "${shift.name} · ${shift.startTime}–${shift.endTime}"
                    plan != null -> plan.note.ifBlank { "Tidak ada jadwal" }
                    else -> "Buka aplikasi untuk memuat jadwal"
                },
            )
            views.setTextViewText(R.id.widget_in, row?.checkInTime.orEmpty().ifBlank { "--:--" })
            views.setTextViewText(R.id.widget_out, row?.checkOutTime.orEmpty().ifBlank { "--:--" })
            return views
        }

        private fun open(context: Context, code: Int, target: String): PendingIntent =
            PendingIntent.getActivity(
                context,
                code,
                Intent(context, MainActivity::class.java)
                    .putExtra(MainActivity.TARGET, target)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}
