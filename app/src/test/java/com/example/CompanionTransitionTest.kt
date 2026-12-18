package com.example

import com.example.ui.components.companionTransitionBeat
import com.example.ui.components.earFlickAmount
import com.example.ui.components.slowBlinkScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionTransitionTest {

    @Test
    fun `starts fully on the old pose and ends fully on the new one`() {
        val start = companionTransitionBeat(0f, 100f, 300f, outgoingIsStanding = false, incomingIsStanding = false)
        assertEquals(1f, start.outgoingAlpha, 0.001f)
        assertEquals(0f, start.incomingAlpha, 0.001f)
        val end = companionTransitionBeat(1f, 100f, 300f, outgoingIsStanding = false, incomingIsStanding = false)
        assertEquals(0f, end.outgoingAlpha, 0.001f)
        assertEquals(0f, end.standingAlpha, 0.001f)
        assertEquals(1f, end.incomingAlpha, 0.001f)
        assertEquals(300f, end.standingX, 0.001f)
    }

    @Test
    fun `walks towards the new spot during the middle act`() {
        val mid = companionTransitionBeat(0.5f, 100f, 300f, outgoingIsStanding = false, incomingIsStanding = false)
        assertEquals(1f, mid.standingAlpha, 0.001f)
        assertTrue(mid.standingX in 150f..250f)
        assertTrue(mid.walkBlend > 0.9f)
        assertEquals(1f, mid.facing, 0f)
        val left = companionTransitionBeat(0.5f, 300f, 100f, outgoingIsStanding = false, incomingIsStanding = false)
        assertEquals(-1f, left.facing, 0f)
    }

    @Test
    fun `no stride when there is nowhere to walk`() {
        val mid = companionTransitionBeat(0.5f, 200f, 200f, outgoingIsStanding = false, incomingIsStanding = false)
        assertEquals(0f, mid.walkBlend, 0.001f)
    }

    @Test
    fun `a standing cat never fades out to nothing`() {
        // Leaving the roaming (standing) pose: the carrier is fully visible from the start.
        for (p in listOf(0f, 0.1f, 0.25f)) {
            val b = companionTransitionBeat(p, 0f, 100f, outgoingIsStanding = true, incomingIsStanding = false)
            assertEquals(1f, b.standingAlpha + b.outgoingAlpha, 0.001f)
        }
        // Arriving at the standing pose: the new pose is fully visible once the walk ends.
        val b = companionTransitionBeat(0.8f, 0f, 100f, outgoingIsStanding = false, incomingIsStanding = true)
        assertEquals(1f, b.incomingAlpha, 0.001f)
    }

    @Test
    fun `ear flicks are brief and slow blinks recover`() {
        var flicking = 0
        for (i in 0 until 1000) if (earFlickAmount(i / 100f, 1) > 0f) flicking++
        assertTrue("ears flick less than 10% of the time", flicking in 1..100)
        assertEquals(1f, slowBlinkScale(5f), 0.001f)
        assertTrue(slowBlinkScale(0.6f) < 0.3f)
    }
}

class CameraShotTest {
    @Test
    fun `every activity has a sane shot`() {
        for (a in com.example.ui.components.AiToyActivity.entries) {
            val shot = com.example.ui.components.cameraShotFor(a)
            assertTrue("$a zoom", shot.zoom in 1f..1.25f)
            assertTrue("$a focus", shot.focusY in 0.5f..1f)
            assertTrue("$a blur", shot.backgroundBlur in 0f..8f)
        }
        // Tall poses stay wide so nothing is cropped.
        assertEquals(1f, com.example.ui.components.cameraShotFor(com.example.ui.components.AiToyActivity.ALARM).zoom, 0f)
    }
}
