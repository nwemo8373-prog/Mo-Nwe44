package com.example.model

enum class VideoStyle(
    val titleAr: String,
    val titleEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
) {
    PENCIL_ANIME(
        titleAr = "أنيمي بالقلم الرصاص",
        titleEn = "Anime Pencil Sketch",
        subtitleAr = "رسومات يدوية متحركة • تظليل فحمي • أبيض وأسود",
        subtitleEn = "Hand-drawn motion • Graphite texture • Cinematic B&W",
    ),
    CINEMATIC_ANIME(
        titleAr = "أنيمي سينمائي",
        titleEn = "Cinematic Anime",
        subtitleAr = "شخصيات متناسقة • إضاءة نيون درامية • كاميرا ديناميكية",
        subtitleEn = "Consistent cast • Dramatic lighting • Dynamic camera",
    ),
    EDUCATIONAL(
        titleAr = "فيديوهات تعليمية",
        titleEn = "Educational",
        subtitleAr = "حقائق علمية • تاريخ • تكنولوجيا • رسوم توضيحية",
        subtitleEn = "Science facts • History • Tech • Visual explainers",
    ),
    STORYTELLING(
        titleAr = "قصص وروايات",
        titleEn = "Storytelling",
        subtitleAr = "غموض • خيال علمي • قصص إنسانية وتحفيزية",
        subtitleEn = "Mystery • Sci-Fi • Human & motivational stories",
    ),
    SOCIAL_SHORTS(
        titleAr = "محتوى ريلز وشورتس",
        titleEn = "Social Shorts",
        subtitleAr = "تيك توك • يوتيوب شورتس • ريلز إنستغرام وفيسبوك",
        subtitleEn = "TikTok • YouTube Shorts • Instagram & FB Reels",
    ),
}

enum class AspectRatioOption(val label: String, val widthRatio: Int, val heightRatio: Int) {
    RATIO_16_9("16:9", 16, 9),
    RATIO_9_16("9:16", 9, 16),
    RATIO_1_1("1:1", 1, 1),
}

enum class VideoQuality(val label: String, val longEdge: Int) {
    HD_720P("720p", 1280),
    FHD_1080P("1080p", 1920),
    UHD_4K("4K", 3840),
}

enum class PrivacyLevel(val titleAr: String, val titleEn: String) {
    PUBLIC("عام", "Public"),
    UNLISTED("غير مدرج", "Unlisted"),
    PRIVATE("خاص", "Private"),
}

enum class ProjectStatus(val titleAr: String, val titleEn: String) {
    DRAFT("مسودة", "Draft"),
    PROCESSING("قيد التوليد", "Processing"),
    COMPLETED("مكتمل", "Completed"),
    FAILED("فشل", "Failed"),
}

enum class TransitionType(val titleAr: String, val titleEn: String) {
    PENCIL_DISSOLVE("تلاشي رصاصي", "Pencil Dissolve"),
    CINEMATIC_FADE("تلاشي سينمائي", "Cinematic Fade"),
    WHIP_PAN("انتقال سريع", "Whip Pan"),
    HARD_CUT("قطع مباشر", "Hard Cut"),
}

data class ScriptScene(
    val sceneNumber: Int,
    val durationSec: Int,
    val title: String,
    val backgroundDesc: String,
    val characterAction: String,
    val motionDesc: String,
    val cameraInstruction: String,
    val sfxCue: String,
    val musicMood: String,
    val voiceoverText: String,
    val subtitleText: String,
    val transition: TransitionType = TransitionType.PENCIL_DISSOLVE,
    val imageOverlayPath: String? = null,
)

data class GeneratedScript(
    val title: String,
    val description: String,
    val fullScript: String,
    val characterBible: String,
    val musicMood: String,
    val scenes: List<ScriptScene>,
    val engineUsed: String,
    val isLiveAi: Boolean,
)

enum class VoiceDialect(val titleAr: String, val titleEn: String, val localeTag: String) {
    EGYPTIAN_ARABIC("العربية المصرية", "Egyptian Arabic", "ar-EG"),
    MSA_ARABIC("العربية الفصحى", "Modern Standard Arabic", "ar-SA"),
    ENGLISH_US("الإنجليزية", "English (US)", "en-US"),
}

enum class VoiceRole(val titleAr: String, val titleEn: String, val pitchOffset: Float, val rateOffset: Float) {
    MALE_NARRATOR("معلّق صوتي (رجل)", "Male Narrator", 0.86f, 0.96f),
    FEMALE_NARRATOR("معلّقة صوتية (أنثى)", "Female Narrator", 1.15f, 1.0f),
    STORYTELLER("راوي قصص درامي", "Storytelling Voice", 0.92f, 0.90f),
    EDUCATIONAL("صوت تعليمي واضح", "Educational Voice", 1.0f, 1.02f),
}

