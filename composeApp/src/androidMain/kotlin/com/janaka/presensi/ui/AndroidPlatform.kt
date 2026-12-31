package com.janaka.presensi.ui

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.MonthRecap
import com.janaka.presensi.domain.Profile
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

class AndroidPlatform(private val context: Context, http: OkHttpClient) : Platform {
    private val stamper = Stamper(context, http)

    override suspend fun stamp(jpeg: ByteArray, stamp: Stamp) = stamper.stamp(jpeg, stamp)

    private fun start(intent: Intent) {
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure {
                Toast.makeText(context, "Tidak ada aplikasi untuk membukanya", Toast.LENGTH_SHORT)
                    .show()
            }
    }

    /** Tautan berasal dari konten Admin, jadi hanya alamat web yang dibuka. */
    override fun openUrl(url: String) {
        val uri = Uri.parse(url.trim())
        if (uri.scheme?.lowercase() in setOf("https", "http"))
            start(Intent(Intent.ACTION_VIEW, uri))
    }

    override fun openAppSettings() =
        start(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            )
        )

    override fun openLocationSettings() = start(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))

    override fun openNotificationSettings() =
        start(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        )

    override fun openBatterySettings() =
        start(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))

    override fun openDateSettings() = start(Intent(Settings.ACTION_DATE_SETTINGS))

    override fun openMap(latitude: Double, longitude: Double) =
        start(
            Intent(Intent.ACTION_VIEW, Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude"))
        )

    override fun deviceStatus(): DeviceStatus {
        val network = context.getSystemService(ConnectivityManager::class.java)
        val online =
            network
                .getNetworkCapabilities(network.activeNetwork)
                ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        return DeviceStatus(
            model = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
            system = "Android ${Build.VERSION.RELEASE}",
            online = online,
            automaticTime =
                Settings.Global.getInt(context.contentResolver, Settings.Global.AUTO_TIME, 0) == 1,
            notifications = NotificationManagerCompat.from(context).areNotificationsEnabled(),
            batteryUnrestricted =
                context
                    .getSystemService(PowerManager::class.java)
                    .isIgnoringBatteryOptimizations(context.packageName),
            freeMegabytes = context.filesDir.usableSpace / 1_048_576,
        )
    }

    override suspend fun shareText(name: String, mime: String, content: String) =
        share(name, mime) { f -> f.writeText(content) }

    override suspend fun shareRecap(profile: Profile, month: String, recap: MonthRecap) =
        share("Rekap-Presensi-$month.pdf", "application/pdf") { f ->
            val doc = pdf(profile, month, recap)
            f.outputStream().use(doc::writeTo)
            doc.close()
        }

    private suspend fun share(name: String, mime: String, write: (File) -> Unit) {
        val file =
            withContext(Dispatchers.IO) {
                val dir =
                    File(context.cacheDir, "recap").apply {
                        deleteRecursively()
                        mkdirs()
                    }
                File(dir, name).also(write)
            }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send =
            Intent(Intent.ACTION_SEND)
                .setType(mime)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = android.content.ClipData.newRawUri(null, uri)
        start(
            Intent.createChooser(send, "Bagikan rekap")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }

    /** Satu halaman A4: kepala, ringkasan, lalu paling banyak 31 baris hari. */
    private fun pdf(p: Profile, month: String, r: MonthRecap): PdfDocument {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val c = page.canvas
        val text = Paint(Paint.ANTI_ALIAS_FLAG)
        fun put(
            s: String,
            x: Float,
            y: Float,
            size: Float,
            color: Int = 0xFF1A2233.toInt(),
            bold: Boolean = false,
            max: Float = 520f,
        ) {
            text.textSize = size
            text.color = color
            text.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            val n = text.breakText(s, true, max, null)
            c.drawText(if (n < s.length) s.take((n - 1).coerceAtLeast(0)) + "…" else s, x, y, text)
        }
        val fill = Paint()
        fun box(x: Float, y: Float, w: Float, h: Float, color: Int) =
            c.drawRect(x, y, x + w, y + h, fill.apply { this.color = color })

        box(0f, 0f, 595f, 78f, 0xFF0B1A39.toInt())
        box(0f, 78f, 595f, 3f, 0xFFD9B23E.toInt())
        ContextCompat.getDrawable(context, R.drawable.stamp_logo)?.apply {
            setBounds(30, 13, 82, 65)
            draw(c)
        }
        put("JANAKA Presensi", 96f, 36f, 17f, 0xFFFFFFFF.toInt(), true)
        put("Rekap presensi ${Clock.monthName(month)}", 96f, 56f, 11f, 0xFFF1D98A.toInt())

        listOf(
                "Nama" to p.displayName,
                "NIP" to p.employeeNumber,
                "Unit kerja" to
                    listOf(p.unitKerja, p.instansiName)
                        .filter { it.isNotBlank() }
                        .joinToString(", "),
            )
            .forEachIndexed { i, (k, v) ->
                put(k, 30f, 104f + i * 15, 10f, 0xFF667085.toInt())
                put(v.ifBlank { "-" }, 100f, 104f + i * 15, 10f, bold = true, max = 465f)
            }

        val sums =
            listOf(
                "Kehadiran" to "${r.percent}%",
                "Hadir" to "${r.present}",
                "Izin" to "${r.leave}",
                "Kendala" to "${r.exempt}",
                "Alpa" to "${r.absent}",
                "Terlambat" to "${r.lateDays} hari",
                "Jam kerja" to Clock.duration(r.workMinutes),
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
        listOf("Tanggal", "Jadwal", "Masuk", "Pulang", "Terlambat", "Keterangan").forEachIndexed {
            i,
            t ->
            put(t, xs[i] + 4, 208f, 8.5f, 0xFFFFFFFF.toInt(), true, widths[i])
        }
        r.days.forEachIndexed { i, d ->
            val y = 214f + i * 18
            if (i % 2 == 1) box(30f, y, 535f, 18f, 0xFFF7F8FB.toInt())
            listOf(
                    "${Clock.weekdayShort(d.day)}, ${Clock.shortDate(d.day)}",
                    d.shift?.let { "${it.startTime}–${it.endTime}" } ?: "-",
                    d.checkIn.ifBlank { "-" },
                    d.checkOut.ifBlank { "-" },
                    if (d.late > 0) "${d.late} mnt" else "-",
                    d.note.ifBlank { d.status.label },
                )
                .forEachIndexed { n, t -> put(t, xs[n] + 4, y + 12, 8.5f, max = widths[n]) }
        }
        put(
            "Dibuat dari aplikasi JANAKA. Laporan resmi berasal dari dashboard admin.",
            30f,
            812f,
            8f,
            0xFF667085.toInt(),
        )
        doc.finishPage(page)
        return doc
    }
}
