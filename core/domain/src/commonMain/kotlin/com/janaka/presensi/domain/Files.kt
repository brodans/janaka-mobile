package com.janaka.presensi.domain

/** Lampiran dan foto yang disimpan di Cloudinary. */
object Files {
    /** Dokumen tidak dapat dikecilkan tanpa merusak isinya, jadi ukurannya dibatasi. */
    const val MAX_PDF = 5 * 1024 * 1024

    private const val UPLOAD = "/image/upload/"

    fun isPdf(bytes: ByteArray): Boolean = bytes.size > 4 && bytes.decodeToString(0, 5) == "%PDF-"

    fun isPdf(url: String): Boolean = url.substringBefore('?').endsWith(".pdf", true)

    /**
     * Halaman [page] sebagai gambar. Berkas PDF-nya sendiri bisa ditolak setelan akun Cloudinary,
     * sedangkan gambar halamannya selalu dapat dibuka.
     */
    fun pdfPage(url: String, page: Int, width: Int): String =
        url.substringBefore('?')
            .replaceFirst(UPLOAD, "${UPLOAD}pg_$page,w_$width,q_auto/")
            .dropLast(4) + ".jpg"

    /** Versi kecil untuk daftar, supaya hemat kuota. Alamat di luar Cloudinary tidak diubah. */
    fun thumb(url: String, width: Int): String =
        if ("res.cloudinary.com" in url && UPLOAD in url)
            url.replaceFirst(UPLOAD, "${UPLOAD}c_limit,w_$width,q_auto/")
        else url

    fun size(bytes: Long): String =
        when {
            bytes >= 1_048_576 -> "${bytes / 1_048_576},${bytes % 1_048_576 * 10 / 1_048_576} MB"
            else -> "${(bytes + 1023) / 1024} KB"
        }
}
