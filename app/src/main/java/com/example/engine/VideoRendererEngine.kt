package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import com.example.model.AspectRatioOption
import com.example.model.AudioConfig
import com.example.model.GeneratedScript
import com.example.model.ScriptScene
import com.example.model.TransitionType
import com.example.model.VideoQuality
import com.example.model.VideoStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val TAG = "VideoRendererEngine"

data class RenderConfig(
    val slug: String,
    val script: GeneratedScript,
    val style: VideoStyle,
    val aspectRatio: AspectRatioOption,
    val quality: VideoQuality,
    val audioConfig: AudioConfig,
    val fps: Int = 18,
    val exportSecondsCap: Int = 18,
)

class VideoRendererEngine(private val context: Context) {

    fun resolveDimensions(aspect: AspectRatioOption, quality: VideoQuality): Pair<Int, Int> {
        val raw = when (aspect) {
            AspectRatioOption.RATIO_16_9 -> when (quality) {
                VideoQuality.HD_720P -> 1280 to 720
                VideoQuality.FHD_1080P -> 1920 to 1080
                VideoQuality.UHD_4K -> 1920 to 1080 // Safe encoder cap on mobile hardware
            }
            AspectRatioOption.RATIO_9_16 -> when (quality) {
                VideoQuality.HD_720P -> 720 to 1280
                VideoQuality.FHD_1080P -> 1080 to 1920
                VideoQuality.UHD_4K -> 1080 to 1920
            }
            AspectRatioOption.RATIO_1_1 -> when (quality) {
                VideoQuality.HD_720P -> 720 to 720
                VideoQuality.FHD_1080P -> 1080 to 1080
                VideoQuality.UHD_4K -> 1080 to 1080
            }
        }
        // Align to 16px macroblock boundaries for strict hardware H.264 encoders
        val w = (raw.first / 16) * 16
        val h = (raw.second / 16) * 16
        return w to h
    }

    fun getVideoOutputFile(slug: String): File {
        val dir = File(context.filesDir, "videos").apply { mkdirs() }
        val safeSlug = slug.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return File(dir, "$safeSlug.mp4")
    }

