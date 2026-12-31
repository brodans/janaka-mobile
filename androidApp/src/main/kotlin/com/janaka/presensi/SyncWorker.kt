@file:OptIn(kotlinx.coroutines.FlowPreview::class)

package com.janaka.presensi

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.LocalStore
import com.janaka.presensi.domain.OutboxRepository
import com.janaka.presensi.domain.Session
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.UpdateRepository
import com.janaka.presensi.domain.UpdateState
import com.janaka.presensi.domain.WorkRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** Mengirim antrean, lalu mencari keputusan izin, informasi, dan rilis baru. */
class SyncWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params), KoinComponent {
    private val auth: AuthRepository by inject()
    private val work: WorkRepository by inject()
    private val outbox: OutboxRepository by inject()
    private val clock: TrustedClock by inject()
    private val updates: UpdateRepository by inject()
    private val store: LocalStore by inject()

    override suspend fun doWork(): Result {
        val session = withTimeoutOrNull(20_000) { auth.session.first { it !is Session.Loading } }
        val profile =
            (session as? Session.Active)?.profile
                ?: return if (session == null) Result.retry() else Result.success()
        clock.sync()
        val before = outbox.items.value.filter { it.rejection == null }.map { it.id }.toSet()
        outbox.flush()
        outbox.items.value
            .filter { it.id in before && it.rejection != null }
            .forEach {
                Notifications.post(
                    applicationContext,
                    store,
                    Notifications.INFO,
                    "reject-${it.id}",
                    "Kiriman ditolak",
                    it.rejection.orEmpty(),
                    "outbox",
                )
            }
        val sent = before.count { id -> outbox.items.value.none { it.id == id } }
        if (sent > 0)
            Notifications.post(
                applicationContext,
                store,
                Notifications.INFO,
                "sent-${System.currentTimeMillis()}",
                "$sent kiriman terkirim",
                "Data yang tadi menunggu jaringan sudah diterima server.",
            )
        val waiting = outbox.items.value.any { it.uid == profile.uid && it.rejection == null }

        news(
            "leave-${profile.uid}",
            latest(work.permissions())
                ?.filter { it.status == "APPROVED" || it.status == "REJECTED" }
                ?.map {
                    News(
                        "${it.id}-${it.status}",
                        if (it.status == "APPROVED") "Izin disetujui" else "Izin ditolak",
                        "${it.typeName}, mulai ${it.startDate}",
                    )
                },
        )
        news(
            "info-${profile.uid}",
            latest(work.infos())?.map {
                News(
                    it.id,
                    if (it.jenis == "PANDUAN") "Panduan baru" else "Pengumuman baru",
                    it.judul,
                )
            },
        )
        if (store.preferences.value.autoCheckUpdate) {
            updates.check()
            (updates.state.value as? UpdateState.Available)?.release?.let {
                Notifications.post(
                    applicationContext,
                    store,
                    Notifications.INFO,
                    "update-${it.version}",
                    "JANAKA ${it.version} tersedia",
                    "Buka aplikasi untuk memperbarui.",
                )
            }
        }
        Reminders.reschedule(applicationContext)
        TodayWidget.refresh(applicationContext)
        return if (waiting) Result.retry() else Result.success()
    }

    private class News(val id: String, val title: String, val body: String)

    /** Cache muncul lebih dulu; tunggu sampai data server berhenti berubah. */
    private suspend fun <T> latest(flow: Flow<T>): T? =
        withTimeoutOrNull(15_000) { flow.debounce(3_000).first() }

    /** Pemeriksaan pertama hanya mencatat, supaya data lama tidak membanjiri notifikasi. */
    private fun news(key: String, items: List<News>?) {
        if (items == null) return
        val prefs = applicationContext.getSharedPreferences("janaka_sync", Context.MODE_PRIVATE)
        val known = prefs.getStringSet(key, null)
        if (known != null)
            items
                .filter { it.id !in known }
                .take(5)
                .forEach {
                    Notifications.post(
                        applicationContext,
                        store,
                        Notifications.INFO,
                        "$key-${it.id}",
                        it.title,
                        it.body,
                    )
                }
        prefs.edit().putStringSet(key, known.orEmpty() + items.map { it.id }).apply()
    }

    companion object {
        private val online =
            Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedule(context: Context) {
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(
                    "sync",
                    ExistingPeriodicWorkPolicy.KEEP,
                    PeriodicWorkRequestBuilder<SyncWorker>(1, TimeUnit.HOURS)
                        .setConstraints(online)
                        .build(),
                )
        }

        fun retryWhenOnline(context: Context) {
            WorkManager.getInstance(context)
                .enqueueUniqueWork(
                    "outbox",
                    ExistingWorkPolicy.REPLACE,
                    OneTimeWorkRequestBuilder<SyncWorker>()
                        .setConstraints(online)
                        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                        .build(),
                )
        }
    }
}
