package com.janaka.presensi.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import com.janaka.presensi.domain.Geo
import com.janaka.presensi.domain.UserError
import java.util.concurrent.TimeUnit
import kotlin.math.floor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

private const val NAVY = 0xFF071126.toInt()
private const val GOLD = 0xFFD9B23E.toInt()
private const val TILE = 256

/** Mencetak watermark permanen pada foto. Semua ukuran relatif terhadap lebar 1080. */
internal class Stamper(private val context: Context, http: OkHttpClient) {
    // Peta kecil hanya pelengkap: jaringan lambat tidak boleh menahan presensi.
    private val http = http.newBuilder().callTimeout(4, TimeUnit.SECONDS).build()

    suspend fun stamp(jpeg: ByteArray, s: Stamp): ByteArray =
        withContext(Dispatchers.Default) {
            val photo =
                decodeImage(jpeg, 1440) ?: throw UserError("Foto gagal diproses. Ambil ulang.")
            val map =
                if (s.latitude != null && s.longitude != null) miniMap(s.latitude, s.longitude)
                else null
            val out = photo.copy(Bitmap.Config.ARGB_8888, true)
            draw(Canvas(out), out.width.toFloat(), out.height.toFloat(), s, map)
            out.toCompactJpeg(PHOTO_BYTES)
        }

