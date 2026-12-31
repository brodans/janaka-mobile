package com.janaka.presensi.domain

import kotlin.math.abs
import kotlin.random.Random

enum class Gesture {
    SMILE,
    TURN;

    fun other() = if (this == SMILE) TURN else SMILE
}

/** Satu pembacaan wajah dari kamera. [yaw] dalam derajat, sisanya peluang 0 sampai 1. */
data class FaceSample(
    val id: Int?,
    val yaw: Float,
    val straight: Boolean,
    val smile: Float,
    val leftEye: Float,
    val rightEye: Float,
)

enum class LivenessPrompt {
    SMILE,
    TURN,
    STRAIGHT,
    BLINK,
    DONE,
}

/**
 * Bukti hidup dua langkah: satu gerakan acak, lalu kedipan, oleh wajah yang sama. Gerakan acak
 * membuat rekaman video sulit dipakai; kedipan menolak foto cetak.
 */
class LivenessGate(private val pick: () -> Gesture = { Gesture.entries[Random.nextInt(2)] }) {
    private val blink = BlinkGate()
    private var faceId: Int? = null
    private var gesture = pick()
    private var neutral = false
    private var passed = false
    private var since = -1L

    fun reset() {
        blink.reset()
        faceId = null
        gesture = pick()
        neutral = false
        passed = false
        since = -1
    }

    fun step(f: FaceSample, atMillis: Long): LivenessPrompt {
        if (f.id != faceId) {
            reset()
            faceId = f.id
        }
        if (!passed) {
            if (since < 0) since = atMillis
            if (moved(f)) passed = true
            else {
                // Sebagian wajah sulit terbaca tersenyum atau menoleh; tawarkan gerakan lain.
                if (atMillis - since > SWITCH_AFTER) {
                    gesture = gesture.other()
                    neutral = false
                    since = atMillis
                }
                return if (gesture == Gesture.SMILE) LivenessPrompt.SMILE else LivenessPrompt.TURN
            }
        }
        if (!f.straight) {
            blink.reset()
            return LivenessPrompt.STRAIGHT
        }
        return if (blink.step(f.id, f.leftEye, f.rightEye, atMillis))
            LivenessPrompt.DONE.also { reset() }
        else LivenessPrompt.BLINK
    }

    /** Harus berubah dari keadaan netral, sehingga foto orang tersenyum tidak lolos. */
    private fun moved(f: FaceSample): Boolean =
        when (gesture) {
            Gesture.SMILE -> {
                if (f.smile < 0.45f) neutral = true
                neutral && f.straight && f.smile > 0.75f
            }
            Gesture.TURN -> {
                if (abs(f.yaw) < 10) neutral = true
                neutral && abs(f.yaw) > 20
            }
        }

    private companion object {
        const val SWITCH_AFTER = 8_000L
    }
}