    suspend fun renderMp4(
        config: RenderConfig,
        audioEngine: AiAudioEngine,
        onProgress: (Float, String) -> Unit,
    ): Result<File> = withContext(Dispatchers.Default) {
        val outFile = getVideoOutputFile(config.slug)
        val tempFile = File(outFile.parentFile, "${outFile.nameWithoutExtension}.tmp.mp4")
        if (tempFile.exists()) tempFile.delete()

        val (width, height) = resolveDimensions(config.aspectRatio, config.quality)
        val scenes = config.script.scenes.ifEmpty {
            OfflineScriptDirector.synthesize(
                idea = config.script.title,
                style = config.style,
                isArabic = true,
            ).scenes
        }
        val totalScriptSec = scenes.sumOf { it.durationSec }.coerceAtLeast(1)
        val renderSec = config.exportSecondsCap.coerceIn(8, 30)
        val totalFrames = renderSec * config.fps

        onProgress(0.05f, "Preparing H.264 & AAC pipelines...")

        val overlayBitmaps = scenes.associate { scene ->
            scene.sceneNumber to loadOptionalImage(scene.imageOverlayPath)
        }

        var videoEncoder: MediaCodec? = null
        var audioEncoder: MediaCodec? = null
        var muxer: MediaMuxer? = null

        try {
            val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, if (width >= 1080) 3_600_000 else 2_000_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, config.fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            val vEnc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            videoEncoder = vEnc
            vEnc.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = vEnc.createInputSurface()
            vEnc.start()

            val activeMuxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = activeMuxer
            var videoTrackIndex = -1
            var audioTrackIndex = -1
            var muxerStarted = false

            // Prepare AAC audio track if device supports AAC encoder cleanly
            val sampleRate = 44100
            val pcmAudio = audioEngine.synthesizeMusicPcm(
                mood = config.audioConfig.bgMusic,
                durationSec = renderSec,
                sampleRate = sampleRate,
                volume = config.audioConfig.musicVolume,
                includeSfx = config.audioConfig.sfxEnabled,
            )

            val enableAudio = runCatching {
                val aFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, 96_000)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
                }
                val enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
                enc.configure(aFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                enc.start()
                audioEncoder = enc
                true
            }.getOrDefault(false)

            val videoBufferInfo = MediaCodec.BufferInfo()
            val audioBufferInfo = MediaCodec.BufferInfo()
            var videoDone = false
            var audioDone = !enableAudio
            var audioSampleCursor = 0

            fun tryStartMuxer() {
                if (!muxerStarted && videoTrackIndex >= 0 && (!enableAudio || audioTrackIndex >= 0)) {
                    activeMuxer.start()
                    muxerStarted = true
                }
            }

            fun drainVideo(endOfStream: Boolean) {
                if (endOfStream) {
                    vEnc.signalEndOfInputStream()
                }
                while (true) {
                    val outIdx = vEnc.dequeueOutputBuffer(videoBufferInfo, if (endOfStream) 10_000 else 0)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (videoTrackIndex < 0) {
                                videoTrackIndex = activeMuxer.addTrack(vEnc.outputFormat)
                                tryStartMuxer()
                            }
                        }
                        outIdx >= 0 -> {
                            val encoded = vEnc.getOutputBuffer(outIdx)
                            if ((videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                                videoBufferInfo.size = 0
                            }
                            if (videoBufferInfo.size > 0 && encoded != null && muxerStarted) {
                                encoded.position(videoBufferInfo.offset)
                                encoded.limit(videoBufferInfo.offset + videoBufferInfo.size)
                                activeMuxer.writeSampleData(videoTrackIndex, encoded, videoBufferInfo)
                            }
                            vEnc.releaseOutputBuffer(outIdx, false)
                            if ((videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                videoDone = true
                                break
                            }
                        }
                    }
                }
            }

            fun feedAndDrainAudio(endOfStream: Boolean) {
                val enc = audioEncoder ?: return
                if (!audioDone) {
                    val inIdx = enc.dequeueInputBuffer(0)
                    if (inIdx >= 0) {
                        val buf = enc.getInputBuffer(inIdx)!!
                        buf.clear()
                        if (audioSampleCursor < pcmAudio.size) {
                            val maxSamples = (buf.remaining() / 2).coerceAtMost(pcmAudio.size - audioSampleCursor)
                            val shortOrder = ByteBuffer.allocate(maxSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
                            for (s in 0 until maxSamples) {
                                shortOrder.putShort(pcmAudio[audioSampleCursor + s])
                            }
                            buf.put(shortOrder.array())
                            val ptsUs = (audioSampleCursor.toLong() * 1_000_000L) / sampleRate
                            audioSampleCursor += maxSamples
                            enc.queueInputBuffer(inIdx, 0, maxSamples * 2, ptsUs, 0)
                        } else if (endOfStream) {
                            val ptsUs = (audioSampleCursor.toLong() * 1_000_000L) / sampleRate
                            enc.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        } else {
                            enc.queueInputBuffer(inIdx, 0, 0, 0, 0)
                        }
                    }
                }

                while (!audioDone) {
                    val outIdx = enc.dequeueOutputBuffer(audioBufferInfo, if (endOfStream) 10_000 else 0)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (audioTrackIndex < 0) {
                                audioTrackIndex = activeMuxer.addTrack(enc.outputFormat)
                                tryStartMuxer()
                            }
                        }
                        outIdx >= 0 -> {
                            val encoded = enc.getOutputBuffer(outIdx)
                            if ((audioBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                                audioBufferInfo.size = 0
                            }
                            if (audioBufferInfo.size > 0 && encoded != null && muxerStarted) {
                                encoded.position(audioBufferInfo.offset)
                                encoded.limit(audioBufferInfo.offset + audioBufferInfo.size)
                                activeMuxer.writeSampleData(audioTrackIndex, encoded, audioBufferInfo)
                            }
                            enc.releaseOutputBuffer(outIdx, false)
                            if ((audioBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                audioDone = true
                                break
                            }
                        }
                    }
                }
            }

            // Frame render loop
            for (frameIdx in 0 until totalFrames) {
                val globalProgress = frameIdx.toFloat() / totalFrames.toFloat()
                val mappedScriptTime = globalProgress * totalScriptSec
                var acc = 0f
                var activeScene = scenes.last()
                var sceneLocalProgress = 0f
                for (sc in scenes) {
                    val dur = sc.durationSec.toFloat().coerceAtLeast(1f)
                    if (mappedScriptTime <= acc + dur || sc == scenes.last()) {
                        activeScene = sc
                        sceneLocalProgress = ((mappedScriptTime - acc) / dur).coerceIn(0f, 1f)
                        break
                    }
                    acc += dur
                }

                val canvas = inputSurface.lockCanvas(null)
                try {
                    drawAnimatedFrame(
                        canvas = canvas,
                        width = width,
                        height = height,
                        style = config.style,
                        scene = activeScene,
                        frameIdx = frameIdx,
                        sceneProgress = sceneLocalProgress,
                        globalProgress = globalProgress,
                        brandTitle = config.script.title,
                        showSubtitles = config.audioConfig.syncSubtitles,
                        overlayBitmap = overlayBitmaps[activeScene.sceneNumber],
                    )
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                drainVideo(endOfStream = false)
                if (enableAudio) {
                    feedAndDrainAudio(endOfStream = false)
                }

                if (frameIdx % 6 == 0) {
                    val pct = 0.10f + globalProgress * 0.82f
                    onProgress(pct, "${activeScene.title} • ${frameIdx + 1}/$totalFrames")
                }
            }

            onProgress(0.95f, "Finalizing MP4 container...")
            drainVideo(endOfStream = true)
            if (enableAudio) {
                var safetyLoops = 0
                while (!audioDone && safetyLoops < 120) {
                    feedAndDrainAudio(endOfStream = true)
                    safetyLoops++
                }
            }

            if (muxerStarted) {
                activeMuxer.stop()
            }
            activeMuxer.release()
            muxer = null

            vEnc.stop()
            vEnc.release()
            videoEncoder = null

            audioEncoder?.stop()
            audioEncoder?.release()
            audioEncoder = null

            if (outFile.exists()) outFile.delete()
            tempFile.renameTo(outFile)
            onProgress(1.0f, "MP4 Export Complete")
            Result.success(outFile)
        } catch (e: Exception) {
            Log.e(TAG, "MP4 encoding failed", e)
            runCatching { videoEncoder?.stop(); videoEncoder?.release() }
            runCatching { audioEncoder?.stop(); audioEncoder?.release() }
            runCatching { muxer?.release() }
            if (tempFile.exists()) tempFile.delete()
            Result.failure(e)
        } finally {
            overlayBitmaps.values.forEach { it?.recycle() }
        }
    }

    fun renderPreviewBitmap(
        style: VideoStyle,
        scene: ScriptScene,
        frameIdx: Int,
        sceneProgress: Float,
        title: String,
        width: Int = 640,
        height: Int = 360,
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawAnimatedFrame(
            canvas = canvas,
            width = width,
            height = height,
            style = style,
            scene = scene,
            frameIdx = frameIdx,
            sceneProgress = sceneProgress,
            globalProgress = sceneProgress,
            brandTitle = title,
            showSubtitles = true,
            overlayBitmap = null,
        )
        return bmp
    }

    private fun loadOptionalImage(uriOrPath: String?): Bitmap? {
        if (uriOrPath.isNullOrBlank()) return null
        return runCatching {
            if (uriOrPath.startsWith("content://")) {
                context.contentResolver.openInputStream(Uri.parse(uriOrPath))?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            } else {
                BitmapFactory.decodeFile(uriOrPath)
            }
        }.getOrNull()
    }

    fun saveMp4ToMoviesGallery(sourceFile: File, displayTitle: String): Result<Uri> {
        return runCatching {
            val cleanName = displayTitle.replace(Regex("[^a-zA-Z0-9_\\-\\u0600-\\u06FF ]"), "_")
                .take(40).ifBlank { "NEGM_AI_Video" } + "_${System.currentTimeMillis()}.mp4"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, cleanName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/NEGM_AI_STUDIO")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Failed to create MediaStore entry")
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { inp -> inp.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
                uri
            } else {
                val moviesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                val appDir = File(moviesDir, "NEGM_AI_STUDIO").apply { mkdirs() }
                val dest = File(appDir, cleanName)
                sourceFile.copyTo(dest, overwrite = true)
                Uri.fromFile(dest)
            }
        }
    }