    private fun text(size: Float, color: Int, bold: Boolean = false) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface =
                Typeface.create(
                    if (bold) "sans-serif-medium" else "sans-serif",
                    if (bold) Typeface.BOLD else Typeface.NORMAL,
                )
            setShadowLayer(size * 0.08f, 0f, size * 0.04f, 0x99000000.toInt())
        }

    private fun block(value: String, paint: TextPaint, width: Int, lines: Int) =
        StaticLayout.Builder.obtain(value, 0, value.length, paint, width)
            .setMaxLines(lines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()

    private fun draw(c: Canvas, w: Float, h: Float, s: Stamp, map: Bitmap?) {
        val u = minOf(w, h) / 1080f
        val pad = 40 * u
        val gap = 12 * u
        val mapSize = if (map != null) 250 * u else 0f
        val textWidth = (w - pad * 2 - if (map != null) mapSize + 28 * u else 0f).toInt()

        val blocks = buildList {
            add(block(s.name, text(38 * u, Color.WHITE, true), textWidth, 1))
            if (s.nip.isNotBlank())
                add(block("NIP ${s.nip}", text(29 * u, Color.WHITE), textWidth, 1))
            if (s.address.isNotBlank())
                add(block(s.address, text(29 * u, Color.WHITE), textWidth, 3))
            if (s.latitude != null && s.longitude != null) {
                add(
                    block(
                        "${Geo.formatCoord(s.latitude)}, ${Geo.formatCoord(s.longitude)}",
                        text(29 * u, GOLD, true),
                        textWidth,
                        1,
                    )
                )
            }
            if (s.detail.isNotBlank())
                add(block(s.detail, text(26 * u, 0xFFE4E9F2.toInt()), textWidth, 2))
        }
        val clock = text(104 * u, Color.WHITE, true)
        val clockHeight = 104 * u
        val body = maxOf(blocks.sumOf { it.height }.toFloat() + gap * (blocks.size - 1), mapSize)
        val top = h - pad - body - 26 * u - clockHeight

        c.drawRect(
            0f,
            top - 150 * u,
            w,
            h,
            Paint().apply {
                shader =
                    LinearGradient(
                        0f,
                        top - 150 * u,
                        0f,
                        h,
                        intArrayOf(0x00071126, 0xB3071126.toInt(), 0xEB071126.toInt()),
                        floatArrayOf(0f, 0.4f, 1f),
                        Shader.TileMode.CLAMP,
                    )
            },
        )
        header(c, w, u, pad, s.title)

        val baseline = top + clockHeight * 0.82f
        c.drawText(s.time, pad, baseline, clock)
        val barX = pad + clock.measureText(s.time) + 26 * u
        c.drawRoundRect(
            barX,
            baseline - 76 * u,
            barX + 7 * u,
            baseline + 4 * u,
            4 * u,
            4 * u,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD },
        )
        c.drawText(
            s.date.substringBefore(", "),
            barX + 28 * u,
            baseline - 42 * u,
            text(36 * u, Color.WHITE, true),
        )
        c.drawText(s.date.substringAfter(", "), barX + 28 * u, baseline, text(32 * u, Color.WHITE))

        var y = h - pad - body
        blocks.forEach { b ->
            c.withTranslation(pad, y) { b.draw(this) }
            y += b.height + gap
        }
        if (map != null) {
            val box = RectF(w - pad - mapSize, h - pad - mapSize, w - pad, h - pad)
            c.withClip(Path().apply { addRoundRect(box, 22 * u, 22 * u, Path.Direction.CW) }) {
                drawBitmap(map, null, box, Paint(Paint.FILTER_BITMAP_FLAG))
            }
            c.drawRoundRect(
                box,
                22 * u,
                22 * u,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 4 * u
                    color = Color.WHITE
                },
            )
        }
    }

    private fun header(c: Canvas, w: Float, u: Float, pad: Float, title: String) {
        val size = 78 * u
        val brand = text(34 * u, Color.WHITE, true).apply { letterSpacing = 0.12f }
        val sub = text(22 * u, GOLD, true).apply { letterSpacing = 0.18f }
        val width = size + 58 * u + maxOf(brand.measureText("JANAKA"), sub.measureText("PRESENSI"))
        val box = RectF(pad, pad, pad + width, pad + size + 20 * u)
        val fill =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = NAVY
                alpha = 205
            }
        c.drawRoundRect(box, 24 * u, 24 * u, fill)
        ContextCompat.getDrawable(context, R.drawable.stamp_logo)?.apply {
            val x = (pad + 12 * u).toInt()
            val y = (pad + 10 * u).toInt()
            setBounds(x, y, x + size.toInt(), y + size.toInt())
            draw(c)
        }
        c.drawText("JANAKA", pad + size + 30 * u, pad + 48 * u, brand)
        c.drawText("PRESENSI", pad + size + 30 * u, pad + 78 * u, sub)

        val label =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 30 * u
                color = NAVY
                typeface = Typeface.DEFAULT_BOLD
            }
        val tw = label.measureText(title)
        val right = RectF(w - pad - tw - 48 * u, pad + 18 * u, w - pad, pad + 80 * u)
        c.drawRoundRect(right, 31 * u, 31 * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD })
        c.drawText(title, right.left + 24 * u, pad + 60 * u, label)
    }

    /** Null saat offline. */
    private suspend fun miniMap(lat: Double, lng: Double): Bitmap? = coroutineScope {
        val zoom = 16
        val side = 320
        val left = Geo.tileX(lng, zoom) * TILE - side / 2
        val top = Geo.tileY(lat, zoom) * TILE - side / 2
        val xs = floor(left / TILE).toInt()..floor((left + side) / TILE).toInt()
        val ys = floor(top / TILE).toInt()..floor((top + side) / TILE).toInt()
        val tiles =
            xs.flatMap { x ->
                    ys.map { y -> async(Dispatchers.IO) { Triple(x, y, tile(zoom, x, y)) } }
                }
                .awaitAll()
        if (tiles.any { it.third == null }) return@coroutineScope null
        val out = createBitmap(side, side)
        val c = Canvas(out)
        tiles.forEach { (x, y, b) ->
            c.drawBitmap(b!!, (x * TILE - left).toFloat(), (y * TILE - top).toFloat(), null)
        }
        val mid = side / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawCircle(mid, mid, 17f, paint.apply { color = Color.WHITE })
        c.drawCircle(mid, mid, 12f, paint.apply { color = 0xFFD43D2A.toInt() })
        c.drawRect(
            0f,
            side - 26f,
            side.toFloat(),
            side.toFloat(),
            paint.apply { color = 0xCCFFFFFF.toInt() },
        )
        c.drawText(
            "© OpenStreetMap",
            10f,
            side - 7f,
            paint.apply {
                color = 0xFF333A48.toInt()
                textSize = 18f
            },
        )
        out
    }

    private fun tile(zoom: Int, x: Int, y: Int): Bitmap? = runCatching {
        val request =
            Request.Builder()
                .url("https://tile.openstreetmap.org/$zoom/$x/$y.png")
                .header("User-Agent", "JANAKA-Presensi")
                .build()
        http.newCall(request).execute().use { res ->
            if (res.isSuccessful)
                res.body.bytes().let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            else null
        }
    }
        .getOrNull()
}
