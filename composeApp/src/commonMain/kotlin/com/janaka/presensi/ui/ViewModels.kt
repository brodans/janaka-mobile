@file:OptIn(ExperimentalCoroutinesApi::class)

package com.janaka.presensi.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.janaka.presensi.domain.Activity
import com.janaka.presensi.domain.AppConfig
import com.janaka.presensi.domain.AppSettings
import com.janaka.presensi.domain.Attendance
import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.DayRecap
import com.janaka.presensi.domain.DaySchedule
import com.janaka.presensi.domain.Fix
import com.janaka.presensi.domain.Info
import com.janaka.presensi.domain.LocalStore
import com.janaka.presensi.domain.LocationSource
import com.janaka.presensi.domain.MonthRecap
import com.janaka.presensi.domain.OutboxRepository
import com.janaka.presensi.domain.Payload
import com.janaka.presensi.domain.Permission
import com.janaka.presensi.domain.PermissionType
import com.janaka.presensi.domain.Preferences
import com.janaka.presensi.domain.Profile
import com.janaka.presensi.domain.PunchRules
import com.janaka.presensi.domain.PunchState
import com.janaka.presensi.domain.Recap
import com.janaka.presensi.domain.Schedule
import com.janaka.presensi.domain.ScheduleData
import com.janaka.presensi.domain.SendResult
import com.janaka.presensi.domain.Session
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.UpdateRepository
import com.janaka.presensi.domain.UpdateState
import com.janaka.presensi.domain.UserError
import com.janaka.presensi.domain.Validation
import com.janaka.presensi.domain.WorkRepository
import com.janaka.presensi.domain.Zone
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
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Untuk tampilan saja; presensi selalu memakai [TrustedClock.nowMillis]. */
fun TrustedClock.displayMillis(): Long = nowMillis() ?: kotlin.time.Clock.System.now().toEpochMilliseconds()

fun TrustedClock.ticks(periodMillis: Long): Flow<Long> = flow {
    while (true) {
        emit(displayMillis())
        delay(periodMillis)
    }
}

internal fun <T> ViewModel.share(flow: Flow<T>, initial: T): StateFlow<T> =
    flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

internal fun AuthRepository.profiles(): Flow<Profile> = session.filterIsInstance<Session.Active>().map { it.profile }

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

class AppViewModel(
    private val auth: AuthRepository,
    private val outbox: OutboxRepository,
    private val clock: TrustedClock,
    private val updates: UpdateRepository,
    private val store: LocalStore,
    val config: AppConfig,
) : ActionViewModel() {
    val session = auth.session
    val preferences = store.preferences
    val update = updates.state
    val queue = outbox.items
    val updateDismissed = MutableStateFlow(false)

    init {
        if (store.preferences.value.autoCheckUpdate) viewModelScope.launch { updates.check() }
    }

    /** Dipanggil setiap aplikasi kembali ke depan. */
    fun onForeground() {
        if (session.value !is Session.Active) return
        viewModelScope.launch {
            clock.sync()
            outbox.flush()
        }
    }

    fun login(username: String, password: String) = act { auth.login(username, password) }
    fun logout() = act { auth.logout() }
    fun setPreferences(change: (Preferences) -> Preferences) = store.update(change)
    fun checkUpdate() { updateDismissed.value = false; viewModelScope.launch { updates.check() } }
    fun downloadUpdate() {
        viewModelScope.launch {
            updates.download()
            if (updates.state.value is UpdateState.Ready) installUpdate()
        }
    }

    /** Tanpa izin pasang, pengguna diarahkan ke setelan lalu menekan Pasang lagi. */
    fun installUpdate() = if (updates.canInstall()) updates.install() else updates.openInstallPermission()
    fun retry(id: String) = act { outbox.retry(id) }
    fun discard(id: String) = act { outbox.discard(id) }
}

data class HomeState(
    val profile: Profile,
    val today: String,
    val schedule: DaySchedule,
    val zone: Zone?,
    val punch: PunchState,
    val attendance: Attendance?,
    val recap: MonthRecap,
    val recent: List<DayRecap>,
    val activities: List<Activity>,
    val pendingLeave: Int,
    val settings: AppSettings,
    val greeting: String?,
)

/** Rekap satu bulan dengan perhitungan yang sama untuk Beranda, Riwayat, Jadwal, dan Rekap. */
private fun WorkRepository.recap(month: String, clock: TrustedClock): Flow<Pair<MonthRecap, ScheduleData>> = combine(
    attendance("$month-01", "$month-31"), schedule(), permissions(), exemptions(), clock.ticks(60_000),
) { rows, schedule, permissions, exemptions, now ->
    Recap.month(month, schedule, rows, permissions, exemptions, now) to schedule
}

