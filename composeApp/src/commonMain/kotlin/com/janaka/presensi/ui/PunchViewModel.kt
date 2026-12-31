@file:OptIn(kotlinx.coroutines.FlowPreview::class)

package com.janaka.presensi.ui

import androidx.lifecycle.viewModelScope
import com.janaka.presensi.domain.Activity
import com.janaka.presensi.domain.AppConfig
import com.janaka.presensi.domain.AppSettings
import com.janaka.presensi.domain.Attendance
import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.DeviceGuard
import com.janaka.presensi.domain.Fix
import com.janaka.presensi.domain.Geo
import com.janaka.presensi.domain.LocationSource
import com.janaka.presensi.domain.OutboxRepository
import com.janaka.presensi.domain.Payload
import com.janaka.presensi.domain.Profile
import com.janaka.presensi.domain.PunchMode
import com.janaka.presensi.domain.PunchProblem
import com.janaka.presensi.domain.PunchRules
import com.janaka.presensi.domain.PunchState
import com.janaka.presensi.domain.Schedule
import com.janaka.presensi.domain.ScheduleData
import com.janaka.presensi.domain.SendResult
import com.janaka.presensi.domain.Shift
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.UserError
import com.janaka.presensi.domain.WorkRepository
import com.janaka.presensi.domain.Zone
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.plus

sealed interface PunchPhase {
    data object Preparing : PunchPhase

    /** Tidak bisa dilanjutkan dari layar ini. */
    data class Blocked(val message: String, val needsActivity: Boolean = false) : PunchPhase

    data object Camera : PunchPhase

    class Review(val photo: ByteArray, val payload: Payload.Punch) : PunchPhase

    data class Finished(val queued: Boolean, val time: String, val status: String) : PunchPhase
}

data class PunchUi(
    val phase: PunchPhase = PunchPhase.Preparing,
    val mode: PunchMode = PunchMode.IN,
    val now: Long = 0,
    val profile: Profile? = null,
    val zone: Zone? = null,
    val shift: Shift? = null,
    val fix: Fix? = null,
    val address: String = "",
    val problem: String? = null,
    val gpsOff: Boolean = false,
) {
    val ready
        get() = fix != null && problem == null && !gpsOff

    val distance
        get() = zone?.let { z -> fix?.let { Geo.distanceTo(z, it) } }
}

