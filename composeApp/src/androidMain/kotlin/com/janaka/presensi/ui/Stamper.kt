package com.janaka.presensi.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import com.janaka.presensi.domain.UserError
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val NAVY = 0xFF071126.toInt()
private const val CREAM = 0xFFF6E7CD.toInt()

/** Mencetak watermark kecil dan permanen. Semua ukuran relatif terhadap sisi pendek 1080. */
internal class Stamper(private val context: Context) {
    suspend fun stamp(jpeg: ByteArray, s: Stamp): ByteArray =
        withContext(Dispatchers.Default) {
            val limit = if (s.below) 1800 else 1440
            val photo =
                decodeImage(jpeg, limit) ?: throw UserError("Foto gagal diproses. Ambil ulang.")
            val out = if (s.below) under(photo, s) else over(photo, s)
            out.toCompactJpeg(if (s.below) ATTACHMENT_BYTES else PHOTO_BYTES)
        }

    /** Panel kecil di sudut kiri bawah, jauh dari wajah. */
    private fun over(photo: Bitmap, s: Stamp): Bitmap {
        val out = photo.copy(Bitmap.Config.ARGB_8888, true)
        val u = minOf(out.width, out.height) / 1080f
        val label = Label(s, u, out.width * 0.78f)
        val margin = 28 * u
        val top = out.height - margin - label.height
        val c = Canvas(out)
        c.drawRoundRect(
            margin,
            top,
            margin + label.width,
            top + label.height,
            24 * u,
            24 * u,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = NAVY
                alpha = 165
            },
        )
        label.draw(c, margin, top)
        return out
    }

    /**
     * Lampiran bisa berupa surat, jadi watermark ditaruh di bawah gambar dan tidak menutup isinya.
     */
    private fun under(photo: Bitmap, s: Stamp): Bitmap {
        val u = minOf(photo.width, photo.height) / 1080f
        val label = Label(s, u, photo.width.toFloat())
        val out = createBitmap(photo.width, photo.height + ceil(label.height).toInt())
        val c = Canvas(out)
        c.drawColor(NAVY)
        c.drawBitmap(photo, 0f, 0f, null)
        label.draw(c, 0f, photo.height.toFloat())
        return out
    }

    private inner class Label(s: Stamp, u: Float, maxWidth: Float) {
        private val pad = 18 * u
        private val gap = 5 * u
        private val logo = 84 * u
        private val textLeft = pad + logo + 16 * u
        private val room = (maxWidth - textLeft - pad).toInt().coerceAtLeast(1)
        private val lines = buildList {
            add(block(s.name, paint(31 * u, Color.WHITE, true), 1))
            add(block(s.time, paint(25 * u, CREAM), 1))
            if (s.place.isNotBlank()) add(block(s.place, paint(25 * u, Color.WHITE), 2))
        }
        private val textHeight = lines.sumOf { it.height } + gap * (lines.size - 1)
        val height = maxOf(logo, textHeight) + pad * 2
        val width =
            textLeft + pad + lines.maxOf { l -> (0 until l.lineCount).maxOf(l::getLineWidth) }

        fun draw(c: Canvas, x: Float, y: Float) {
            c.withTranslation(x, y) {
                ContextCompat.getDrawable(context, R.drawable.stamp_logo)?.apply {
                    val top = ((this@Label.height - logo) / 2).toInt()
                    setBounds(pad.toInt(), top, (pad + logo).toInt(), top + logo.toInt())
                    draw(c)
                }
                var top = (this@Label.height - textHeight) / 2
                lines.forEach { l ->
                    withTranslation(textLeft, top) { l.draw(this) }
                    top += l.height + gap
                }
            }
        }

        private fun paint(size: Float, color: Int, bold: Boolean = false) =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.color = color
                typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setShadowLayer(size * 0.08f, 0f, size * 0.04f, 0x99000000.toInt())
            }

        private fun block(value: String, paint: TextPaint, max: Int) =
            StaticLayout.Builder.obtain(value, 0, value.length, paint, room)
                .setMaxLines(max)
                .setEllipsize(TextUtils.TruncateAt.END)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .build()
    }
}
