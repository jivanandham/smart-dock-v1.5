package com.example

import com.example.ui.components.AiToyActivity
import com.example.ui.components.IDLE_SCENE_MS
import com.example.ui.components.PhotoCatClip
import com.example.ui.components.PhotoProp
import com.example.ui.components.photoSceneFor
import com.example.ui.components.yarnRoll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoSceneTest {
    @Test
    fun busyActivitiesEachLookDifferent() {
        val scenes = listOf(
            AiToyActivity.WORKING, AiToyActivity.BUSY_MEETING, AiToyActivity.EATING, AiToyActivity.GYM,
            AiToyActivity.TIMER, AiToyActivity.PANDORA_TIMER, AiToyActivity.ALARM, AiToyActivity.SLEEPING
        ).map { photoSceneFor(it) }
        assertEquals(scenes.size, scenes.toSet().size)
    }

    @Test
    fun reminderOverridesTheActivity() {
        val s = photoSceneFor(AiToyActivity.WORKING, cue = "WATER")
        assertEquals(PhotoCatClip.EAT, s.clip)
        assertEquals(PhotoProp.WATER, s.prop)
    }

    @Test
    fun idleCatChangesWhatItDoes() {
        val seen = (0L..3L).map { photoSceneFor(AiToyActivity.ROAMING, timeMillis = it * IDLE_SCENE_MS) }.toSet()
        assertEquals(4, seen.size)
        assertEquals(photoSceneFor(AiToyActivity.ROAMING), photoSceneFor(AiToyActivity.ROAMING, timeMillis = 4 * IDLE_SCENE_MS))
    }

    @Test
    fun yarnRollsAwayAndComesBack() {
        assertEquals(0f, yarnRoll(0.5f), 0f)
        assertTrue(yarnRoll(1.1f) > 0.8f)
        assertEquals(0f, yarnRoll(1.7f), 0.01f)
        assertEquals(0f, yarnRoll(5.9f), 0.01f)
    }
}
