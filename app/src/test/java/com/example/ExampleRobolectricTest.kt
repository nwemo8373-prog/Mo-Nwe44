package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.core.FirebaseRuntime
import com.example.data.local.StudioJsonCodec
import com.example.engine.AiAudioEngine
import com.example.engine.OfflineScriptDirector
import com.example.engine.VideoRendererEngine
import com.example.model.AspectRatioOption
import com.example.model.AudioConfig
import com.example.model.BgMusicMood
import com.example.model.VideoQuality
import com.example.model.VideoStyle
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.NegmAiStudioTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Keep pinned to 36; Robolectric 4.16.1 does not support API 37
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app name matches NEGM AI and dynamic Firebase lookups do not crash`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("NEGM AI", appName)

        // Should never throw whether google-services.json is present or absent
        FirebaseRuntime.hasGoogleServicesConfig(context)
        FirebaseRuntime.getWebClientId(context)
        FirebaseRuntime.getDatabaseId(context)
        FirebaseRuntime.isFirebaseReady(context)
    }

    @Test
    fun `studio json codec round-trips script and audio config`() {
        val script = OfflineScriptDirector.synthesize(
            idea = "قصة قصيرة عن الأمل",
            style = VideoStyle.PENCIL_ANIME,
            isArabic = true,
            targetDurationSec = 60,
        )
        val encodedScript = StudioJsonCodec.scriptToJson(script)
        val decodedScript = StudioJsonCodec.scriptFromJson(encodedScript)
        assertNotNull(decodedScript)
        assertEquals(script.title, decodedScript!!.title)
        assertEquals(5, decodedScript.scenes.size)

        val audio = AudioConfig(
            bgMusic = BgMusicMood.EPIC_ORCHESTRA,
            musicVolume = 0.42f,
            sfxEnabled = true,
            syncSubtitles = true,
        )
        val decodedAudio = StudioJsonCodec.audioFromJson(StudioJsonCodec.audioToJson(audio))
        assertEquals(BgMusicMood.EPIC_ORCHESTRA, decodedAudio.bgMusic)
        assertEquals(0.42f, decodedAudio.musicVolume, 0.01f)
    }

    @Test
    fun `audio engine synthesizes valid RIFF WAVE file and non-silent PCM`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val audioEngine = AiAudioEngine(context)
        val wavFile = File(context.cacheDir, "test_mix_${System.currentTimeMillis()}.wav")
        try {
            val pcm = audioEngine.synthesizeMusicPcm(
                mood = BgMusicMood.GRAPHITE_LOFI,
                durationSec = 2,
                sampleRate = 22050,
                volume = 0.5f,
                includeSfx = true,
            )
            assertEquals(44100, pcm.size)
            assertTrue("Expected non-zero audio waveform", pcm.any { it != 0.toShort() })

            val out = audioEngine.synthesizeMixedAudioWav(
                outFile = wavFile,
                durationSec = 5,
                config = AudioConfig(bgMusic = BgMusicMood.GRAPHITE_LOFI, sfxEnabled = true),
                sampleRate = 22050,
            )
            assertTrue(out.exists())
            assertTrue(out.length() > 44L)
            val header = out.readBytes().take(4).toByteArray().decodeToString()
            assertEquals("RIFF", header)
        } finally {
            wavFile.delete()
            audioEngine.release()
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `video renderer generates animated pencil anime and cinema preview bitmaps`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val renderer = VideoRendererEngine(context)
        val script = OfflineScriptDirector.synthesize("Test Motion", VideoStyle.PENCIL_ANIME, isArabic = false)

        val (w16, h16) = renderer.resolveDimensions(AspectRatioOption.RATIO_16_9, VideoQuality.HD_720P)
        assertEquals(1280, w16)
        assertEquals(720, h16)
        assertEquals(0, w16 % 16)
        assertEquals(0, h16 % 16)

        val pencilFrame0 = renderer.renderPreviewBitmap(
            style = VideoStyle.PENCIL_ANIME,
            scene = script.scenes.first(),
            frameIdx = 0,
            sceneProgress = 0.1f,
            title = script.title,
            width = 320,
            height = 180,
        )
        val pencilFrame10 = renderer.renderPreviewBitmap(
            style = VideoStyle.PENCIL_ANIME,
            scene = script.scenes.first(),
            frameIdx = 10,
            sceneProgress = 0.6f,
            title = script.title,
            width = 320,
            height = 180,
        )
        assertEquals(320, pencilFrame0.width)
        assertEquals(180, pencilFrame0.height)

        // Verify animation actually changes pixels between frame 0 and frame 10 (not static!)
        var diffCount = 0
        for (x in 0 until 320 step 8) {
            for (y in 0 until 180 step 8) {
                if (pencilFrame0.getPixel(x, y) != pencilFrame10.getPixel(x, y)) {
                    diffCount++
                }
            }
        }
        assertTrue("Expected dynamic animated motion across pencil frames", diffCount > 10)
        pencilFrame0.recycle()
        pencilFrame10.recycle()
    }

    @Test
    fun `dashboard screen renders core studio actions and stats`() {
        composeTestRule.setContent {
            NegmAiStudioTheme {
                DashboardScreen(
                    isArabic = true,
                    projects = emptyList(),
                    downloads = emptyList(),
                    batchProgress = emptyMap(),
                    onOpenStudio = { _, _ -> },
                    onOpenEditor = {},
                    onOpenExplore = {},
                    onOpenProjects = {},
                    onOpenDownloads = {},
                    onOpenEngines = {},
                    onOpenSettings = {},
                    onOpenAdmin = {},
                    onOpenVideo = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hero_create_video_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hero_explore_40_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_admin_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_list").performScrollToNode(hasTestTag("tool_pencil_anime"))
        composeTestRule.onNodeWithTag("tool_pencil_anime").assertIsDisplayed()
    }

    @Test
    fun `auth screen renders without crashing`() {
        composeTestRule.setContent {
            NegmAiStudioTheme {
                AuthScreen(
                    isArabic = false,
                    onToggleLanguage = {},
                    onAuthSuccess = {},
                    onEnterLocalStudio = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("auth_lang_toggle").assertIsDisplayed()
    }
}
