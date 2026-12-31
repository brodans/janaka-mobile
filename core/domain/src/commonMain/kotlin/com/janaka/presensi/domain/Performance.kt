package com.janaka.presensi.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.serialization.Serializable

enum class LeaveCategory(val label: String) {
    SAKIT("Izin sakit"),
    KELUARGA("Izin kepentingan keluarga"),
    CUTI("Cuti"),
    LUAR_DAERAH("Penugasan luar daerah"),
    DALAM_DAERAH("Penugasan dalam daerah"),
    DIKLAT("Diklat");

    companion object {
        /** Jenis izin lama belum memiliki kategori, jadi dibaca dari namanya. */
        fun of(category: String, name: String): LeaveCategory {
            entries
                .firstOrNull { it.name == category }
                ?.let {
                    return it
                }
            val s = name.lowercase()
            return when {
                Regex("diklat|pelatihan|bimtek|tugas belajar").containsMatchIn(s) -> DIKLAT
                Regex("dalam (daerah|kota)").containsMatchIn(s) -> DALAM_DAERAH
                Regex("dinas|luar (daerah|kota)|tugas").containsMatchIn(s) -> LUAR_DAERAH
                Regex("cuti|melahirkan").containsMatchIn(s) -> CUTI
                "sakit" in s -> SAKIT
                else -> KELUARGA
            }
        }
    }
}

/** [upTo] null berarti tanpa batas atas. */
@Serializable data class Tier(val upTo: Int?, val percent: Double)

/** Tarif potongan kehadiran yang diisi Admin pada Setting Aplikasi. */
@Serializable
data class Tariff(
    val late: List<Tier> = emptyList(),
    val early: List<Tier> = emptyList(),
    val missingCheckOut: Double = 0.0,
    val absent: Double = 0.0,
    val leave: Map<String, Double> = emptyMap(),
    val iwp: Double = 1.0,
    val bpjs: Double = 4.0,
) {
    val isComplete: Boolean
        get() = late.isNotEmpty() && early.isNotEmpty() && absent > 0

    companion object {
        fun cut(minutes: Int, tiers: List<Tier>): Double {
            if (minutes <= 0) return 0.0
            return (tiers.firstOrNull { it.upTo == null || minutes <= it.upTo }
                    ?: tiers.lastOrNull())
                ?.percent ?: 0.0
        }
    }
}

/** Besaran TPP maksimal untuk jabatan, kelas, dan tipe SKPD pegawai. */
@Serializable data class Allowance(val workload: Long, val achievement: Long)

@Serializable
data class PerformanceRules(
    val tariff: Tariff = Tariff(),
    /** Nama jenis cuti (huruf kecil) ke persen potongan. */
    val leaveScores: Map<String, Double> = emptyMap(),
    /** Id jenis izin ke kategori. */
    val categories: Map<String, String> = emptyMap(),
    val skp: Double? = null,
    /** Bulan `01`–`12` ke potongan hukuman disiplin. */
    val penalties: Map<String, Double> = emptyMap(),
    val allowance: Allowance? = null,
    val taxPercent: Double? = null,
)

/** Kegiatan kerja: isian pegawai atau Admin (`MANUAL`), atau laporan aktivitas (`MOBILE`). */
@Serializable
data class WorkTask(
    val id: String,
    val recordDate: String,
    val kind: String = "Tupoksi",
    val title: String = "",
    val note: String = "",
    val letterNumber: String = "",
    val start: String = "",
    val end: String = "",
    val attachmentUrl: String = "",
    val status: String = "PENDING",
    val reviewedBy: String = "",
    val fromActivity: Boolean = false,
    val userId: String = "",
    val userName: String = "",
    val employeeNumber: String = "",
) {
    val isApproved: Boolean
        get() = status == "APPROVED" || status == "DISETUJUI"
}

/** Tupoksi yang dapat dipilih saat mencatat kinerja. */
@Serializable data class Duty(val id: String, val name: String)

@Serializable
data class CareerEntry(
    val id: String,
    val kind: String,
    val title: String,
    val detail: String,
    val start: String,
    val end: String,
    val letter: String,
)

data class Discipline(
    val late: Double,
    val early: Double,
    val leave: Double,
    val absent: Double,
    val annualLeave: Double,
    /** Paling tinggi 80. */
    val attendance: Double,
    val skp: Double,
    val penalty: Double,
    /** Paling tinggi 20. */
    val skpPart: Double,
    val total: Double,
)

