package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.core.FirebaseRuntime
import com.example.model.AspectRatioOption
import com.example.model.GeneratedScript
import com.example.model.ScriptScene
import com.example.model.TransitionType
import com.example.model.VideoStyle
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiScriptEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiScriptEngine(private val context: Context) {

    private val scriptSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Catchy video title"),
                "description" to Schema.string("Engaging video description"),
                "fullScript" to Schema.string("Complete cohesive narration script"),
                "characterBible" to Schema.string("Locked character appearance, outfit, and color palette across all scenes"),
                "musicMood" to Schema.string("Overall music style"),
                "scenes" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "sceneNumber" to Schema.integer("1-based scene number"),
                            "durationSec" to Schema.integer("Scene duration in seconds (8-15)"),
                            "title" to Schema.string("Short scene title"),
                            "backgroundDesc" to Schema.string("Detailed background environment"),
                            "characterAction" to Schema.string("Character pose, outfit, facial expression, and continuity"),
                            "motionDesc" to Schema.string("Frame-by-frame motion and wind/camera movement"),
                            "cameraInstruction" to Schema.string("Camera shot, angle, pan/dolly/zoom"),
                            "sfxCue" to Schema.string("Sound effect cue"),
                            "musicMood" to Schema.string("Music cue"),
                            "voiceoverText" to Schema.string("Spoken narrator line for this scene"),
                            "subtitleText" to Schema.string("Concise on-screen subtitle caption"),
                        )
                    ),
                    description = "5 to 6 sequential scenes totaling ~60 seconds",
                ),
            )
        )
    }

    private fun buildScriptConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = scriptSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildScriptConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildScriptConfig(ThinkingLevel.MINIMAL),
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    suspend fun generateScript(
        ideaPrompt: String,
        style: VideoStyle,
        isArabic: Boolean,
        targetDurationSec: Int = 60,
        onStreamProgress: (String) -> Unit = {},
    ): Result<GeneratedScript> {
        val cleanIdea = ideaPrompt.trim().ifBlank {
            if (isArabic) "قصة أنيمي عن فنان شاب يحقق حلمه رغم الصعوبات"
            else "An inspiring anime story about a young artist overcoming adversity"
        }

        if (!FirebaseRuntime.isFirebaseReady(context)) {
            return Result.success(
                OfflineScriptDirector.synthesize(
                    idea = cleanIdea,
                    style = style,
                    isArabic = isArabic,
                    targetDurationSec = targetDurationSec,
                )
            )
        }

        val langLabel = if (isArabic) "Arabic (natural expressive storytelling)" else "English"
        val prompt = """
            You are NEGM AI STUDIO's Creative Director.
            Create a complete ${targetDurationSec}-second video production script in $langLabel.
            Style: ${style.titleEn} (${style.subtitleEn}).
            User Idea: "$cleanIdea"

            Requirements:
            - Produce exactly 5 sequential scenes whose durations sum to $targetDurationSec seconds.
            - Keep strict character visual consistency (face, hair, clothing, colors, or graphite linework for Pencil Anime) across every scene in characterBible and characterAction.
            - Every scene must include rich backgroundDesc, motionDesc, cameraInstruction, sfxCue, musicMood, voiceoverText, and concise subtitleText.
        """.trimIndent()

        return try {
            var usedModel = "Gemini 4 Hydrogen"
            val jsonText = try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    val buf = StringBuilder()
                    primaryModel.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text.orEmpty()
                        if (delta.isNotEmpty()) {
                            buf.append(delta)
                            onStreamProgress(buf.toString())
                        }
                    }
                    buf.toString()
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
                usedModel = "Gemini 3.5 Flash-Lite (Failover)"
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    val buf = StringBuilder()
                    fallbackModel.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text.orEmpty()
                        if (delta.isNotEmpty()) {
                            buf.append(delta)
                            onStreamProgress(buf.toString())
                        }
                    }
                    buf.toString()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientFailure(e)) throw e
                Log.w(TAG, "Primary model transient error; failing over to gemini-3.5-flash-lite", e)
                usedModel = "Gemini 3.5 Flash-Lite (Failover)"
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    val buf = StringBuilder()
                    fallbackModel.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text.orEmpty()
                        if (delta.isNotEmpty()) {
                            buf.append(delta)
                            onStreamProgress(buf.toString())
                        }
                    }
                    buf.toString()
                }
            }

            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty script response."))
            }

            val parsed = parseStructuredScriptJson(jsonText, usedModel, style)
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Script generation timed out", e)
            Result.failure(Exception("AI generation timed out after 60 seconds. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Script generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateStoryboardImage(
        scenePrompt: String,
        style: VideoStyle,
        aspectRatio: AspectRatioOption,
    ): Result<Bitmap> {
        if (!FirebaseRuntime.isFirebaseReady(context)) {
            return Result.failure(
                IllegalStateException("Firebase AI Logic is not configured (missing google-services.json).")
            )
        }

        val mappedAspect = when (aspectRatio) {
            AspectRatioOption.RATIO_16_9 -> AspectRatio.LANDSCAPE_16x9
            AspectRatioOption.RATIO_9_16 -> AspectRatio.PORTRAIT_9x16
            AspectRatioOption.RATIO_1_1 -> AspectRatio.SQUARE_1x1
        }
        val stylePrefix = when (style) {
            VideoStyle.PENCIL_ANIME ->
                "Hand-drawn black and white anime graphite pencil sketch on textured paper, dramatic charcoal shadows, detailed pencil lines, "
            VideoStyle.CINEMATIC_ANIME ->
                "High-budget cinematic anime film frame, dramatic neon violet and electric blue rim lighting, "
            VideoStyle.EDUCATIONAL ->
                "Sleek dark futuristic educational visual explainer graphic, glowing cyan diagrams, "
            VideoStyle.STORYTELLING ->
                "Atmospheric cinematic storytelling still, moody dramatic lighting, "
            VideoStyle.SOCIAL_SHORTS ->
                "Vibrant dynamic vertical social cinema frame, sharp contrast, "
        }

        return try {
            val imageModel = Firebase.ai.generativeModel(
                modelName = "gemini-nano-banana-2.1",
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.IMAGE)
                    imageConfig = ImageConfig.builder()
                        .setAspectRatio(mappedAspect)
                        .build()
                },
            )
            val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                val response = imageModel.generateContent("$stylePrefix$scenePrompt. No text, no watermark.")
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
            }
            if (bitmap != null) {
                Result.success(bitmap)
            } else {
                Result.failure(IllegalStateException("Nano Banana returned no image frame."))
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Storyboard image generation timed out after 60s."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Storyboard image generation failed", e)
            Result.failure(e)
        }
    }

    private fun parseStructuredScriptJson(
        rawJson: String,
        engineUsed: String,
        style: VideoStyle,
    ): GeneratedScript {
        val json = JSONObject(rawJson)
        val scenesArr = json.getJSONArray("scenes")
        val defaultTransition = when (style) {
            VideoStyle.PENCIL_ANIME -> TransitionType.PENCIL_DISSOLVE
            VideoStyle.SOCIAL_SHORTS -> TransitionType.WHIP_PAN
            else -> TransitionType.CINEMATIC_FADE
        }
        val scenes = (0 until scenesArr.length()).map { idx ->
            val obj = scenesArr.getJSONObject(idx)
            ScriptScene(
                sceneNumber = obj.optInt("sceneNumber", idx + 1),
                durationSec = obj.optInt("durationSec", 12).coerceIn(5, 30),
                title = obj.optString("title", "Scene ${idx + 1}"),
                backgroundDesc = obj.optString("backgroundDesc", ""),
                characterAction = obj.optString("characterAction", ""),
                motionDesc = obj.optString("motionDesc", ""),
                cameraInstruction = obj.optString("cameraInstruction", ""),
                sfxCue = obj.optString("sfxCue", ""),
                musicMood = obj.optString("musicMood", ""),
                voiceoverText = obj.optString("voiceoverText", ""),
                subtitleText = obj.optString("subtitleText", ""),
                transition = defaultTransition,
            )
        }
        return GeneratedScript(
            title = json.getString("title"),
            description = json.getString("description"),
            fullScript = json.getString("fullScript"),
            characterBible = json.getString("characterBible"),
            musicMood = json.getString("musicMood"),
            scenes = scenes,
            engineUsed = engineUsed,
            isLiveAi = true,
        )
    }
}