class HomeViewModel(auth: AuthRepository, work: WorkRepository, private val clock: TrustedClock) : ViewModel() {
    val now = share(clock.ticks(1_000), clock.displayMillis())

    private val day = clock.ticks(5_000).map(Clock::dayKey).distinctUntilChanged()

    val infos = share(work.infos(), emptyList<Info>())

    val state: StateFlow<HomeState?> = share(
        day.flatMapLatest { today ->
            val days = combine(
                work.attendance(Clock.plusDays(today, -7), today), work.activities(today, today), work.permissions(), work.recap(today.take(7), clock),
                work.exemptions(),
            ) { rows, activities, permissions, recap, exemptions -> Days(rows, activities, permissions, recap.first, recap.second, exemptions) }
            combine(auth.profiles(), work.zone(), work.settings(), work.greeting(), days) { profile, zone, settings, greeting, d ->
                val now = clock.displayMillis()
                HomeState(
                    profile, today, Schedule.of(today, d.schedule), zone,
                    PunchRules.state(now, d.schedule) { d.rows[it] }, d.rows[today], d.recap,
                    (1..5).map { Clock.plusDays(today, -it) }.map { Recap.day(it, d.schedule, d.rows[it], d.permissions, d.exemptions, now) },
                    d.activities, d.permissions.count { it.status == "PENDING" || it.status == "QUEUED" }, settings, greeting,
                )
            }
        },
        null,
    )

    private class Days(
        val rows: Map<String, Attendance>, val activities: List<Activity>, val permissions: List<Permission>,
        val recap: MonthRecap, val schedule: ScheduleData, val exemptions: List<com.janaka.presensi.domain.DayExemption>,
    )
}

data class MonthState(
    val month: String, val today: String, val recap: MonthRecap, val rows: Map<String, Attendance>, val activities: List<Activity>,
    val schedule: ScheduleData,
)

class MonthViewModel(auth: AuthRepository, work: WorkRepository, private val clock: TrustedClock, private val platform: Platform) : ActionViewModel() {
    val month = MutableStateFlow(Clock.dayKey(clock.displayMillis()).take(7))
    private val profile = share(auth.profiles(), null)

    val state: StateFlow<MonthState?> = share(
        month.flatMapLatest { m ->
            combine(work.recap(m, clock), work.attendance("$m-01", "$m-31"), work.activities("$m-01", "$m-31")) { (recap, schedule), rows, activities ->
                MonthState(m, Clock.dayKey(clock.displayMillis()), recap, rows, activities, schedule)
            }
        },
        null,
    )

    fun move(n: Int) { month.value = Clock.shiftMonth(month.value, n) }

    fun share() = act {
        val s = state.value ?: return@act
        platform.shareRecap(profile.value ?: return@act, s.month, s.recap)
    }
}

class ActivityViewModel(
    private val auth: AuthRepository, work: WorkRepository, private val outbox: OutboxRepository,
    private val clock: TrustedClock, private val location: LocationSource, private val platform: Platform,
) : ActionViewModel() {
    val settings = share(work.settings(), AppSettings())
    val photo = MutableStateFlow<ByteArray?>(null)
    private var place: Place? = null
    private class Place(val fix: Fix?, val address: String, val atMillis: Long)

    val fix = share(flow<Fix?> { emit(null); location.fixes().collect { emit(it) } }, null)

    fun onPhoto(jpeg: ByteArray) = act {
        val profile = (auth.session.value as? Session.Active)?.profile ?: return@act
        val now = clock.nowMillis() ?: throw UserError("Waktu server belum tersinkron. Sambungkan internet sebentar.")
        val here = fix.value
        validate(here)
        val address = here?.let { location.address(it.latitude, it.longitude) }.orEmpty()
        place = Place(here, address, now)
        photo.value = platform.stamp(
            jpeg,
            Stamp(
                "AKTIVITAS", profile.displayName, profile.employeeNumber, Clock.hhmmss(now), Clock.longDate(Clock.dayKey(now)),
                address, here?.latitude, here?.longitude, profile.unitKerja.ifBlank { profile.instansiName },
            ),
        )
    }

    private fun validate(f: Fix?) {
        if (f?.isMock == true) throw UserError("Lokasi palsu terdeteksi. Matikan aplikasi fake GPS.")
        if (settings.value.activity.requireLocation && (f == null || f.accuracyMeters > PunchRules.MAX_ACCURACY)) {
            throw UserError("Lokasi belum akurat. Tunggu GPS atau pindah ke area terbuka.")
        }
    }

    fun submit(note: String, done: (String) -> Unit) = act {
        val profile = (auth.session.value as? Session.Active)?.profile ?: return@act
        if (note.trim().length < 5) throw UserError("Uraian aktivitas minimal 5 karakter.")
        if (settings.value.activity.requirePhoto && photo.value == null) throw UserError("Foto aktivitas wajib diambil.")
        val p = place ?: run {
            val now = clock.nowMillis() ?: throw UserError("Waktu server belum tersinkron. Sambungkan internet sebentar.")
            val here = fix.value
            validate(here)
            Place(here, here?.let { location.address(it.latitude, it.longitude) }.orEmpty(), now)
        }
        val payload = Payload.Report(Clock.dayKey(p.atMillis), p.atMillis, note.trim(), p.fix, p.address)
        val result = outbox.submit(profile, payload, photo.value)
        done(if (result == SendResult.SENT) "Aktivitas tersimpan." else "Aktivitas masuk antrean dan terkirim saat online.")
    }

    fun retake() { photo.value = null; place = null }
}