data class ProductiveDay(
    val day: String,
    val target: Int,
    val minutes: Int,
    val titles: List<String>,
) {
    val percent: Double
        get() = if (target == 0) 0.0 else round2(minutes * 100.0 / target)
}

data class Productivity(val days: List<ProductiveDay>) {
    val target = days.sumOf { it.target }
    val minutes = days.sumOf { it.minutes }
    val percent = if (target == 0) 0.0 else round2(minutes * 100.0 / target)
}

data class Tpp(
    val maximum: Allowance,
    val percent: Double,
    val workload: Long,
    val achievement: Long,
    val taxPercent: Double,
    val tax: Long,
    val iwp: Long,
    val bpjs: Long,
) {
    val gross: Long
        get() = workload + achievement

    val net: Long
        get() = max(0, gross - tax - iwp - bpjs)
}

data class MonthPerformance(
    val discipline: Discipline,
    val productivity: Productivity,
    val total: Double,
    val tpp: Tpp?,
)

internal fun round2(v: Double): Double = (v * 100).roundToLong() / 100.0

/** Padanan `hitung.ts` Admin. Hasilnya perkiraan sampai periode diposting. */
object Performance {
    const val DISCIPLINE_WEIGHT = 0.4
    const val PRODUCTIVITY_WEIGHT = 0.6

    /** WEH diisi sebagai `7:30`, jam (`7,5`), atau menit (`450`). */
    fun parseEffective(value: String): Int? {
        val s = value.trim().replace(',', '.')
        Regex("^(\\d{1,2}):(\\d{2})$").find(s)?.let {
            return it.groupValues[1].toInt() * 60 + it.groupValues[2].toInt()
        }
        val n = s.toDoubleOrNull()?.takeIf { it > 0 } ?: return null
        return if (n <= 24) (n * 60).roundToInt() else n.roundToInt()
    }

    fun effectiveMinutes(shift: Shift?): Int {
        if (shift == null) return 0
        val w = Schedule.window(shift)
        return shift.effectiveMinutes ?: (w.end - w.start)
    }

    /** Kehadiran berbobot 80%; SKP dikurangi hukuman disiplin berbobot 20%. */
    fun discipline(recap: MonthRecap, month: String, rules: PerformanceRules): Discipline {
        val t = rules.tariff
        fun category(d: DayRecap) =
            LeaveCategory.of(rules.categories[d.leaveTypeId].orEmpty(), d.leaveType)
        fun leaveCut(d: DayRecap) =
            rules.leaveScores[d.leaveType.trim().lowercase()] ?: t.leave[category(d).name] ?: 0.0
        val onLeave = recap.days.filter { it.status == DayStatus.IZIN }
        val late = recap.days.sumOf { Tariff.cut(it.late, t.late) }
        val early =
            recap.days.sumOf {
                Tariff.cut(it.early, t.early) + if (it.missingCheckOut) t.missingCheckOut else 0.0
            }
        val absent = recap.absent * t.absent
        val annual = onLeave.filter { category(it) == LeaveCategory.CUTI }.sumOf(::leaveCut)
        val other = onLeave.filter { category(it) != LeaveCategory.CUTI }.sumOf(::leaveCut)
        // Tanpa satu pun hari kerja tidak ada kehadiran yang bisa dinilai.
        val attendance =
            if (recap.workDays == 0) 0.0
            else 80 * max(0.0, 100 - late - early - absent - annual - other) / 100
        val skp = rules.skp ?: 0.0
        val penalty = rules.penalties[month.takeLast(2)] ?: 0.0
        val skpPart = 20 * (skp - penalty).coerceIn(0.0, 100.0) / 100
        return Discipline(
            round2(late),
            round2(early),
            round2(other),
            round2(absent),
            round2(annual),
            round2(attendance),
            skp,
            penalty,
            round2(skpPart),
            round2(attendance + skpPart),
        )
    }