class PunchViewModel(
    private val auth: AuthRepository,
    private val work: WorkRepository,
    private val outbox: OutboxRepository,
    private val clock: TrustedClock,
    private val location: LocationSource,
    private val guard: DeviceGuard,
    private val platform: Platform,
    private val config: AppConfig,
) : ActionViewModel() {
    val ui = MutableStateFlow(PunchUi())
    private var recordDate = ""
    private var lastMockAt = Long.MIN_VALUE / 2
    private var jumped = false
    private var addressFix: Fix? = null
    private var started = false

    private class Work(
        val profile: Profile,
        val zone: Zone?,
        val schedule: ScheduleData,
        val rows: Map<String, Attendance>,
        val settings: AppSettings,
    )

    /** Dipanggil setelah izin kamera dan lokasi diberikan. */
    fun start() {
        if (started) return
        started = true
        viewModelScope.launch { prepare() }
        viewModelScope.launch {
            while (isActive) {
                val off = !location.isEnabled()
                ui.update {
                    it.copy(now = clock.displayMillis(), gpsOff = off, problem = problemOf(it))
                }
                delay(1_000)
            }
        }
        viewModelScope.launch { location.fixes().collect(::onFix) }
    }

    private fun block(message: String, needsActivity: Boolean = false) = ui.update {
        it.copy(phase = PunchPhase.Blocked(message, needsActivity))
    }

    private suspend fun prepare() {
        if (guard.inspect().isEmulator) return block("Presensi tidak bisa dilakukan dari emulator.")
        clock.sync()
        val now =
            clock.nowMillis()
                ?: return block(
                    "Waktu server belum tersinkron sejak HP dinyalakan. Sambungkan internet sebentar, lalu coba lagi."
                )
        val today = Clock.dayKey(now)
        // Cache muncul lebih dulu; tunggu sebentar supaya aturan terbaru dari server yang dipakai.
        val w =
            withTimeoutOrNull(20_000) {
                combine(
                        auth.profiles(),
                        work.zone(),
                        work.schedule(),
                        work.attendance(Clock.plusDays(today, -1), today),
                        work.settings(),
                        ::Work,
                    )
                    .debounce(800)
                    .first()
            }
                ?: return block(
                    "Data presensi belum lengkap di HP ini. Sambungkan internet, lalu coba lagi."
                )

        if (w.settings.mustUpdate(config.versionName)) {
            return block(
                "Presensi membutuhkan versi ${w.settings.minVersion} atau lebih baru. Perbarui aplikasi lewat Pengaturan."
            )
        }
        if (w.profile.boundDeviceId != guard.deviceId)
            return block("HP ini tidak terikat ke akun Anda. Minta admin mereset perangkat.")
        if (w.zone == null) return block(PunchProblem.NoZone.message)
        if (!w.zone.isActive) return block(PunchProblem.ZoneInactive.message)

        val state = PunchRules.state(now, w.schedule) { w.rows[it] }
        val mode =
            when (state) {
                is PunchState.CanCheckIn -> PunchMode.IN.also { recordDate = state.recordDate }
                is PunchState.CanCheckOut -> PunchMode.OUT.also { recordDate = state.recordDate }
                is PunchState.Done ->
                    return block("Presensi masuk dan pulang hari ini sudah lengkap.")
            }
        val shift = Schedule.of(recordDate, w.schedule).shift
        ui.update { it.copy(mode = mode, profile = w.profile, zone = w.zone, shift = shift) }
        PunchRules.checkWindow(mode, recordDate, shift, now)?.let {
            return block(it.message)
        }

        if (state is PunchState.CanCheckOut && missingActivity(w.settings, state, now)) {
            return block("Catat aktivitas terakhir sebelum presensi pulang.", needsActivity = true)
        }
        ui.update { it.copy(phase = PunchPhase.Camera) }
    }

    private suspend fun missingActivity(
        settings: AppSettings,
        state: PunchState.CanCheckOut,
        now: Long,
    ): Boolean {
        val today = Clock.dayKey(now)
        val checkIn = Clock.toMinutes(state.attendance.checkInTime) ?: return false
        val rows: List<Activity> = work.activities(state.recordDate, today).first()
        val minutes = rows.mapNotNull { a ->
            Clock.toMinutes(a.time)?.plus(if (a.recordDate > state.recordDate) 1440 else 0)
        }
        val nowMinute = Clock.minuteOfDay(now) + if (today > state.recordDate) 1440 else 0
        return settings.activity.missingBeforeCheckout(checkIn, minutes, nowMinute)
    }

    private fun onFix(fix: Fix) {
        val before = ui.value.fix
        if (before != null && PunchRules.isImpossibleJump(before, fix)) jumped = true
        if (fix.isMock) lastMockAt = clock.elapsedMillis()
        ui.update { s -> s.copy(fix = fix).let { it.copy(problem = problemOf(it)) } }
        val known = addressFix
        if (
            known == null ||
                Geo.distanceMeters(known.latitude, known.longitude, fix.latitude, fix.longitude) >
                    25
        ) {
            addressFix = fix
            viewModelScope.launch {
                val text = location.address(fix.latitude, fix.longitude)
                if (text.isNotBlank()) ui.update { it.copy(address = text) }
            }
        }
    }

    private fun problemOf(s: PunchUi): String? {
        val fix = s.fix ?: return null
        // Aplikasi fake GPS sering berselang-seling dengan lokasi asli.
        if (clock.elapsedMillis() - lastMockAt < 15_000) return PunchProblem.Mock.message
        return PunchRules.checkLocation(s.zone, fix, clock.elapsedMillis())?.message
    }

    fun onPhoto(jpeg: ByteArray) = act {
        val s = ui.value
        val now = clock.nowMillis() ?: throw UserError("Waktu server belum tersinkron. Coba lagi.")
        problemOf(s)?.let { throw UserError(it) }
        val fix = s.fix ?: throw UserError("Lokasi belum didapat.")
        val zone = s.zone ?: return@act
        val profile = s.profile ?: return@act
        PunchRules.checkWindow(s.mode, recordDate, s.shift, now)?.let {
            throw UserError(it.message)
        }
        val address = s.address.ifBlank { zone.address.ifBlank { zone.name } }
        val distance = Geo.distanceTo(zone, fix)
        val payload =
            Payload.Punch(
                mode = s.mode,
                recordDate = recordDate,
                atMillis = now,
                fix = fix,
                address = address,
                distance = distance,
                zone = zone,
                shiftId = s.shift?.id.orEmpty(),
                shiftName = s.shift?.name.orEmpty(),
                status =
                    if (s.mode == PunchMode.IN)
                        PunchRules.checkInStatus(s.shift, Clock.minuteOfDay(now))
                    else PunchRules.checkOutStatus(s.shift, recordDate, now),
                deviceId = guard.deviceId,
                integrity =
                    (guard.inspect().codes + listOfNotNull("LOCATION_JUMP".takeIf { jumped }))
                        .joinToString(","),
            )
        val stamped =
            platform.stamp(
                jpeg,
                Stamp(
                    if (s.mode == PunchMode.IN) "PRESENSI MASUK" else "PRESENSI PULANG",
                    profile.displayName,
                    profile.employeeNumber,
                    Clock.hhmmss(now),
                    Clock.longDate(Clock.dayKey(now)),
                    address,
                    fix.latitude,
                    fix.longitude,
                    "${zone.name} · ${Geo.formatDistance(distance)} · akurasi ${fix.accuracyMeters.toInt()} m",
                ),
            )
        ui.update { it.copy(phase = PunchPhase.Review(stamped, payload)) }
    }

    fun retake() = ui.update { it.copy(phase = PunchPhase.Camera) }

    fun submit() = act {
        val review = ui.value.phase as? PunchPhase.Review ?: return@act
        val profile = ui.value.profile ?: return@act
        val now = clock.nowMillis()
        if (now == null || now - review.payload.atMillis > 120_000) {
            retake()
            throw UserError("Foto sudah lebih dari 2 menit. Ambil ulang.")
        }
        val result = outbox.submit(profile, review.payload, review.photo)
        ui.update {
            it.copy(
                phase =
                    PunchPhase.Finished(
                        result == SendResult.QUEUED,
                        Clock.hhmm(review.payload.atMillis),
                        review.payload.status,
                    )
            )
        }
    }

    fun openLocationSettings() = platform.openLocationSettings()
}