object OfflineScriptDirector {
    fun synthesize(
        idea: String,
        style: VideoStyle,
        isArabic: Boolean,
        targetDurationSec: Int = 60,
    ): GeneratedScript {
        val perScene = (targetDurationSec / 5).coerceIn(6, 20)
        val title = if (isArabic) {
            "${style.titleAr}: ${idea.take(42)}"
        } else {
            "${style.titleEn}: ${idea.take(42)}"
        }
        val characterBible = if (isArabic) {
            "بطل شاب بملامح حازمة وشعر متطاير ووشاح رمادي طويل ومعطف داكن بتفاصيل رصاصية ثابتة في كل المشاهد."
        } else {
            "Consistent young protagonist with sharp expressive eyes, windswept hair, long scarf, and dark tailored coat preserved across every scene."
        }
        val transitions = listOf(
            TransitionType.PENCIL_DISSOLVE,
            TransitionType.WHIP_PAN,
            TransitionType.CINEMATIC_FADE,
            TransitionType.PENCIL_DISSOLVE,
            TransitionType.CINEMATIC_FADE,
        )

        val scenes = (1..5).map { idx ->
            val vo = if (isArabic) {
                when (idx) {
                    1 -> "في البداية، لم يكن أمامه سوى حلم بعيد وخطوات ثقيلة وسط العاصفة: $idea"
                    2 -> "كل خطوة كانت اختباراً للإرادة، لكن خطوط المصير تُرسم لمن لا يتراجع."
                    3 -> "في لحظة الصمت الحاسمة، تحوّل الخوف إلى شرارة نور تشق الظلام."
                    4 -> "تتسارع ضربات القلب مع صعود الأمل، وتقترب القمة خطوة بعد أخرى."
                    else -> "واليوم، يقف أمام الأفق المفتوح شاهداً على أن الحلم يُصنع بالإصرار."
                }
            } else {
                when (idx) {
                    1 -> "At first, there was only a distant spark and relentless headwinds: $idea"
                    2 -> "Every setback sharpened his resolve, etching determination into every stride."
                    3 -> "In the quiet eye of the storm, doubt gave way to focused luminous clarity."
                    4 -> "Momentum surged upward as shadows parted before an unstoppable climb."
                    else -> "Standing above the horizon, the dream became real through pure persistence."
                }
            }

            ScriptScene(
                sceneNumber = idx,
                durationSec = perScene,
                title = if (isArabic) "المشهد $idx" else "Scene $idx",
                backgroundDesc = if (isArabic) "خلفية بانورامية عالية التباين للمشهد $idx متوافقة مع ${style.titleAr}"
                else "High-contrast panoramic backdrop for scene $idx crafted in ${style.titleEn}",
                characterAction = if (isArabic) "الشخصية الرئيسية تتحرك بثبات نحو الهدف مع تعبير وجه واضح"
                else "Protagonist moves purposefully forward with expressive facial focus",
                motionDesc = if (isArabic) "حركة شعر ووشاح متموجة مع تظليل خطوط رصاص متحركة"
                else "Flowing hair & scarf physics with dynamic cross-hatched motion lines",
                cameraInstruction = when (idx) {
                    1 -> "Wide establishing crane pan"
                    2 -> "Tracking medium side-shot"
                    3 -> "Dramatic close-up push-in"
                    4 -> "Dynamic low-angle orbital sweep"
                    else -> "Heroic pull-back horizon reveal"
                },
                sfxCue = when (idx) {
                    1 -> "Wind gust & graphite pencil scratch"
                    2 -> "Footsteps & subtle tension riser"
                    3 -> "Deep heartbeat & crystalline chime"
                    4 -> "Cinematic whoosh & energy swell"
                    else -> "Horizon chord & resonant resolve"
                },
                musicMood = style.subtitleEn,
                voiceoverText = vo,
                subtitleText = vo.take(72),
                transition = transitions[idx - 1],
            )
        }

        return GeneratedScript(
            title = title,
            description = if (isArabic) "إنتاج إبداعي من استوديو NEGM AI: $idea" else "Produced in NEGM AI STUDIO: $idea",
            fullScript = scenes.joinToString("\n\n") { "[${it.title}] ${it.voiceoverText}" },
            characterBible = characterBible,
            musicMood = if (isArabic) "موسيقى ملحمية متدرجة" else "Evolving Cinematic Score",
            scenes = scenes,
            engineUsed = "Local Script Director (Offline Fallback)",
            isLiveAi = false,
        )
    }
}
