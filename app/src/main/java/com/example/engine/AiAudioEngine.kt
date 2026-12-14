package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.model.AudioConfig
import com.example.model.BgMusicMood
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

private const val TAG = "AiAudioEngine"

class AiAudioEngine(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var ttsReady: CompletableDeferred<Boolean>? = null
    private var previewTrack: AudioTrack? = null

    private suspend fun ensureTts(): TextToSpeech? {
        tts?.let { return it }
        val deferred = CompletableDeferred<Boolean>()
        ttsReady = deferred
        return try {
            val engine = TextToSpeech(context.applicationContext) { status ->
                deferred.complete(status == TextToSpeech.SUCCESS)
            }
            val ok = deferred.await()
            if (ok) {
                tts = engine
                engine
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "TextToSpeech unavailable: ${e.message}")
            null
        }
    }

    suspend fun speakPreview(
        text: String,
        config: AudioConfig,
        onDone: () -> Unit = {},
    ): Boolean = withContext(Dispatchers.Main) {
        val engine = ensureTts() ?: return@withContext false
        val locale = Locale.forLanguageTag(config.dialect.localeTag)
        val langResult = engine.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(if (config.dialect.localeTag.startsWith("ar")) Locale("ar") else Locale.US)
        }
        val finalPitch = (config.pitch * config.role.pitchOffset * config.emotion.pitchMult).coerceIn(0.5f, 1.8f)
        val finalRate = (config.speed * config.role.rateOffset * config.emotion.speedMult).coerceIn(0.5f, 2.0f)
        engine.setPitch(finalPitch)
        engine.setSpeechRate(finalRate)

        val utteranceId = "negm_vo_${System.currentTimeMillis()}"
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) {
                if (id == utteranceId) onDone()
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) onDone()
            }
        })
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, config.volume.coerceIn(0f, 1f))
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId) == TextToSpeech.SUCCESS
    }

    fun stopPreview() {
        runCatching { tts?.stop() }
        runCatching {
            previewTrack?.pause()
            previewTrack?.flush()
            previewTrack?.release()
            previewTrack = null
        }
    }

    suspend fun playAmbientMusicPreview(mood: BgMusicMood, durationSec: Int = 5) =
        withContext(Dispatchers.Default) {
            stopMusicOnly()
            if (mood == BgMusicMood.NONE) return@withContext
            val sampleRate = 22050
            val pcm = synthesizeMusicPcm(mood, durationSec.coerceIn(2, 10), sampleRate, volume = 0.45f)
            val bufferSize = pcm.size * 2
            runCatching {
                val track = AudioTrack(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                    bufferSize,
                    AudioTrack.MODE_STATIC,
                    AudioManager.AUDIO_SESSION_ID_GENERATE,
                )
                track.write(pcm, 0, pcm.size)
                track.play()
                previewTrack = track
            }.onFailure {
                Log.w(TAG, "AudioTrack preview failed: ${it.message}")
            }
        }

    private fun stopMusicOnly() {
        runCatching {
            previewTrack?.pause()
            previewTrack?.flush()
            previewTrack?.release()
            previewTrack = null
        }
    }

    fun synthesizeMixedAudioWav(
        outFile: File,
        durationSec: Int,
        config: AudioConfig,
        sampleRate: Int = 44100,
    ): File {
        val pcm = synthesizeMusicPcm(
            mood = config.bgMusic,
            durationSec = durationSec.coerceIn(5, 120),
            sampleRate = sampleRate,
            volume = config.musicVolume.coerceIn(0.1f, 0.8f),
            includeSfx = config.sfxEnabled,
        )
        outFile.parentFile?.mkdirs()
        writeWavFile(outFile, pcm, sampleRate)
        return outFile
    }

    fun synthesizeMusicPcm(
        mood: BgMusicMood,
        durationSec: Int,
        sampleRate: Int = 44100,
        volume: Float = 0.35f,
        includeSfx: Boolean = true,
    ): ShortArray {
        val totalSamples = durationSec * sampleRate
        val out = ShortArray(totalSamples)
        if (mood == BgMusicMood.NONE && !includeSfx) return out

        val chords: Array<DoubleArray> = when (mood) {
            BgMusicMood.GRAPHITE_LOFI -> arrayOf(
                doubleArrayOf(220.0, 261.63, 329.63, 392.0),
                doubleArrayOf(174.61, 220.0, 261.63, 329.63),
                doubleArrayOf(196.0, 246.94, 293.66, 392.0),
                doubleArrayOf(164.81, 196.0, 246.94, 329.63),
            )
            BgMusicMood.EPIC_ORCHESTRA -> arrayOf(
                doubleArrayOf(110.0, 164.81, 220.0, 329.63),
                doubleArrayOf(130.81, 196.0, 261.63, 392.0),
                doubleArrayOf(146.83, 220.0, 293.66, 440.0),
                doubleArrayOf(123.47, 185.0, 246.94, 369.99),
            )
            BgMusicMood.COSMIC_AMBIENT -> arrayOf(
                doubleArrayOf(146.83, 220.0, 277.18, 440.0),
                doubleArrayOf(130.81, 196.0, 246.94, 392.0),
            )
            BgMusicMood.TECH_PULSE -> arrayOf(
                doubleArrayOf(130.81, 196.0, 261.63, 523.25),
                doubleArrayOf(146.83, 220.0, 293.66, 587.33),
            )
            BgMusicMood.NONE -> arrayOf(doubleArrayOf())
        }

        val chordDurSamples = (3.0 * sampleRate).toInt().coerceAtLeast(1)
        val scenePulseSamples = (12.0 * sampleRate).toInt().coerceAtLeast(1)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            var sample = 0.0

            if (mood != BgMusicMood.NONE && chords.isNotEmpty()) {
                val chord = chords[(i / chordDurSamples) % chords.size]
                val posInChord = (i % chordDurSamples).toDouble() / chordDurSamples
                val env = sin(PI * posInChord).coerceAtLeast(0.15)
                val pulse = if (mood == BgMusicMood.TECH_PULSE) {
                    val beat = (t * 2.0) % 1.0
                    exp(-beat * 3.5)
                } else 1.0
                for (freq in chord) {
                    sample += sin(2.0 * PI * freq * t) * 0.22 * env * pulse
                }
            }

            if (includeSfx) {
                val sfxPos = i % scenePulseSamples
                if (sfxPos < (sampleRate * 0.45).toInt()) {
                    val st = sfxPos.toDouble() / sampleRate
                    val sweepFreq = 260.0 + st * 920.0
                    val sfxEnv = exp(-st * 6.5)
                    sample += sin(2.0 * PI * sweepFreq * st) * 0.28 * sfxEnv
                }
            }

            val fadeOut = if (i > totalSamples - sampleRate) {
                (totalSamples - i).toDouble() / sampleRate
            } else 1.0

            val scaled = (sample * volume * fadeOut * 32767.0).toInt().coerceIn(-32767, 32767)
            out[i] = scaled.toShort()
        }
        return out
    }

    private fun writeWavFile(file: File, pcm: ShortArray, sampleRate: Int) {
        val dataBytes = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataBytes)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(dataBytes)
        }.array()

        FileOutputStream(file).use { fos ->
            fos.write(header)
            val byteBuf = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
            pcm.forEach { byteBuf.putShort(it) }
            fos.write(byteBuf.array())
        }
    }

    fun release() {
        stopPreview()
        runCatching { tts?.shutdown() }
        tts = null
    }
}
