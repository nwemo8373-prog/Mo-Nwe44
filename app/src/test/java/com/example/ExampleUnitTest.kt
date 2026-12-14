package com.example

import com.example.engine.DemoLibraryCatalog
import com.example.engine.OfflineScriptDirector
import com.example.model.VideoStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `demo catalog has exactly 40 unique 60-second videos`() {
        val videos = DemoLibraryCatalog.allVideos
        assertEquals(40, videos.size)
        assertEquals("negm-anime-001", videos.first().slug)
        assertEquals("negm-film-040", videos.last().slug)
        assertEquals(40, videos.map { it.slug }.distinct().size)
        videos.forEach { demo ->
            assertEquals(60, demo.durationSec)
            assertEquals(60, demo.script.scenes.sumOf { it.durationSec })
            assertTrue(demo.script.characterBible.isNotBlank())
            assertEquals(5, demo.script.scenes.size)
        }
    }

    @Test
    fun `offline script director generates 5 consistent scenes in Arabic and English`() {
        val arScript = OfflineScriptDirector.synthesize(
            idea = "رحلة رسام شاب نحو النجاح",
            style = VideoStyle.PENCIL_ANIME,
            isArabic = true,
            targetDurationSec = 60,
        )
        assertFalse(arScript.isLiveAi)
        assertEquals(5, arScript.scenes.size)
        assertEquals(60, arScript.scenes.sumOf { it.durationSec })
        assertTrue(arScript.characterBible.isNotBlank())

        val enScript = OfflineScriptDirector.synthesize(
            idea = "A quiet journey through orbital space",
            style = VideoStyle.CINEMATIC_ANIME,
            isArabic = false,
            targetDurationSec = 60,
        )
        assertEquals(5, enScript.scenes.size)
        assertEquals(60, enScript.scenes.sumOf { it.durationSec })
        assertTrue(enScript.fullScript.isNotBlank())
    }
}
