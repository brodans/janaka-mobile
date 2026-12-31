package com.janaka.presensi.domain

import kotlin.math.abs

/**
 * Pembuat QR mode byte, koreksi galat tingkat M, versi 1 sampai 6 (paling banyak 106 byte). Cukup
 * untuk identitas pegawai, sehingga tidak perlu pustaka tambahan.
 */
class QrCode private constructor(val size: Int, private val modules: Array<BooleanArray>) {
    operator fun get(x: Int, y: Int): Boolean = modules[y][x]

    companion object {
        /** Per versi: kode koreksi per blok, lalu jumlah kode data tiap blok. */
        private val BLOCKS =
            listOf(
                10 to listOf(16),
                16 to listOf(28),
                26 to listOf(44),
                18 to listOf(32, 32),
                24 to listOf(43, 43),
                16 to listOf(27, 27, 27, 27),
            )

        fun encode(text: String): QrCode? {
            val bytes = text.encodeToByteArray()
            val version = BLOCKS.indexOfFirst { (_, data) -> data.sum() >= bytes.size + 2 } + 1
            if (version == 0) return null
            val (ecc, layout) = BLOCKS[version - 1]
            return Builder(version).build(interleave(dataWords(bytes, layout.sum()), ecc, layout))
        }

        private fun dataWords(bytes: ByteArray, capacity: Int): IntArray {
            val bits = ArrayList<Boolean>(capacity * 8)
            fun put(value: Int, count: Int) {
                for (i in count - 1 downTo 0) bits += (value shr i) and 1 == 1
            }
            put(4, 4)
            put(bytes.size, 8)
            bytes.forEach { put(it.toInt() and 0xFF, 8) }
            repeat(minOf(4, capacity * 8 - bits.size)) { bits += false }
            while (bits.size % 8 != 0) bits += false
            val words =
                bits
                    .chunked(8)
                    .map { b -> b.fold(0) { a, bit -> (a shl 1) or (if (bit) 1 else 0) } }
                    .toMutableList()
            var pad = 0xEC
            while (words.size < capacity) {
                words += pad
                pad = pad xor (0xEC xor 0x11)
            }
            return words.toIntArray()
        }

        private fun interleave(data: IntArray, ecc: Int, layout: List<Int>): IntArray {
            var at = 0
            val blocks = layout.map { n -> data.copyOfRange(at, at + n).also { at += n } }
            val checks = blocks.map { ReedSolomon.remainder(it, ecc) }
            val out = ArrayList<Int>()
            for (i in 0 until layout.max()) blocks.forEach { if (i < it.size) out += it[i] }
            for (i in 0 until ecc) checks.forEach { out += it[i] }
            return out.toIntArray()
        }
    }

    private object ReedSolomon {
        fun multiply(a: Int, b: Int): Int {
            var z = 0
            for (i in 7 downTo 0) {
                z = (z shl 1) xor ((z ushr 7) * 0x11D)
                z = z xor (((b ushr i) and 1) * a)
            }
            return z
        }

        private fun generator(degree: Int): IntArray {
            val out = IntArray(degree).also { it[degree - 1] = 1 }
            var root = 1
            repeat(degree) {
                for (j in 0 until degree) {
                    out[j] = multiply(out[j], root)
                    if (j + 1 < degree) out[j] = out[j] xor out[j + 1]
                }
                root = multiply(root, 2)
            }
            return out
        }

        fun remainder(data: IntArray, degree: Int): IntArray {
            val gen = generator(degree)
            val out = IntArray(degree)
            for (b in data) {
                val factor = b xor out[0]
                out.copyInto(out, 0, 1, degree)
                out[degree - 1] = 0
                for (i in 0 until degree) out[i] = out[i] xor multiply(gen[i], factor)
            }
            return out
        }
    }

    private class Builder(private val version: Int) {
        val size = version * 4 + 17
        val dark = Array(size) { BooleanArray(size) }
        val fixed = Array(size) { BooleanArray(size) }

        private fun set(x: Int, y: Int, value: Boolean) {
            dark[y][x] = value
            fixed[y][x] = true
        }

