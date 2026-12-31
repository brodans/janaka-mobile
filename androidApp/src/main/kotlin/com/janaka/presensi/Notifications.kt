package com.janaka.presensi

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.janaka.presensi.domain.LocalStore
import com.janaka.presensi.domain.Notice

object Notifications {
    const val REMINDER = "reminder"
    const val INFO = "info"

    fun createChannels(context: Context) =
        context
            .getSystemService(NotificationManager::class.java)
            .createNotificationChannels(
                listOf(
                    NotificationChannel(
                        REMINDER,
                        "Pengingat presensi",
                        NotificationManager.IMPORTANCE_HIGH,
                    ),
                    NotificationChannel(
                        INFO,
                        "Izin dan informasi",
                        NotificationManager.IMPORTANCE_DEFAULT,
                    ),
                )
            )

    /** Tercatat di layar Notifikasi walau izin notifikasi sistem ditolak. */
    fun post(
        context: Context,
        store: LocalStore,
        channel: String,
        id: String,
        title: String,
        body: String,
        target: String = if (channel == REMINDER) "punch" else "notices",
    ) {
        if (store.notices.value.any { it.id == id }) return
        store.addNotice(Notice(id, title, body, System.currentTimeMillis()))
        if (
            Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED
        )
            return
        val open =
            PendingIntent.getActivity(
                context,
                target.hashCode(),
                Intent(context, MainActivity::class.java)
                    .putExtra(MainActivity.TARGET, target)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        NotificationManagerCompat.from(context)
            .notify(
                id.hashCode(),
                NotificationCompat.Builder(context, channel)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setColor(0xFFD9B23E.toInt())
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .setCategory(
                        if (channel == REMINDER) NotificationCompat.CATEGORY_REMINDER
                        else NotificationCompat.CATEGORY_STATUS
                    )
                    .setGroup(channel)
                    // Isi izin dan pengumuman tidak tampil di layar terkunci.
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    .apply { if (target == "punch") addAction(0, "Presensi sekarang", open) }
                    .setPriority(
                        if (channel == REMINDER) NotificationCompat.PRIORITY_HIGH
                        else NotificationCompat.PRIORITY_DEFAULT
                    )
                    .build(),
            )
    }
}