    companion object {
        fun drawAnimatedFrame(
            canvas: Canvas,
            width: Int,
            height: Int,
            style: VideoStyle,
            scene: ScriptScene,
            frameIdx: Int,
            sceneProgress: Float,
            globalProgress: Float,
            brandTitle: String,
            showSubtitles: Boolean,
            overlayBitmap: Bitmap?,
        ) {
            val w = width.toFloat()
            val h = height.toFloat()

            // Transition camera offset
            val panX = when (scene.transition) {
                TransitionType.WHIP_PAN -> sin(sceneProgress * PI).toFloat() * w * 0.04f
                else -> (sceneProgress - 0.5f) * w * 0.025f
            }

            canvas.save()
            if (overlayBitmap != null) {
                val scale = maxOf(w / overlayBitmap.width, h / overlayBitmap.height) * (1f + sceneProgress * 0.08f)
                val dw = overlayBitmap.width * scale
                val dh = overlayBitmap.height * scale
                val left = (w - dw) / 2f + panX
                val top = (h - dh) / 2f
                canvas.drawBitmap(overlayBitmap, null, RectF(left, top, left + dw, top + dh), null)
                val dimPaint = Paint().apply { color = Color.argb(95, 5, 6, 13) }
                canvas.drawRect(0f, 0f, w, h, dimPaint)
            } else if (style == VideoStyle.PENCIL_ANIME) {
                drawPencilAnimeScene(canvas, w, h, scene.sceneNumber, frameIdx, sceneProgress, panX)
            } else {
                drawCinemaScene(canvas, w, h, style, scene.sceneNumber, frameIdx, sceneProgress, panX)
            }
            canvas.restore()

            // Fade transitions
            val fadeAlpha = when {
                sceneProgress < 0.08f -> ((1f - sceneProgress / 0.08f) * 180).toInt()
                sceneProgress > 0.92f -> (((sceneProgress - 0.92f) / 0.08f) * 160).toInt()
                else -> 0
            }
            if (fadeAlpha > 0) {
                val fadeColor = if (style == VideoStyle.PENCIL_ANIME) {
                    Color.argb(fadeAlpha, 232, 228, 218)
                } else {
                    Color.argb(fadeAlpha, 5, 6, 13)
                }
                canvas.drawRect(0f, 0f, w, h, Paint().apply { color = fadeColor })
            }

            // Studio HUD Badge + Progress bar
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (style == VideoStyle.PENCIL_ANIME) Color.argb(200, 22, 22, 26) else Color.argb(180, 14, 18, 38)
            }
            val pad = w * 0.03f
            val badgeRect = RectF(pad, pad, pad + w * 0.28f, pad + h * 0.075f)
            canvas.drawRoundRect(badgeRect, 14f, 14f, badgePaint)

            val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (style == VideoStyle.PENCIL_ANIME) Color.rgb(245, 242, 235) else Color.rgb(0, 212, 255)
                textSize = (h * 0.028f).coerceAtLeast(16f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("NEGM AI • S${scene.sceneNumber}", badgeRect.left + 16f, badgeRect.centerY() + badgeTextPaint.textSize * 0.35f, badgeTextPaint)

            // Subtitle bar
            if (showSubtitles && scene.subtitleText.isNotBlank()) {
                val subBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (style == VideoStyle.PENCIL_ANIME) Color.argb(215, 20, 20, 22) else Color.argb(205, 7, 9, 20)
                }
                val boxMargin = w * 0.06f
                val subTop = h * 0.77f
                val subBottom = h * 0.93f
                canvas.drawRoundRect(RectF(boxMargin, subTop, w - boxMargin, subBottom), 18f, 18f, subBg)

                val subBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = 2f
                    color = if (style == VideoStyle.PENCIL_ANIME) Color.argb(140, 220, 220, 220) else Color.argb(160, 124, 58, 237)
                }
                canvas.drawRoundRect(RectF(boxMargin, subTop, w - boxMargin, subBottom), 18f, 18f, subBorder)

                val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = (h * 0.036f).coerceIn(18f, 36f)
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val textWidth = (w - boxMargin * 2 - 32f).toInt().coerceAtLeast(100)
                val layout = StaticLayout.Builder.obtain(
                    scene.subtitleText.take(110),
                    0,
                    scene.subtitleText.take(110).length,
                    textPaint,
                    textWidth,
                ).setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(2).build()

                canvas.save()
                canvas.translate(boxMargin + 16f, subTop + (subBottom - subTop - layout.height) / 2f)
                layout.draw(canvas)
                canvas.restore()
            }