        fun build(words: IntArray): QrCode {
            for (i in 0 until size) {
                set(6, i, i % 2 == 0)
                set(i, 6, i % 2 == 0)
            }
            finder(3, 3)
            finder(size - 4, 3)
            finder(3, size - 4)
            if (version > 1) alignment(size - 7, size - 7)
            format(0)
            place(words)
            var best = 0
            var bestScore = Int.MAX_VALUE
            for (mask in 0..7) {
                applyMask(mask)
                format(mask)
                val score = penalty()
                if (score < bestScore) {
                    best = mask
                    bestScore = score
                }
                applyMask(mask)
            }
            applyMask(best)
            format(best)
            return QrCode(size, dark)
        }

        private fun finder(cx: Int, cy: Int) {
            for (dy in -4..4) for (dx in -4..4) {
                val x = cx + dx
                val y = cy + dy
                val d = maxOf(abs(dx), abs(dy))
                if (x in 0 until size && y in 0 until size) set(x, y, d != 2 && d != 4)
            }
        }

        private fun alignment(cx: Int, cy: Int) {
            for (dy in -2..2) for (dx in -2..2) set(cx + dx, cy + dy, maxOf(abs(dx), abs(dy)) != 1)
        }

        /** Tingkat M bernilai 0 pada dua bit teratas. */
        private fun format(mask: Int) {
            var rem = mask
            repeat(10) { rem = (rem shl 1) xor ((rem ushr 9) * 0x537) }
            val bits = ((mask shl 10) or rem) xor 0x5412
            fun bit(i: Int) = (bits ushr i) and 1 == 1
            for (i in 0..5) set(8, i, bit(i))
            set(8, 7, bit(6))
            set(8, 8, bit(7))
            set(7, 8, bit(8))
            for (i in 9..14) set(14 - i, 8, bit(i))
            for (i in 0..7) set(size - 1 - i, 8, bit(i))
            for (i in 8..14) set(8, size - 15 + i, bit(i))
            set(8, size - 8, true)
        }

        private fun place(words: IntArray) {
            var i = 0
            var right = size - 1
            while (right >= 1) {
                if (right == 6) right = 5
                for (v in 0 until size) for (j in 0..1) {
                    val x = right - j
                    val y = if ((right + 1) and 2 == 0) size - 1 - v else v
                    if (!fixed[y][x] && i < words.size * 8) {
                        dark[y][x] = (words[i ushr 3] ushr (7 - (i and 7))) and 1 == 1
                        i++
                    }
                }
                right -= 2
            }
        }

        private fun applyMask(mask: Int) {
            for (y in 0 until size) for (x in 0 until size) {
                if (fixed[y][x]) continue
                val flip =
                    when (mask) {
                        0 -> (x + y) % 2 == 0
                        1 -> y % 2 == 0
                        2 -> x % 3 == 0
                        3 -> (x + y) % 3 == 0
                        4 -> (x / 3 + y / 2) % 2 == 0
                        5 -> x * y % 2 + x * y % 3 == 0
                        6 -> (x * y % 2 + x * y % 3) % 2 == 0
                        else -> ((x + y) % 2 + x * y % 3) % 2 == 0
                    }
                if (flip) dark[y][x] = !dark[y][x]
            }
        }

        private fun penalty(): Int {
            var score = 0
            fun line(get: (Int) -> Boolean) {
                var run = 1
                for (i in 1..size) {
                    if (i < size && get(i) == get(i - 1)) run++
                    else {
                        if (run >= 5) score += run - 2
                        run = 1
                    }
                }
            }
            for (i in 0 until size) {
                line { dark[i][it] }
                line { dark[it][i] }
            }
            for (y in 0 until size - 1) for (x in 0 until size - 1) {
                val c = dark[y][x]
                if (c == dark[y][x + 1] && c == dark[y + 1][x] && c == dark[y + 1][x + 1])
                    score += 3
            }
            val total = dark.sumOf { row -> row.count { it } }
            score += abs(total * 20 - size * size * 10) / (size * size) * 10
            return score
        }
    }
}
