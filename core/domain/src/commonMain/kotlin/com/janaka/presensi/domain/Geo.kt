package com.janaka.presensi.domain

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan

object Geo {
    private const val EARTH_RADIUS = 6_371_000.0

    private fun rad(deg: Double) = deg * PI / 180

    /** Rumus dan jari-jari bumi sama dengan Admin dan Cloud Functions. */
    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val a =
            sin(rad(lat2 - lat1) / 2).pow(2) +
                cos(rad(lat1)) * cos(rad(lat2)) * sin(rad(lng2 - lng1) / 2).pow(2)
        return 2 * EARTH_RADIUS * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    fun distanceTo(zone: Zone, fix: Fix) =
        distanceMeters(fix.latitude, fix.longitude, zone.latitude, zone.longitude)

    fun formatDistance(m: Double): String =
        if (m >= 1000) "${(m / 100).roundToInt() / 10.0} km".replace('.', ',')
        else "${m.roundToInt()} m"

    /** Enam desimal tanpa bergantung pada locale perangkat. */
    fun formatCoord(v: Double): String {
        val scaled = kotlin.math.round(kotlin.math.abs(v) * 1_000_000).toLong()
        val sign = if (v < 0 && scaled > 0) "-" else ""
        return "$sign${scaled / 1_000_000}.${(scaled % 1_000_000).toString().padStart(6, '0')}"
    }

    // Proyeksi Web Mercator untuk ubin peta, dalam satuan ubin.
    fun tileX(lng: Double, zoom: Int): Double = (lng + 180) / 360 * (1 shl zoom)

    fun tileY(lat: Double, zoom: Int): Double {
        val r = rad(lat.coerceIn(-85.05, 85.05))
        return (1 - ln(tan(r) + 1 / cos(r)) / PI) / 2 * (1 shl zoom)
    }

    fun lngOf(x: Double, zoom: Int): Double = x / (1 shl zoom) * 360 - 180

    fun latOf(y: Double, zoom: Int): Double = atan(sinh(PI * (1 - 2 * y / (1 shl zoom)))) * 180 / PI

    fun metersPerTile(lat: Double, zoom: Int): Double =
        40_075_016.686 * cos(rad(lat)) / (1 shl zoom)
}
