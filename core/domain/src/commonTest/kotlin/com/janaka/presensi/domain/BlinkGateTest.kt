package com.janaka.presensi.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BlinkGateTest {
    private val gate = BlinkGate()

    private fun open(t: Long, id: Int = 1) = gate.step(id, 0.9f, 0.9f, t)

    private fun closed(t: Long, id: Int = 1) = gate.step(id, 0.1f, 0.1f, t)

    @Test
    fun openClosedOpenIsABlink() {
        assertFalse(open(0))
        assertFalse(closed(100))
        assertTrue(open(200))
    }

    @Test
    fun stillPhotoNeverPasses() {
        repeat(100) { assertFalse(open(it * 100L)) }
        gate.reset()
        repeat(100) { assertFalse(closed(it * 100L)) }
    }

    @Test
    fun startingWithClosedEyesIsNotABlink() {
        assertFalse(closed(0))
        assertFalse(open(100))
    }

    @Test
    fun swappingFaceRestarts() {
        open(0)
        closed(100)
        assertFalse(open(200, id = 2))
    }

    @Test
    fun eyesClosedTooLongRestarts() {
        open(0)
        closed(100)
        closed(1_700)
        assertFalse(open(1_800))
    }

    @Test
    fun oneEyeIsNotABlink() {
        open(0)
        assertFalse(gate.step(1, 0.1f, 0.9f, 100))
        assertFalse(open(200))
    }
}