            // Timeline progress bar at bottom
            val barPaint = Paint().apply {
                color = if (style == VideoStyle.PENCIL_ANIME) Color.rgb(35, 35, 38) else Color.rgb(0, 212, 255)
            }
            canvas.drawRect(0f, h - 6f, w * globalProgress.coerceIn(0f, 1f), h, barPaint)
        }

        private fun drawPencilAnimeScene(
            canvas: Canvas,
            w: Float,
            h: Float,
            sceneNumber: Int,
            frameIdx: Int,
            progress: Float,
            panX: Float,
        ) {
            // 1. Authentic textured sketchbook paper background
            val paperPaint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, w, h,
                    Color.rgb(241, 238, 229),
                    Color.rgb(219, 214, 203),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, w, h, paperPaint)

            // 2. Subtle animated graphite paper grain & cross-hatch sky shading
            val rng = Random(frameIdx / 2 + sceneNumber * 97)
            val grainPaint = Paint().apply {
                color = Color.argb(26, 40, 40, 44)
                strokeWidth = 1.5f
            }
            for (i in 0 until 75) {
                val gx = rng.nextFloat() * w
                val gy = rng.nextFloat() * h
                canvas.drawPoint(gx, gy, grainPaint)
            }

            val hatchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(38, 35, 35, 40)
                strokeWidth = 2f
            }
            for (i in 0 until 24) {
                val startX = (i * w / 20f) - (progress * 40f)
                canvas.drawLine(startX, h * 0.04f, startX - h * 0.14f, h * 0.30f, hatchPaint)
            }

            // 3. Hand-drawn jittered horizon & parallax mountains/skyline
            val boil = ((frameIdx % 3) - 1) * 1.4f
            val charcoalStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = Color.rgb(28, 28, 32)
                strokeWidth = (w * 0.0045f).coerceAtLeast(2.5f)
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val softStroke = Paint(charcoalStroke).apply {
                color = Color.argb(110, 50, 50, 55)
                strokeWidth = charcoalStroke.strokeWidth * 0.65f
            }

            val ridgePath = Path().apply {
                moveTo(-w * 0.1f, h * 0.64f)
                lineTo(w * 0.18f + panX * 0.5f, h * 0.46f + boil)
                lineTo(w * 0.42f + panX * 0.5f, h * 0.56f - boil)
                lineTo(w * 0.68f + panX * 0.5f, h * 0.41f + boil)
                lineTo(w * 1.1f, h * 0.62f)
            }
            canvas.drawPath(ridgePath, charcoalStroke)
            canvas.save()
            canvas.translate(2f, 3f)
            canvas.drawPath(ridgePath, softStroke)
            canvas.restore()

            // Cliff / ground line
            canvas.drawLine(-w * 0.05f, h * 0.72f + boil, w * 1.05f, h * 0.68f - boil, charcoalStroke)

            // 4. Animated Anime Protagonist (walking / wind-blown scarf & hair, NOT static zoom!)
            val charX = w * (0.28f + progress * 0.16f) + panX
            val stride = sin(frameIdx * 0.45) * (h * 0.025f)
            val charBaseY = h * 0.70f + stride.toFloat() * 0.35f
            val headR = h * 0.055f

            val fillCharcoal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.argb(38, 25, 25, 28)
            }

            // Head + anime spiky hair driven by wind
            val headCenterY = charBaseY - h * 0.25f
            canvas.drawCircle(charX, headCenterY, headR, fillCharcoal)
            canvas.drawCircle(charX, headCenterY, headR, charcoalStroke)

            val hairPath = Path()
            for (k in 0..4) {
                val wave = sin(frameIdx * 0.55 + k) * (headR * 0.28f)
                hairPath.moveTo(charX - headR * 0.4f, headCenterY - headR * 0.7f)
                hairPath.quadTo(
                    charX - headR * (1.1f + k * 0.22f),
                    headCenterY - headR * (0.9f - k * 0.2f) + wave.toFloat(),
                    charX - headR * (1.6f + k * 0.25f),
                    headCenterY - headR * (0.3f - k * 0.15f) + wave.toFloat(),
                )
            }
            canvas.drawPath(hairPath, charcoalStroke)

            // Flowing anime scarf animated with sine physics
            val scarfPath = Path().apply {
                moveTo(charX, headCenterY + headR)
                val w1 = sin(frameIdx * 0.5) * (h * 0.035f)
                val w2 = cos(frameIdx * 0.45) * (h * 0.045f)
                cubicTo(
                    charX - w * 0.09f, headCenterY + headR + w1.toFloat(),
                    charX - w * 0.18f, headCenterY + headR * 0.6f + w2.toFloat(),
                    charX - w * 0.26f, headCenterY + headR * 1.1f + w1.toFloat(),
                )
            }
            canvas.drawPath(scarfPath, charcoalStroke)

            // Torso coat + legs
            val torso = Path().apply {
                moveTo(charX - headR * 0.55f, headCenterY + headR)
                lineTo(charX + headR * 0.6f, headCenterY + headR)
                lineTo(charX + headR * 0.95f, charBaseY - h * 0.07f)
                lineTo(charX - headR * 0.85f, charBaseY - h * 0.07f)
                close()
            }
            canvas.drawPath(torso, fillCharcoal)
            canvas.drawPath(torso, charcoalStroke)

            // Stride legs
            canvas.drawLine(charX - headR * 0.2f, charBaseY - h * 0.07f, charX - headR * 0.7f - stride.toFloat(), charBaseY + h * 0.02f, charcoalStroke)
            canvas.drawLine(charX + headR * 0.3f, charBaseY - h * 0.07f, charX + headR * 0.75f + stride.toFloat(), charBaseY + h * 0.02f, charcoalStroke)

            // 5. Dynamic Anime Speed Lines around edges
            val speedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(65, 30, 30, 35)
                strokeWidth = 2f
            }
            for (s in 0 until 14) {
                val sy = (s / 14f) * h
                val len = w * (0.06f + ((frameIdx + s * 3) % 5) * 0.025f)
                canvas.drawLine(w - len, sy, w, sy, speedPaint)
            }
        }

        private fun drawCinemaScene(
            canvas: Canvas,
            w: Float,
            h: Float,
            style: VideoStyle,
            sceneNumber: Int,
            frameIdx: Int,
            progress: Float,
            panX: Float,
        ) {
            val (c1, c2, accent) = when (style) {
                VideoStyle.CINEMATIC_ANIME -> Triple(Color.rgb(9, 11, 28), Color.rgb(34, 15, 68), Color.rgb(0, 212, 255))
                VideoStyle.EDUCATIONAL -> Triple(Color.rgb(6, 16, 30), Color.rgb(12, 42, 72), Color.rgb(56, 189, 248))
                VideoStyle.STORYTELLING -> Triple(Color.rgb(12, 10, 24), Color.rgb(48, 22, 62), Color.rgb(167, 139, 250))
                VideoStyle.SOCIAL_SHORTS -> Triple(Color.rgb(15, 8, 32), Color.rgb(76, 29, 149), Color.rgb(0, 212, 255))
                VideoStyle.PENCIL_ANIME -> Triple(Color.rgb(240, 236, 226), Color.rgb(215, 210, 200), Color.rgb(30, 30, 34))
            }

            val bgPaint = Paint().apply {
                shader = LinearGradient(0f, 0f, w, h, c1, c2, Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f, 0f, w, h, bgPaint)

            // Luminous volumetric orb / celestial horizon
            val orbX = w * (0.65f - progress * 0.12f) + panX
            val orbY = h * 0.34f
            val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    orbX - w * 0.25f, orbY - w * 0.25f, orbX + w * 0.25f, orbY + w * 0.25f,
                    Color.argb(150, Color.red(accent), Color.green(accent), Color.blue(accent)),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawCircle(orbX, orbY, minOf(w, h) * 0.34f, orbPaint)

            // Futuristic skyline / educational grid silhouettes
            val cityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(180, 6, 8, 18)
            }
            val neonEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = Color.argb(140, Color.red(accent), Color.green(accent), Color.blue(accent))
            }
            val cols = 12
            val barW = w / cols
            for (i in 0 until cols) {
                val seedH = 0.22f + (((i * 37 + sceneNumber * 13) % 7) * 0.055f)
                val bx = i * barW + panX * 0.6f
                val rect = RectF(bx + 4f, h * (0.76f - seedH), bx + barW - 4f, h * 0.80f)
                canvas.drawRect(rect, cityPaint)
                canvas.drawRect(rect, neonEdge)
            }

            // Animated glowing particles
            val pPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(185, 255, 255, 255)
            }
            for (p in 0 until 22) {
                val px = ((p * 83 + frameIdx * 4) % w.toInt().coerceAtLeast(1)).toFloat()
                val py = ((p * 47 + (sin(frameIdx * 0.1 + p) * 28)).toFloat() + h) % (h * 0.75f)
                canvas.drawCircle(px, py, 2.5f + (p % 3), pPaint)
            }
        }
    }
}
