package com.janaka.presensi.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

internal fun Bitmap.toJpeg(quality: Int = 88): ByteArray =
    ByteArrayOutputStream().also { compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()

/** Memutar dan mengecilkan dalam satu langkah agar memori puncak tetap rendah. */
internal fun Bitmap.fitted(maxSide: Int, rotation: Int = 0): Bitmap {
    val scale = minOf(1f, maxSide.toFloat() / maxOf(width, height))
    if (scale == 1f && rotation % 360 == 0) return this
    val matrix =
        Matrix().apply {
            postScale(scale, scale)
            postRotate(rotation.toFloat())
        }
    return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
}

/** Null bila berkas bukan gambar. */
internal fun decodeImage(bytes: ByteArray, maxSide: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
    val bitmap =
        BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return null
    return bitmap.fitted(maxSide, ExifInterface(ByteArrayInputStream(bytes)).rotationDegrees)
}
