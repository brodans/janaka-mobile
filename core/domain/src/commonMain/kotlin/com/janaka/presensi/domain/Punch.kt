package com.janaka.presensi.domain

/** Langkah presensi berikutnya yang boleh dilakukan pegawai. */
sealed interface PunchState {
    data class CanCheckIn(val recordDate: String) : PunchState

    data class CanCheckOut(val recordDate: String, val attendance: Attendance) : PunchState

    data class Done(val attendance: Attendance) : PunchState
}

sealed class PunchProblem(val message: String) {
    data object NoZone : PunchProblem("Lokasi kerja Anda belum diatur. Hubungi admin.")

    data object ZoneInactive :
        PunchProblem("Lokasi kerja Anda sedang dinonaktifkan. Hubungi admin.")

    data object Mock :
        PunchProblem("Lokasi palsu terdeteksi. Matikan aplikasi fake GPS, lalu coba lagi.")

    data object StaleFix : PunchProblem("Lokasi sudah kedaluwarsa. Tunggu GPS memperbarui posisi.")

    data class Inaccurate(val meters: Int) :
        PunchProblem(
            "Akurasi GPS $meters m, maksimal ${PunchRules.MAX_ACCURACY} m. Pindah ke area terbuka."
        )

    data class OutOfRange(val distance: Double, val radius: Int) :
        PunchProblem(
            "Anda berada ${Geo.formatDistance(distance)} dari lokasi kerja. Batasnya $radius m."
        )

    data class TooEarly(val what: String, val opens: String) :
        PunchProblem("Presensi $what dibuka pukul $opens.")

    data class TooLate(val what: String, val closed: String) :
        PunchProblem("Presensi $what sudah ditutup pukul $closed.")
}

object PunchRules {
    /** Batas `validAccuracy` pada firestore.rules. */
    const val MAX_ACCURACY = 100
    const val MAX_FIX_AGE_MILLIS = 60_000L

    /** Batas akhir presensi pulang shift malam, dihitung dari jam pulang. */
    private const val OVERNIGHT_GRACE = 6 * 60

    fun state(nowMillis: Long, data: ScheduleData, find: (String) -> Attendance?): PunchState {
        val today = Clock.dayKey(nowMillis)
        val yesterday = Clock.plusDays(today, -1)
        val open =
            find(yesterday)?.takeIf { it.checkInTime.isNotBlank() && it.checkOutTime.isBlank() }
        if (open != null && find(today)?.checkInTime.isNullOrBlank()) {
            val shift = Schedule.of(yesterday, data).shift
            val window = shift?.let(Schedule::window)
            val grace = shift?.checkOutClosesAfter ?: OVERNIGHT_GRACE
            if (
                window?.overnight == true &&
                    Clock.minuteOfDay(nowMillis) + 1440 <= window.end + grace
            ) {
                return PunchState.CanCheckOut(yesterday, open)
            }
        }
        val record = find(today)
        return when {
            record == null || record.checkInTime.isBlank() -> PunchState.CanCheckIn(today)
            record.checkOutTime.isBlank() -> PunchState.CanCheckOut(today, record)
            else -> PunchState.Done(record)
        }
    }

    /** Jendela scan yang diatur Admin pada Jam Kerja. Hari tanpa jadwal tidak dibatasi. */
    fun checkWindow(
        mode: PunchMode,
        recordDate: String,
        shift: Shift?,
        nowMillis: Long,
    ): PunchProblem? {
        if (shift == null) return null
        val w = Schedule.window(shift)
        val now =
            Clock.minuteOfDay(nowMillis) + if (Clock.dayKey(nowMillis) > recordDate) 1440 else 0
        val masuk = mode == PunchMode.IN
        val what = if (masuk) "masuk" else "pulang"
        val center = if (masuk) w.start else w.end
        val before = if (masuk) shift.checkInOpensBefore else shift.checkOutOpensBefore
        val after = if (masuk) shift.checkInClosesAfter else shift.checkOutClosesAfter
        return when {
            before != null && now < center - before ->
                PunchProblem.TooEarly(what, Clock.fromMinutes(center - before))
            after != null && now > center + after ->
                PunchProblem.TooLate(what, Clock.fromMinutes(center + after))
            else -> null
        }
    }

    fun checkLocation(zone: Zone?, fix: Fix, nowElapsedMillis: Long): PunchProblem? {
        if (zone == null) return PunchProblem.NoZone
        if (!zone.isActive) return PunchProblem.ZoneInactive
        if (fix.isMock) return PunchProblem.Mock
        if (nowElapsedMillis - fix.elapsedRealtimeMillis > MAX_FIX_AGE_MILLIS)
            return PunchProblem.StaleFix
        if (!(fix.accuracyMeters > 0 && fix.accuracyMeters <= MAX_ACCURACY)) {
            return PunchProblem.Inaccurate(fix.accuracyMeters.toInt())
        }
        val distance = Geo.distanceTo(zone, fix)
        return if (distance <= zone.radiusMeters) null
        else PunchProblem.OutOfRange(distance, zone.radiusMeters)
    }

    fun checkInStatus(shift: Shift?, minuteOfDay: Int): String =
        if (shift != null && Schedule.lateMinutes(shift, minuteOfDay) > 0) "LATE" else "CHECKED_IN"

    fun checkOutStatus(shift: Shift?, recordDate: String, nowMillis: Long): String {
        val minute =
            Clock.minuteOfDay(nowMillis) + if (Clock.dayKey(nowMillis) > recordDate) 1440 else 0
        return if (shift != null && Schedule.earlyMinutes(shift, minute) > 0) "EARLY_LEAVE"
        else "COMPLETED"
    }

    /** Lompatan yang mustahil ditempuh; ditulis sebagai catatan integritas. */
    fun isImpossibleJump(a: Fix, b: Fix): Boolean {
        val seconds = (b.elapsedRealtimeMillis - a.elapsedRealtimeMillis) / 1000.0
        val distance =
            Geo.distanceMeters(a.latitude, a.longitude, b.latitude, b.longitude) -
                a.accuracyMeters -
                b.accuracyMeters
        return seconds > 0 && distance > 300 && distance / seconds > 70
    }
}
