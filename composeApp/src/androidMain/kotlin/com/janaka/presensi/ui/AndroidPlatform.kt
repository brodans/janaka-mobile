package com.janaka.presensi.ui

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.MonthRecap
import com.janaka.presensi.domain.Profile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File

class AndroidPlatform(private val context: Context, http: OkHttpClient) : Platform {
    private val stamper = Stamper(context, http)

    override suspend fun stamp(jpeg: ByteArray, stamp: Stamp) = stamper.stamp(jpeg, stamp)

    private fun start(intent: Intent) {
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { Toast.makeText(context, "Tidak ada aplikasi untuk membukanya", Toast.LENGTH_SHORT).show() }
    }

    /** Tautan berasal dari konten Admin, jadi hanya alamat web yang dibuka. */
    override fun openUrl(url: String) {
        val uri = Uri.parse(url.trim())
        if (uri.scheme?.lowercase() in setOf("https", "http")) start(Intent(Intent.ACTION_VIEW, uri))
    }

    override fun openAppSettings() = start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
    override fun openLocationSettings() = start(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))

    override suspend fun shareRecap(profile: Profile, month: String, recap: MonthRecap) {
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "recap").apply { deleteRecursively(); mkdirs() }
            File(dir, "Rekap-Presensi-$month.pdf").also { f ->
                val doc = pdf(profile, month, recap)
                f.outputStream().use(doc::writeTo)
                doc.close()
            }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = android.content.ClipData.newRawUri(null, uri)
        start(Intent.createChooser(send, "Bagikan rekap").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    /** Satu halaman A4: kepala, ringkasan, lalu paling banyak 31 baris hari. */
    private fun pdf(p: Profile, month: String, r: MonthRecap): PdfDocument {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val c = page.canvas
        val text = Paint(Paint.ANTI_ALIAS_FLAG)
        fun put(s: String, x: Float, y: Float, size: Float, color: Int = 0xFF1A2233.toInt(), bold: Boolean = false, max: Float = 520f) {
            text.textSize = size
            text.color = color
            text.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            val n = text.breakText(s, true, max, null)
            c.drawText(if (n < s.length) s.take((n - 1).coerceAtLeast(0)) + "…" else s, x, y, text)
        }
        val fill = Paint()
        fun box(x: Float, y: Float, w: Float, h: Float, color: Int) = c.drawRect(x, y, x + w, y + h, fill.apply { this.color = color })

        box(0f, 0f, 595f, 78f, 0xFF0B1A39.toInt())
        box(0f, 78f, 595f, 3f, 0xFFD9B23E.toInt())
        ContextCompat.getDrawable(context, R.drawable.stamp_logo)?.apply { setBounds(30, 13, 82, 65); draw(c) }
        put("JANAKA Presensi", 96f, 36f, 17f, 0xFFFFFFFF.toInt(), true)
        put("Rekap presensi ${Clock.monthName(month)}", 96f, 56f, 11f, 0xFFF1D98A.toInt())

        listOf("Nama" to p.displayName, "NIP" to p.employeeNumber, "Unit kerja" to listOf(p.unitKerja, p.instansiName).filter { it.isNotBlank() }.joinToString(", "))
            .forEachIndexed { i, (k, v) -> put(k, 30f, 104f + i * 15, 10f, 0xFF667085.toInt()); put(v.ifBlank { "-" }, 100f, 104f + i * 15, 10f, bold = true, max = 465f) }

        val sums = listOf(
            "Kehadiran" to "${r.percent}%", "Hadir" to "${r.present}", "Izin" to "${r.leave}", "Kendala" to "${r.exempt}", "Alpa" to "${r.absent}",
            "Terlambat" to "${r.lateDays} hari", "Jam kerja" to Clock.duration(r.workMinutes),
        )
        sums.forEachIndexed { i, (k, v) ->
            val x = 30f + i * 77
            box(x, 148f, 72f, 36f, 0xFFF2F4F8.toInt())
            put(v, x + 6, 163f, 10f, bold = true, max = 62f)
            put(k, x + 6, 177f, 8f, 0xFF667085.toInt(), max = 62f)
        }

        val xs = listOf(30f, 130f, 235f, 285f, 335f, 390f)
        val widths = listOf(96f, 100f, 46f, 46f, 50f, 172f)
        box(30f, 196f, 535f, 18f, 0xFF0B1A39.toInt())
        listOf("Tanggal", "Jadwal", "Masuk", "Pulang", "Terlambat", "Keterangan").forEachIndexed { i, t -> put(t, xs[i] + 4, 208f, 8.5f, 0xFFFFFFFF.toInt(), true, widths[i]) }
        r.days.forEachIndexed { i, d ->
            val y = 214f + i * 18
            if (i % 2 == 1) box(30f, y, 535f, 18f, 0xFFF7F8FB.toInt())
            listOf(
                "${Clock.weekdayShort(d.day)}, ${Clock.shortDate(d.day)}", d.shift?.let { "${it.startTime}–${it.endTime}" } ?: "-",
                d.checkIn.ifBlank { "-" }, d.checkOut.ifBlank { "-" }, if (d.late > 0) "${d.late} mnt" else "-", d.note.ifBlank { d.status.label },
            ).forEachIndexed { n, t -> put(t, xs[n] + 4, y + 12, 8.5f, max = widths[n]) }
        }
        put("Dibuat dari aplikasi JANAKA. Laporan resmi berasal dari dashboard admin.", 30f, 812f, 8f, 0xFF667085.toInt())
        doc.finishPage(page)
        return doc
    }
}
