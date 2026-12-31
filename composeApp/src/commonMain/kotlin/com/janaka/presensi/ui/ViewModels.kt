@file:OptIn(ExperimentalCoroutinesApi::class)

package com.janaka.presensi.ui

import androidx.compose.foundation.lazy.items
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.janaka.presensi.domain.AppConfig
import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.LocalStore
import com.janaka.presensi.domain.MonthPoint
import com.janaka.presensi.domain.MonthRecap
import com.janaka.presensi.domain.NetworkMonitor
import com.janaka.presensi.domain.OutboxRepository
import com.janaka.presensi.domain.PinResult
import com.janaka.presensi.domain.Preferences
import com.janaka.presensi.domain.Profile
import com.janaka.presensi.domain.Recap
import com.janaka.presensi.domain.ScheduleData
import com.janaka.presensi.domain.Session
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.UpdateRepository
import com.janaka.presensi.domain.UpdateState
import com.janaka.presensi.domain.UserError
import com.janaka.presensi.domain.WorkRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Untuk tampilan saja; presensi selalu memakai [TrustedClock.nowMillis]. */
fun TrustedClock.displayMillis(): Long =
    nowMillis() ?: kotlin.time.Clock.System.now().toEpochMilliseconds()

fun TrustedClock.ticks(periodMillis: Long): Flow<Long> = flow {
    while (true) {
        emit(displayMillis())
        delay(periodMillis)
    }
}

internal fun <T> ViewModel.share(flow: Flow<T>, initial: T): StateFlow<T> =
    flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

internal fun AuthRepository.profiles(): Flow<Profile> =
    session.filterIsInstance<Session.Active>().map { it.profile }

/** Menjalankan aksi formulir: status sibuk dan pesan kesalahan ditangani di satu tempat. */
open class ActionViewModel : ViewModel() {
    val busy = MutableStateFlow(false)
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 4)

    protected fun act(block: suspend () -> Unit) {
        if (busy.value) return
        busy.value = true
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                messages.emit((e as? UserError)?.message ?: "Terjadi kesalahan. Coba lagi.")
            } finally {
                busy.value = false
            }
        }
    }
}

/** Rekap beberapa bulan sekaligus dari satu kali baca presensi. */
internal fun WorkRepository.recaps(
    months: List<String>,
    clock: TrustedClock,
): Flow<List<MonthPoint>> =
    combine(
        attendance("${months.first()}-01", "${months.last()}-31"),
        schedule(),
        permissions(),
        exemptions(),
    ) { rows, schedule, permissions, exemptions ->
        val now = clock.displayMillis()
        months.map { MonthPoint(it, Recap.month(it, schedule, rows, permissions, exemptions, now)) }
    }

class AppViewModel(
    private val auth: AuthRepository,
    private val outbox: OutboxRepository,
    private val clock: TrustedClock,
    private val updates: UpdateRepository,
    private val store: LocalStore,
    private val platform: Platform,
    monitor: NetworkMonitor,
    val config: AppConfig,
) : ActionViewModel() {
    val session = auth.session
    val preferences = store.preferences
    val update = updates.state
    val queue = outbox.items
    val updateDismissed = MutableStateFlow(false)
    val network = monitor.state

    init {
        if (store.preferences.value.autoCheckUpdate) viewModelScope.launch { updates.check() }
        // Begitu internet kembali, antrean langsung dikirim tanpa menunggu pekerjaan latar.
        viewModelScope.launch {
            network
                .map { it.online }
                .distinctUntilChanged()
                .drop(1)
                .collect { if (it) onForeground() }
        }
    }

    /** Dipanggil setiap aplikasi kembali ke depan. */
    fun onForeground() {
        if (session.value !is Session.Active) return
        viewModelScope.launch {
            clock.sync()
            outbox.flush()
        }
    }

    /**
     * Tarik untuk memuat ulang: waktu server, antrean, dan jeda agar data langsung sempat masuk.
     */
    suspend fun refresh() {
        clock.sync()
        outbox.flush()
        delay(400)
    }

    /** Terkunci sejak aplikasi dibuka sampai PIN atau biometrik dikenali. */
    val locked = MutableStateFlow(store.preferences.value.appLock)
    private var leftAt = 0L

    fun onBackground() {
        leftAt = clock.elapsedMillis()
    }

    fun lockIfAway() {
        if (
            store.preferences.value.appLock &&
                leftAt > 0 &&
                clock.elapsedMillis() - leftAt > LOCK_AFTER
        )
            locked.value = true
    }

    fun unlock() {
        locked.value = false
    }

    fun unlock(pin: String): PinResult =
        store.checkPin(pin).also { if (it is PinResult.Correct) unlock() }

    fun enableLock(pin: String) {
        store.setPin(pin)
        store.update { it.copy(appLock = true) }
    }

    fun disableLock() {
        store.setPin(null)
        store.update { it.copy(appLock = false, biometric = false) }
        unlock()
    }

    private companion object {
        /** Memilih foto atau membuka setelan sebentar tidak mengunci aplikasi. */
        const val LOCK_AFTER = 60_000L
    }

    fun finishOnboarding() = store.update { it.copy(onboarded = true) }

    fun login(username: String, password: String) = act { auth.login(username, password) }

    fun logout() = act {
        auth.logout()
        disableLock()
    }

    fun setPreferences(change: (Preferences) -> Preferences) = store.update(change)

    fun checkUpdate() {
        if (!config.selfUpdate)
            return platform.openUrl(
                "https://play.google.com/store/apps/details?id=com.janaka.presensi"
            )
        updateDismissed.value = false
        viewModelScope.launch { updates.check() }
    }

    fun downloadUpdate() {
        viewModelScope.launch {
            updates.download()
            if (updates.state.value is UpdateState.Ready) installUpdate()
        }
    }

    /** Tanpa izin pasang, pengguna diarahkan ke setelan lalu menekan Pasang lagi. */
    fun installUpdate() =
        if (updates.canInstall()) updates.install() else updates.openInstallPermission()

    fun retry(id: String) = act { outbox.retry(id) }

    fun discard(id: String) = act { outbox.discard(id) }
}

/** Rekap satu bulan dengan perhitungan yang sama untuk Beranda, Riwayat, Jadwal, dan Rekap. */
internal fun WorkRepository.recap(
    month: String,
    clock: TrustedClock,
): Flow<Pair<MonthRecap, ScheduleData>> =
    combine(
        attendance("$month-01", "$month-31"),
        schedule(),
        permissions(),
        exemptions(),
        clock.ticks(60_000),
    ) { rows, schedule, permissions, exemptions, now ->
        Recap.month(month, schedule, rows, permissions, exemptions, now) to schedule
    }
