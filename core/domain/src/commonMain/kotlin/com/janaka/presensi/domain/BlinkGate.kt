package com.janaka.presensi.domain

/**
 * Bukti hidup: wajah yang sama harus terlihat membuka, menutup, lalu membuka mata lagi. Foto cetak
 * atau layar diam tidak pernah melewati urutan ini.
 */
class BlinkGate {
    private var faceId: Int? = null
    private var stage = 0
    private var since = 0L

    fun reset() {
        faceId = null
        stage = 0
    }

    /** True tepat saat kedipan selesai. */
    fun step(id: Int?, left: Float, right: Float, atMillis: Long): Boolean {
        if (id != faceId) {
            reset()
            faceId = id
        }
        val open = left > 0.65f && right > 0.65f
        val closed = left < 0.30f && right < 0.30f
        when (stage) {
            0 -> if (open) stage = 1
            1 ->
                if (closed) {
                    stage = 2
                    since = atMillis
                }
            2 ->
                if (open) {
                    reset()
                    return true
                } else if (atMillis - since > 1_500) stage = 0
        }
        return false
    }
}
