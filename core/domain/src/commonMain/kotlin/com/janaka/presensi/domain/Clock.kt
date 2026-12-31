package com.janaka.presensi.domain

import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

object Clock {
    /** Zona yang sama dipakai Cloud Functions Admin, tidak mengikuti setelan HP. */
    val ZONE = TimeZone.of("Asia/Jakarta")

    private val CLOCK = Regex("^([01]\\d|2[0-3]):([0-5]\\d)(:[0-5]\\d)?$")
    private val ZONED = Regex("T.*[+-]\\d{2}:\\d{2}$")
    private val HARI = listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")
    private val BULAN =
        listOf(
            "Januari",
            "Februari",
            "Maret",
            "April",
            "Mei",
            "Juni",
            "Juli",
            "Agustus",
            "September",
            "Oktober",
            "November",
            "Desember",
        )

    fun local(millis: Long): LocalDateTime =
        Instant.fromEpochMilliseconds(millis).toLocalDateTime(ZONE)

    fun dayKey(millis: Long): String = local(millis).date.toString()

    fun iso(millis: Long): String = Instant.fromEpochMilliseconds(millis).toString()

    fun hhmm(millis: Long): String = local(millis).let { "${p2(it.hour)}:${p2(it.minute)}" }

    fun hhmmss(millis: Long): String =
        local(millis).let { "${p2(it.hour)}:${p2(it.minute)}:${p2(it.second)}" }

    fun minuteOfDay(millis: Long): Int = local(millis).let { it.hour * 60 + it.minute }

    fun toMinutes(hhmm: String?): Int? =
        CLOCK.find(hhmm?.trim().orEmpty())?.let {
            it.groupValues[1].toInt() * 60 + it.groupValues[2].toInt()
        }

    fun fromMinutes(m: Int): String = m.mod(1440).let { "${p2(it / 60)}:${p2(it % 60)}" }

    fun isDayKey(v: String): Boolean = runCatching { LocalDate.parse(v) }.isSuccess

    fun plusDays(day: String, n: Int): String =
        LocalDate.parse(day).plus(n, DateTimeUnit.DAY).toString()

    /** Jumlah hari inklusif; nol bila urutannya terbalik. */
    fun dayCount(start: String, end: String): Int =
        (LocalDate.parse(start).daysUntil(LocalDate.parse(end)) + 1).coerceAtLeast(0)

    fun isoWeekday(day: String): Int = LocalDate.parse(day).dayOfWeek.isoDayNumber

    fun monthDays(month: String): List<String> {
        val first = LocalDate.parse("$month-01")
        return generateSequence(first) { it.plus(1, DateTimeUnit.DAY) }
            .takeWhile { it.month == first.month }
            .map { it.toString() }
            .toList()
    }

    fun shiftMonth(month: String, n: Int): String =
        LocalDate.parse("$month-01").plus(n, DateTimeUnit.MONTH).toString().take(7)

    fun longDate(day: String): String =
        LocalDate.parse(day).let {
            "${HARI[it.dayOfWeek.isoDayNumber - 1]}, ${it.day} ${BULAN[it.month.number - 1]} ${it.year}"
        }

    fun shortDate(day: String): String =
        LocalDate.parse(day).let { "${it.day} ${BULAN[it.month.number - 1].take(3)} ${it.year}" }

    fun monthName(month: String): String =
        LocalDate.parse("$month-01").let { "${BULAN[it.month.number - 1]} ${it.year}" }

    fun weekdayShort(day: String): String = HARI[isoWeekday(day) - 1].take(3)

    /**
     * Admin menyimpan waktu setempat; aplikasi menyimpan ISO dengan zona. Keduanya dibaca di sini.
     */
    fun parse(value: String): LocalDateTime? {
        val v = value.trim()
        if (v.isEmpty()) return null
        return runCatching {
            when {
                v.length == 10 -> LocalDateTime.parse("${v}T00:00")
                v.endsWith("Z") || ZONED.containsMatchIn(v) ->
                    Instant.parse(v).toLocalDateTime(ZONE)
                else -> LocalDateTime.parse(v)
            }
        }
            .getOrNull()
    }

    fun greeting(hour: Int): String =
        when (hour) {
            in 4..10 -> "Selamat pagi"
            in 11..14 -> "Selamat siang"
            in 15..17 -> "Selamat sore"
            else -> "Selamat malam"
        }

    /** Hari sejak 1970, untuk selisih tanpa zona waktu. */
    fun epochDay(day: String): Long = LocalDate.parse(day).toEpochDays()

    fun year(month: String): Int = month.take(4).toInt()

    fun duration(minutes: Int): String =
        when {
            minutes < 60 -> "$minutes mnt"
            minutes % 60 == 0 -> "${minutes / 60} jam"
            else -> "${minutes / 60} jam ${minutes % 60} mnt"
        }

    private fun p2(n: Int) = n.toString().padStart(2, '0')
}
