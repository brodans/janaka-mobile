package com.janaka.presensi.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class LivenessTest {
    private fun face(
        yaw: Float = 0f,
        smile: Float = 0.1f,
        eyes: Float = 0.95f,
        id: Int? = 1,
        straight: Boolean = yaw < 16 && yaw > -16,
    ) = FaceSample(id, yaw, straight, smile, eyes, eyes)

    private fun LivenessGate.run(vararg faces: FaceSample): LivenessPrompt {
        var at = 0L
        return faces.map { step(it, 100L.also { d -> at += d } + at) }.last()
    }

    @Test
    fun smileThenBlinkPasses() {
        val g = LivenessGate { Gesture.SMILE }
        assertEquals(LivenessPrompt.SMILE, g.run(face()))
        assertEquals(LivenessPrompt.BLINK, g.run(face(), face(smile = 0.9f)))
        assertEquals(LivenessPrompt.DONE, g.run(face(eyes = 0.1f), face()))
    }

    @Test
    fun turnMustComeBackBeforeBlink() {
        val g = LivenessGate { Gesture.TURN }
        assertEquals(LivenessPrompt.STRAIGHT, g.run(face(), face(yaw = -25f)))
        assertEquals(LivenessPrompt.DONE, g.run(face(), face(eyes = 0.1f), face()))
    }

    @Test
    fun smilingPhotoNeverPasses() {
        val g = LivenessGate { Gesture.SMILE }
        assertEquals(LivenessPrompt.SMILE, g.run(face(smile = 0.95f), face(smile = 0.95f)))
    }

    @Test
    fun blinkAloneIsNotEnough() {
        val g = LivenessGate { Gesture.TURN }
        assertEquals(LivenessPrompt.TURN, g.run(face(), face(eyes = 0.1f), face()))
    }

    @Test
    fun anotherFaceStartsOver() {
        val g = LivenessGate { Gesture.SMILE }
        g.run(face(), face(smile = 0.9f))
        assertEquals(LivenessPrompt.SMILE, g.run(face(id = 2, eyes = 0.1f), face(id = 2)))
    }

    @Test
    fun gestureChangesWhenStuck() {
        val g = LivenessGate { Gesture.SMILE }
        g.step(face(smile = 0.6f), 0)
        assertEquals(LivenessPrompt.TURN, g.step(face(smile = 0.6f), 9_000))
    }
}
