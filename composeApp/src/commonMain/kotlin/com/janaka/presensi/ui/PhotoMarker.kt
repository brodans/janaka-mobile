package com.janaka.presensi.ui

import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.Fix
import com.janaka.presensi.domain.Geo
import com.janaka.presensi.domain.LocationSource
import com.janaka.presensi.domain.PunchRules
import com.janaka.presensi.domain.Session
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.UserError
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeoutOrNull

/** `Kamis, 31 Desember 2026 · 10:05:12 WIB` */
fun stampTime(millis: Long): String =
    "${Clock.longDate(Clock.dayKey(millis))} · ${Clock.hhmmss(millis)} WIB"

/** Alamat dari GPS, atau koordinatnya bila alamat belum bisa dicari. */
fun stampPlace(address: String, fix: Fix?): String = address.ifBlank {
    fix?.let { "${Geo.formatCoord(it.latitude)}, ${Geo.formatCoord(it.longitude)}" }.orEmpty()
}

/** Memberi watermark pada foto lampiran izin dan kegiatan kerja. PDF tidak diubah. */
class PhotoMarker(
    private val auth: AuthRepository,
    private val clock: TrustedClock,
    private val location: LocationSource,
    private val platform: Platform,
) {
    suspend fun mark(a: Attachment): Attachment {
        if (a.isPdf) return a
        val name = (auth.session.value as? Session.Active)?.profile?.displayName ?: return a
        val time = stampTime(clock.displayMillis())
        // Foto galeri bisa diambil kapan dan di mana saja, jadi yang dicatat hanya waktu unggahnya.
        val stamp =
            if (a.taken) Stamp(name, time, here(), below = true)
            else Stamp(name, "Diunggah $time", "", below = true)
        val jpeg = platform.stamp(a.bytes, stamp)
        return Attachment(a.name, jpeg, jpeg, taken = a.taken)
    }

    private suspend fun here(): String {
        val fix =
            withTimeoutOrNull(8_000) {
                location.fixes().firstOrNull {
                    it.isMock || it.accuracyMeters <= PunchRules.MAX_ACCURACY
                }
            } ?: return ""
        if (fix.isMock) throw UserError("Lokasi palsu terdeteksi. Matikan aplikasi fake GPS.")
        return stampPlace(location.address(fix.latitude, fix.longitude), fix)
    }
}