enum class VoiceEmotion(val titleAr: String, val titleEn: String, val pitchMult: Float, val speedMult: Float) {
    INSPIRING("ملهم وحماسي", "Inspiring", 1.04f, 1.02f),
    DRAMATIC("درامي عميق", "Dramatic", 0.92f, 0.92f),
    MYSTERIOUS("غامض", "Mysterious", 0.88f, 0.88f),
    CALM("هادئ", "Calm", 0.98f, 0.90f),
    ENERGETIC("سريع وحيوي", "Energetic", 1.08f, 1.12f),
}

enum class BgMusicMood(val titleAr: String, val titleEn: String) {
    GRAPHITE_LOFI("نغمات رسم هادئة", "Graphite Lo-Fi"),
    EPIC_ORCHESTRA("موسيقى ملحميّة", "Epic Cinematic"),
    COSMIC_AMBIENT("فضاء وأمبيانت", "Cosmic Ambient"),
    TECH_PULSE("إيقاع تقني حديث", "Tech Pulse"),
    NONE("بدون موسيقى", "No Music"),
}

data class AudioConfig(
    val dialect: VoiceDialect = VoiceDialect.EGYPTIAN_ARABIC,
    val role: VoiceRole = VoiceRole.STORYTELLER,
    val emotion: VoiceEmotion = VoiceEmotion.INSPIRING,
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val volume: Float = 0.9f,
    val bgMusic: BgMusicMood = BgMusicMood.GRAPHITE_LOFI,
    val musicVolume: Float = 0.35f,
    val sfxEnabled: Boolean = true,
    val ambientRainOrWind: Boolean = true,
    val syncSubtitles: Boolean = true,
)

enum class RenderStatus {
    NOT_RENDERED,
    RENDERING,
    READY,
    FAILED,
}

data class RenderState(
    val status: RenderStatus = RenderStatus.NOT_RENDERED,
    val progress: Float = 0f,
    val stageLabel: String = "",
    val filePath: String? = null,
    val fileSizeBytes: Long = 0L,
    val errorMessage: String? = null,
)

data class DemoVideoSpec(
    val index: Int,
    val slug: String,
    val titleAr: String,
    val titleEn: String,
    val descriptionAr: String,
    val descriptionEn: String,
    val categoryAr: String,
    val categoryEn: String,
    val style: VideoStyle,
    val durationSec: Int = 60,
    val aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_16_9,
    val coverKey: String,
    val creatorName: String = "NEGM AI Official",
    val viewsCount: Int,
    val downloadsCount: Int,
    val sharesCount: Int,
    val script: GeneratedScript,
)

data class AiEngineInfo(
    val id: String,
    val name: String,
    val categoryAr: String,
    val categoryEn: String,
    val isFreeTier: Boolean,
    val isAvailableNow: Boolean,
    val supportsAudio: Boolean,
    val supportsVideo: Boolean,
    val outputsSummary: String,
    val limitsAr: String,
    val limitsEn: String,
    val statusNoteAr: String,
    val statusNoteEn: String,
)

enum class SketchFilterPreset(
    val titleAr: String,
    val titleEn: String,
    val descAr: String,
    val descEn: String,
) {
    ORIGINAL(
        titleAr = "الأصلية",
        titleEn = "Original",
        descAr = "الصورة الخام بدون فلاتر رسم",
        descEn = "Unfiltered source imagery",
    ),
    GRAPHITE_PENCIL(
        titleAr = "قلم رصاص كربوني",
        titleEn = "Graphite Pencil",
        descAr = "خطوط جرافيت ناعمة وتظليل ورق رسم كلاسيكي",
        descEn = "Classic B&W anime graphite pencil on textured paper",
    ),
    MANGA_INK(
        titleAr = "حبر مانجا حاد",
        titleEn = "Manga Ink Line Art",
        descAr = "حواف حبر داكنة عالية التباين مع تنقيط مانجا",
        descEn = "Sharp black ink edges with subtle manga screentone",
    ),
    CHARCOAL_NOIR(
        titleAr = "فحم درامي عميق",
        titleEn = "Charcoal Noir",
        descAr = "ظلال فحمية سينمائية عميقة وإضاءة متباينة",
        descEn = "Dramatic deep charcoal shadows and soft highlights",
    ),
    CROSSHATCH_SKETCH(
        titleAr = "تهشير يدوي متقاطع",
        titleEn = "Cross-Hatch Sketch",
        descAr = "تظليل خطوط متقاطعة يحاكي الرسم اليدوي بالحبر",
        descEn = "Hand-drawn diagonal cross-hatching driven by shading",
    ),
    CYAN_BLUEPRINT(
        titleAr = "مخطط أنيمي أزرق",
        titleEn = "Cyber Ink Blueprint",
        descAr = "خطوط حبر أزرق كهربائي على خلفية استوديو داكنة",
        descEn = "Electric-cyan anime line art on deep obsidian paper",
    ),
}

data class PencilStudioConfig(
    val preset: SketchFilterPreset = SketchFilterPreset.GRAPHITE_PENCIL,
    val lineStrength: Float = 1.15f,
    val contrast: Float = 1.2f,
    val textureIntensity: Float = 0.45f,
    val invertInk: Boolean = false,
)

