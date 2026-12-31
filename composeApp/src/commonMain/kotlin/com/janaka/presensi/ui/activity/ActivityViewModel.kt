@file:OptIn(ExperimentalCoroutinesApi::class)

package com.janaka.presensi.ui.activity

import com.janaka.presensi.domain.AppSettings
import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.Fix
import com.janaka.presensi.domain.LocationSource
import com.janaka.presensi.domain.OutboxRepository
import com.janaka.presensi.domain.Payload
import com.janaka.presensi.domain.PunchRules
import com.janaka.presensi.domain.SendResult
import com.janaka.presensi.domain.Session
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.UserError
import com.janaka.presensi.domain.WorkRepository
import com.janaka.presensi.ui.ActionViewModel
import com.janaka.presensi.ui.Platform
import com.janaka.presensi.ui.Stamp
import com.janaka.presensi.ui.share
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow

class ActivityViewModel(
    private val auth: AuthRepository,
    work: WorkRepository,
    private val outbox: OutboxRepository,
    private val clock: TrustedClock,
    private val location: LocationSource,
    private val platform: Platform,
) : ActionViewModel() {
    val settings = share(work.settings(), AppSettings())
    val photo = MutableStateFlow<ByteArray?>(null)
    private var place: Place? = null

    private class Place(val fix: Fix?, val address: String, val atMillis: Long)

    val fix =
        share(
            flow<Fix?> {
                emit(null)
                location.fixes().collect { emit(it) }
            },
            null,
        )

    fun onPhoto(jpeg: ByteArray) = act {
        val profile = (auth.session.value as? Session.Active)?.profile ?: return@act
        val now =
            clock.nowMillis()
                ?: throw UserError("Waktu server belum tersinkron. Sambungkan internet sebentar.")
        val here = fix.value
        validate(here)
        val address = here?.let { location.address(it.latitude, it.longitude) }.orEmpty()
        place = Place(here, address, now)
        photo.value =
            platform.stamp(
                jpeg,
                Stamp(
                    "AKTIVITAS",
                    profile.displayName,
                    profile.employeeNumber,
                    Clock.hhmmss(now),
                    Clock.longDate(Clock.dayKey(now)),
                    address,
                    here?.latitude,
                    here?.longitude,
                    profile.unitKerja.ifBlank { profile.instansiName },
                ),
            )
    }

    private fun validate(f: Fix?) {
        if (f?.isMock == true)
            throw UserError("Lokasi palsu terdeteksi. Matikan aplikasi fake GPS.")
        if (
            settings.value.activity.requireLocation &&
                (f == null || f.accuracyMeters > PunchRules.MAX_ACCURACY)
        ) {
            throw UserError("Lokasi belum akurat. Tunggu GPS atau pindah ke area terbuka.")
        }
    }

    fun submit(note: String, done: (String) -> Unit) = act {
        val profile = (auth.session.value as? Session.Active)?.profile ?: return@act
        if (note.trim().length < 5) throw UserError("Uraian aktivitas minimal 5 karakter.")
        if (settings.value.activity.requirePhoto && photo.value == null)
            throw UserError("Foto aktivitas wajib diambil.")
        val p =
            place
                ?: run {
                    val now =
                        clock.nowMillis()
                            ?: throw UserError(
                                "Waktu server belum tersinkron. Sambungkan internet sebentar."
                            )
                    val here = fix.value
                    validate(here)
                    Place(
                        here,
                        here?.let { location.address(it.latitude, it.longitude) }.orEmpty(),
                        now,
                    )
                }
        val payload =
            Payload.Report(Clock.dayKey(p.atMillis), p.atMillis, note.trim(), p.fix, p.address)
        val result = outbox.submit(profile, payload, photo.value)
        done(
            if (result == SendResult.SENT) "Aktivitas tersimpan."
            else "Aktivitas masuk antrean dan terkirim saat online."
        )
    }

    fun retake() {
        photo.value = null
        place = null
    }
}