    /** Kegiatan yang tumpang tindih hanya dihitung sekali; hasil harian dibatasi WEH. */
    fun productivity(recap: MonthRecap, tasks: List<WorkTask>): Productivity {
        class Span(val from: Int, val to: Int, val title: String)
        val spans = mutableMapOf<String, MutableList<Span>>()
        for (task in tasks) {
            if (!task.isApproved) continue
            val start = Clock.parse(task.start) ?: continue
            val end = Clock.parse(task.end) ?: continue
            if (end <= start) continue
            val firstDay = start.date.toString()
            val lastDay = end.date.toString()
            val startMinute = start.hour * 60 + start.minute
            val gap = (Clock.epochDay(lastDay) - Clock.epochDay(firstDay)).toInt()
            val endMinute = gap * 1440 + end.hour * 60 + end.minute
            val single = endMinute - startMinute < 1440
            for (day in recap.days) {
                val shift = day.shift ?: continue
                if (day.day < firstDay || day.day > lastDay || (single && day.day != firstDay))
                    continue
                val offset = (Clock.epochDay(day.day) - Clock.epochDay(firstDay)).toInt() * 1440
                var from = startMinute - offset
                var to = endMinute - offset
                if (!single) {
                    val w = Schedule.window(shift)
                    from = max(from, w.start)
                    to = min(to, w.end)
                }
                if (to > from)
                    spans
                        .getOrPut(day.day) { mutableListOf() }
                        .add(Span(from, to, task.title.ifBlank { task.note }))
            }
        }
        return Productivity(
            recap.days.map { day ->
                val target = if (day.status == DayStatus.BELUM) 0 else effectiveMinutes(day.shift)
                var minutes = 0
                var edge = Int.MIN_VALUE
                val list = spans[day.day].orEmpty().sortedBy { it.from }
                for (s in list) {
                    minutes += max(0, s.to - max(s.from, edge))
                    edge = max(edge, s.to)
                }
                ProductiveDay(
                    day.day,
                    target,
                    min(target, minutes),
                    list.map { it.title }.filter { it.isNotBlank() }.distinct(),
                )
            }
        )
    }

    fun total(discipline: Double, productivity: Double): Double =
        round2(discipline * DISCIPLINE_WEIGHT + productivity * PRODUCTIVITY_WEIGHT)

    fun tpp(allowance: Allowance, percent: Double, taxPercent: Double, tariff: Tariff): Tpp {
        fun part(amount: Long, p: Double) = (amount * p / 100).roundToLong()
        val workload = part(allowance.workload, percent)
        val achievement = part(allowance.achievement, percent)
        val gross = workload + achievement
        return Tpp(
            allowance,
            percent,
            workload,
            achievement,
            taxPercent,
            part(gross, taxPercent),
            part(gross, tariff.iwp),
            part(gross, tariff.bpjs),
        )
    }

    fun month(
        month: String,
        recap: MonthRecap,
        tasks: List<WorkTask>,
        rules: PerformanceRules,
    ): MonthPerformance {
        val d = discipline(recap, month, rules)
        val p = productivity(recap, tasks)
        val total = total(d.total, p.percent)
        return MonthPerformance(
            d,
            p,
            total,
            rules.allowance?.let { tpp(it, total, rules.taxPercent ?: 0.0, rules.tariff) },
        )
    }
}

object Money {
    fun rupiah(v: Long): String {
        val digits = kotlin.math.abs(v).toString()
        val grouped = digits.reversed().chunked(3).joinToString(".").reversed()
        return (if (v < 0) "-Rp" else "Rp") + grouped
    }

    /** Dua desimal paling banyak, koma sebagai pemisah. */
    fun percent(v: Double): String {
        val cents = (v * 100).roundToLong()
        val whole = cents / 100
        val rest = (cents % 100).toString().padStart(2, '0').trimEnd('0')
        return if (rest.isEmpty()) "$whole%" else "$whole,$rest%"
    }
}

/** Isian kegiatan kerja sebelum dikirim. */
data class TaskForm(
    val kind: String = KINDS.first(),
    val title: String = "",
    val note: String = "",
    val letterNumber: String = "",
    val startDay: String,
    val startTime: String = "08:00",
    val endDay: String,
    val endTime: String = "10:00",
) {
    val start: String
        get() = "${startDay}T$startTime"

    val end: String
        get() = "${endDay}T$endTime"

    /** Lama kegiatan dalam menit; nol atau kurang berarti jamnya terbalik. */
    val minutes: Int
        get() =
            ((Clock.epochDay(endDay) - Clock.epochDay(startDay)) * 1440).toInt() +
                (Clock.toMinutes(endTime) ?: 0) - (Clock.toMinutes(startTime) ?: 0)

    companion object {
        /** Sama dengan pilihan jenis pada dashboard. */
        val KINDS = listOf("Tupoksi", "Non Tupoksi")
    }
}
