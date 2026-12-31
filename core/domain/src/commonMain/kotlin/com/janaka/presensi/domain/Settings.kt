package com.janaka.presensi.domain

import kotlinx.serialization.Serializable

/** Dokumen `settings/current` yang diatur Admin. */
@Serializable
data class AppSettings(
    val minVersion: String = "",
    val forceUpdate: Boolean = false,
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "",
    val activity: ActivityConfig = ActivityConfig(),
) {
    fun mustUpdate(current: String) =
        forceUpdate && minVersion.isNotBlank() && Version.isNewer(minVersion, current)
}

@Serializable
data class ActivityConfig(
    val enabled: Boolean = true,
    val intervalMinutes: Int = 120,
    val requirePhoto: Boolean = true,
    val requireLocation: Boolean = true,
    val requireLastBeforeCheckout: Boolean = true,
) {
    /**
     * Presensi pulang butuh aktivitas dalam satu interval terakhir, dihitung dari aktivitas
     * terakhir atau jam masuk.
     */
    fun missingBeforeCheckout(
        checkInMinute: Int,
        activityMinutes: List<Int>,
        nowMinute: Int,
    ): Boolean {
        if (!enabled || !requireLastBeforeCheckout) return false
        val last = (activityMinutes.filter { it in checkInMinute..nowMinute } + checkInMinute).max()
        return nowMinute - last > intervalMinutes
    }
}
