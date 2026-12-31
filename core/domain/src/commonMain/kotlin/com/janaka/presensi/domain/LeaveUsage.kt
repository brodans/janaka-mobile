package com.janaka.presensi.domain

/**
 * Ringkasan izin yang disetujui. Izin yang melewati pergantian tahun hanya dihitung pada bagian
 * tahunnya.
 */
object LeaveUsage {
    fun byType(items: List<Permission>, year: Int): List<Pair<String, Int>> =
        items
            .filter { it.status == "APPROVED" }
            .mapNotNull { p ->
                daysIn(p, year).takeIf { it > 0 }?.let { p.typeName.ifBlank { "Izin" } to it }
            }
            .groupBy({ it.first }, { it.second })
            .map { (name, days) -> name to days.sum() }
            .sortedByDescending { it.second }

    fun daysIn(p: Permission, year: Int): Int {
        val from = maxOf(p.startDate, "$year-01-01")
        val to = minOf(p.endDate, "$year-12-31")
        return if (from > to) 0 else Clock.dayCount(from, to)
    }

    /** Izin yang sedang atau akan berjalan, paling dekat lebih dulu. */
    fun upcoming(items: List<Permission>, today: String): List<Permission> =
        items.filter { it.status == "APPROVED" && it.endDate >= today }.sortedBy { it.startDate }
}
