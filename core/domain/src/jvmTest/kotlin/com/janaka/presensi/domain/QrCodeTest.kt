package com.janaka.presensi.domain

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Dibaca balik dengan ZXing, pustaka yang dipakai banyak pemindai. */
class QrCodeTest {
    private fun read(qr: QrCode): String {
        val scale = 6
        val side = (qr.size + 8) * scale
        val pixels =
            IntArray(side * side) { i ->
                val x = i % side / scale - 4
                val y = i / side / scale - 4
                if (x in 0 until qr.size && y in 0 until qr.size && qr[x, y]) 0xFF000000.toInt()
                else 0xFFFFFFFF.toInt()
            }
        val hints =
            mapOf(
                DecodeHintType.TRY_HARDER to true,
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
            )
        return QRCodeReader()
            .decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(side, side, pixels))), hints)
            .text
    }

    @Test
    fun everyVersionCanBeScanned() {
        for (length in listOf(1, 14, 15, 26, 27, 42, 43, 62, 63, 84, 85, 106)) {
            val text = (0 until length).joinToString("") { "${(it * 7 + length) % 10}" }
            assertEquals(text, read(assertNotNull(QrCode.encode(text))), "panjang $length")
        }
    }

    @Test
    fun tooLongIsRefused() {
        assertNull(QrCode.encode("9".repeat(107)))
    }
}
