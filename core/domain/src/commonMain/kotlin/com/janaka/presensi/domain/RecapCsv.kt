package com.janaka.presensi.domain

/** Rekap sebulan sebagai CSV yang langsung terbaca Excel berbahasa Indonesia. */
object RecapCsv {
    private val HEAD =
        listOf(
            "Tanggal",
            "Hari",
            "Jadwal",
            "Jam Masuk",
            "Jam Pulang",
            "Status",
            "Terlambat (menit)",
            "Pulang Cepat (menit)",
            "Lama Kerja (menit)",
            "Keterangan",
        )

    fun of(recap: MonthRecap): String {
        val rows =
            recap.days.map { d ->
                listOf(
                    d.day,
                    Clock.weekdayShort(d.day),
                    d.shift?.let { "${it.name} ${it.startTime}-${it.endTime}" }.orEmpty(),
                    d.checkIn,
                    d.checkOut,
                    d.status.label,
                    "${d.late}",
                    "${d.early}",
                    "${d.workMinutes}",
                    d.note,
                )
            }
        // BOM membuat Excel membaca UTF-8, titik koma mengikuti pemisah daftar Indonesia.
        return "\uFEFF" +
            (listOf(HEAD) + rows).joinToString("\r\n", postfix = "\r\n") {
                it.joinToString(";", transform = ::cell)
            }
    }

    /** Isi yang diawali tanda rumus diberi petik supaya tidak dijalankan lembar kerja. */
    internal fun cell(value: String): String {
        val safe = if (value.firstOrNull() in setOf('=', '+', '-', '@', '\t')) "'$value" else value
        return if (safe.any { it == ';' || it == '"' || it == '\n' || it == '\r' })
            "\"" + safe.replace("\"", "\"\"") + "\""
        else safe
    }
}
