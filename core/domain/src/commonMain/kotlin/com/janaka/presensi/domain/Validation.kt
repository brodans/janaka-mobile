package com.janaka.presensi.domain

/** Aturan formulir yang sama dengan firestore.rules, supaya penolakan muncul sebelum dikirim. */
object Validation {
    fun login(username: String, password: String): String? =
        if (username.isBlank() || password.isBlank()) "Username dan kata sandi wajib diisi."
        else null

    fun email(username: String): String =
        username.trim().lowercase().let { if ('@' in it) it else "$it@janaka.id" }

    fun permission(
        type: PermissionType?,
        start: String,
        end: String,
        reason: String,
        hasAttachment: Boolean,
    ): String? {
        if (type == null) return "Pilih jenis izin."
        val days = Clock.dayCount(start, end)
        return when {
            days < 1 -> "Tanggal selesai harus sama atau setelah tanggal mulai."
            days > type.maxDays -> "${type.name} maksimal ${type.maxDays} hari."
            reason.trim().length < 5 -> "Alasan minimal 5 karakter."
            reason.trim().length > 1000 -> "Alasan maksimal 1000 karakter."
            type.requiresAttachment && !hasAttachment -> "Lampiran wajib untuk ${type.name}."
            else -> null
        }
    }

    fun task(f: TaskForm, today: String, lockedMonths: Set<String>): String? =
        when {
            f.title.trim().length < 5 -> "Nama kegiatan minimal 5 karakter."
            f.title.length > 300 -> "Nama kegiatan maksimal 300 karakter."
            f.note.length > 1000 -> "Uraian maksimal 1000 karakter."
            f.startDay > today -> "Kegiatan yang belum terjadi tidak bisa dicatat."
            f.minutes <= 0 -> "Waktu selesai harus setelah waktu mulai."
            f.minutes > 31 * 1440 -> "Satu kegiatan paling lama 31 hari."
            else -> locked(f.startDay, f.end.take(10), lockedMonths)
        }

    /** Data pada periode TPP yang sudah diposting tidak boleh berubah, sama seperti di Admin. */
    fun locked(start: String, end: String, lockedMonths: Set<String>): String? =
        lockedMonths
            .filter { it >= start.take(7) && it <= end.take(7) }
            .minOrNull()
            ?.let { "Periode ${Clock.monthName(it)} sudah dikunci admin." }

    fun pin(value: String): String? =
        when {
            value.length != 6 || value.any { it !in '0'..'9' } -> "PIN harus 6 angka."
            value.toSet().size == 1 || value in "01234567890" || value in "09876543210" ->
                "PIN terlalu mudah ditebak. Pilih angka lain."
            else -> null
        }

    /** Sama dengan syarat `adminSetPassword` di Cloud Functions. */
    fun newPassword(value: String, repeat: String): String? =
        when {
            value.length < 8 -> "Kata sandi minimal 8 karakter."
            value.none { it.isUpperCase() } ||
                value.none { it.isDigit() } ||
                value.none { !it.isLetterOrDigit() && !it.isWhitespace() } ->
                "Kata sandi harus memuat huruf besar, angka, dan simbol."
            value != repeat -> "Ulangi kata sandi dengan isi yang sama."
            else -> null
        }
}

object Version {
    private fun parts(v: String) =
        v.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }

    fun isNewer(candidate: String, current: String): Boolean {
        val a = parts(candidate)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val d = (a.getOrNull(i) ?: 0) - (b.getOrNull(i) ?: 0)
            if (d != 0) return d > 0
        }
        return false
    }
}