class LeaveViewModel(
    private val auth: AuthRepository, private val work: WorkRepository, private val outbox: OutboxRepository, private val clock: TrustedClock,
) : ActionViewModel() {
    val items: StateFlow<List<Permission>?> = share(work.permissions(), null)
    val types = share(work.permissionTypes(), emptyList<PermissionType>())
    val today: String get() = Clock.dayKey(clock.displayMillis())

    fun submit(type: PermissionType?, start: String, end: String, reason: String, attachment: ByteArray?, done: (String) -> Unit) = act {
        val profile = (auth.session.value as? Session.Active)?.profile ?: return@act
        Validation.permission(type, start, end, reason, attachment != null)?.let { throw UserError(it) }
        val clash = items.value.orEmpty().any { it.status in setOf("PENDING", "APPROVED", "QUEUED") && it.startDate <= end && it.endDate >= start }
        if (clash) throw UserError("Sudah ada pengajuan pada tanggal tersebut.")
        val payload = Payload.Leave(type!!.id, type.name, start, end, Clock.dayCount(start, end), reason.trim())
        val result = outbox.submit(profile, payload, attachment)
        done(if (result == SendResult.SENT) "Pengajuan terkirim ke admin." else "Pengajuan masuk antrean dan terkirim saat online.")
    }

    fun cancel(item: Permission) = act {
        if (item.status == "QUEUED" || item.status == "FAILED") outbox.discard(item.id) else work.cancelPermission(item.id)
        messages.emit("Pengajuan dibatalkan.")
    }
}

class ZoneViewModel(work: WorkRepository, private val location: LocationSource) : ViewModel() {
    val zone = share(work.zone().map { Loaded(it) }, null)
    val fix = share(flow<Fix?> { emit(null); location.fixes().collect { emit(it) } }, null)
    fun gpsOn() = location.isEnabled()
    class Loaded(val zone: Zone?)
}

class InfoViewModel(work: WorkRepository, private val store: LocalStore, private val clock: TrustedClock) : ViewModel() {
    val infos: StateFlow<List<Info>?> = share(work.infos(), null)
    val notices = store.notices
    fun markRead() = store.markNoticesRead()
    fun now() = clock.displayMillis()
}

class ProfileViewModel(private val auth: AuthRepository) : ActionViewModel() {
    val profile = share(auth.profiles(), null)
    val photoStatus = share(auth.pendingPhotoStatus(), null)

    fun changePassword(current: String, new: String, repeat: String, done: () -> Unit) = act {
        if (current.isBlank()) throw UserError("Isi kata sandi saat ini.")
        Validation.newPassword(new, repeat)?.let { throw UserError(it) }
        auth.changePassword(current, new)
        messages.emit("Kata sandi berhasil diganti.")
        done()
    }

    fun changeEmail(email: String, done: () -> Unit) = act {
        if (!Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(email.trim())) throw UserError("Alamat email tidak valid.")
        auth.updateContactEmail(email)
        messages.emit("Email kontak tersimpan.")
        done()
    }

    fun submitPhoto(jpeg: ByteArray) = act {
        auth.submitProfilePhoto(jpeg)
        messages.emit("Foto dikirim dan menunggu persetujuan admin.")
    }
}
