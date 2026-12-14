package com.example.engine

import com.example.model.AspectRatioOption
import com.example.model.DemoVideoSpec
import com.example.model.GeneratedScript
import com.example.model.ScriptScene
import com.example.model.TransitionType
import com.example.model.VideoStyle

object DemoLibraryCatalog {

    private data class SeedSpec(
        val index: Int,
        val slug: String,
        val titleAr: String,
        val titleEn: String,
        val categoryAr: String,
        val categoryEn: String,
        val style: VideoStyle,
        val aspect: AspectRatioOption = AspectRatioOption.RATIO_16_9,
        val coverKey: String,
        val hookAr: String,
        val hookEn: String,
    )

    private val seeds = listOf(
        SeedSpec(1, "negm-anime-001", "رسام الحلم الصامت", "The Silent Dream Sketcher", "أنيمي تحفيزي", "Motivational Anime", VideoStyle.PENCIL_ANIME, coverKey = "pencil",
            hookAr = "شاب يرسم مستقبله بقلم رصاص مكسور وسط مدينة لا تنام", hookEn = "A young artist draws his future with a broken graphite pencil in a sleepless city"),
        SeedSpec(2, "negm-mystery-002", "الرسالة المختفية في القطار", "The Missing Train Letter", "قصة غموض", "Mystery", VideoStyle.STORYTELLING, coverKey = "cinema",
            hookAr = "ظرف مختوم بتاريخ من المستقبل يظهر في مقصورة مهجورة", hookEn = "A sealed envelope dated ten years ahead appears inside an abandoned train car"),
        SeedSpec(3, "negm-scifi-003", "بوابة المدار السابع", "Gate of Orbit Seven", "خيال علمي", "Sci-Fi", VideoStyle.CINEMATIC_ANIME, coverKey = "space",
            hookAr = "إشارة راديو غامضة تصل من خلف قمر المشتري المتجمد", hookEn = "An unknown radio pulse arrives from beneath Europa's frozen ocean"),
        SeedSpec(4, "negm-history-004", "مكتبة الإسكندرية المضيئة", "Lanterns of Alexandria", "قصة تاريخية", "History", VideoStyle.EDUCATIONAL, coverKey = "hero",
            hookAr = "رحلة بصرية داخل أعظم منارة للعلم في العالم القديم", hookEn = "A visual journey inside the greatest beacon of knowledge in antiquity"),
        SeedSpec(5, "negm-human-005", "صانع الساعات العجوز", "The Old Clockmaker", "قصة إنسانية", "Human Story", VideoStyle.PENCIL_ANIME, coverKey = "pencil",
            hookAr = "حكاية أب يعيد ضبط الزمن ليصنع لحظة وداع لا تُنسى", hookEn = "A father repairs one last timepiece to gift his daughter an unforgettable moment"),
        SeedSpec(6, "negm-science-006", "لماذا لا تسقط الأقمار؟", "Why Moons Never Fall", "حقائق علمية", "Science Facts", VideoStyle.EDUCATIONAL, coverKey = "space",
            hookAr = "الجاذبية والسرعة المدارية في 60 ثانية بصرية مبسطة", hookEn = "Gravity and orbital velocity explained visually in sixty seconds"),
        SeedSpec(7, "negm-space-007", "ما وراء أفق الحدث", "Beyond the Event Horizon", "الفضاء", "Space", VideoStyle.EDUCATIONAL, coverKey = "space",
            hookAr = "ماذا يحدث للضوء والزمن عند الاقتراب من ثقب أسود عملاق", hookEn = "What happens to light and time as you cross a supermassive black hole"),
        SeedSpec(8, "negm-ai-008", "كيف تفكر الشبكات العصبية؟", "How Neural Minds See", "الذكاء الاصطناعي", "Artificial Intelligence", VideoStyle.EDUCATIONAL, coverKey = "hero",
            hookAr = "من البكسل الأول إلى مشهد سينمائي كامل بالذكاء الاصطناعي", hookEn = "From raw pixels to full cinema scenes through modern neural architectures"),
        SeedSpec(9, "negm-edu-009", "أسرار الخوارزميات السريعة", "The Art of Fast Algorithms", "فيديو تعليمي", "Educational", VideoStyle.EDUCATIONAL, coverKey = "hero",
            hookAr = "كيف تختصر ساعات الحساب إلى أجزاء من الثانية", hookEn = "How elegant sorting turns hours of computation into milliseconds"),
        SeedSpec(10, "negm-success-010", "من غرفة صغيرة إلى العالم", "From a Small Desk to the World", "قصة نجاح", "Success Story", VideoStyle.STORYTELLING, coverKey = "cinema",
            hookAr = "مطور شاب يبدأ بحاسوب قديم ويطلق منصته لملايين المستخدمين", hookEn = "A lone builder starts on an old laptop and scales a platform to millions"),
        SeedSpec(11, "negm-future-011", "مدن 2050 الطافية", "Floating Cities of 2050", "المستقبل", "Future", VideoStyle.CINEMATIC_ANIME, coverKey = "cinema",
            hookAr = "نظرة سينمائية على مدن الطاقة النظيفة فوق المحيطات", hookEn = "A cinematic glimpse into solar-powered oceanic habitats of 2050"),
        SeedSpec(12, "negm-adventure-012", "رحلة الوادي المعلق", "Voyage to the Hanging Valley", "مغامرة", "Adventure", VideoStyle.PENCIL_ANIME, coverKey = "pencil",
            hookAr = "مستكشف يتسلق جسور الضباب بحثاً عن الخريطة المفقودة", hookEn = "An explorer crosses misty suspension bridges in search of a lost atlas"),
        SeedSpec(13, "negm-philosophy-013", "معنى الصبر في زمن السرعة", "Stillness in an Age of Speed", "فيديو فلسفي", "Philosophy", VideoStyle.STORYTELLING, coverKey = "pencil",
            hookAr = "تأمل بصري هادئ حول قيمة التأمل والتركيز العميق", hookEn = "A quiet visual meditation on patience and deep creative focus"),
        SeedSpec(14, "negm-friendship-014", "وعد على سطح المدرسة", "Promise on the Rooftop", "قصة صداقة", "Friendship", VideoStyle.PENCIL_ANIME, coverKey = "pencil",
            hookAr = "صديقان يتقاسمان كراسة رسم واحدة قبل أن تفرقهما المدن", hookEn = "Two friends share a single sketchbook before life sends them to distant cities"),
        SeedSpec(15, "negm-tech-015", "رقائق الفوتون الضوئية", "Photonic Chips Explained", "التكنولوجيا", "Technology", VideoStyle.EDUCATIONAL, coverKey = "hero",
            hookAr = "حين يحل الضوء محل الكهرباء داخل معالجات الجيل القادم", hookEn = "When beams of light replace electrons inside next-generation processors"),
        SeedSpec(16, "negm-fantasy-016", "حارس الريشة الفضية", "Guardian of the Silver Feather", "قصة خيالية", "Fantasy", VideoStyle.CINEMATIC_ANIME, coverKey = "cinema",
            hookAr = "ريشة مضيئة تمنح حاملها القدرة على إحياء الرسوم", hookEn = "A luminous feather grants its bearer the power to bring ink to life"),
        SeedSpec(17, "negm-inventions-017", "اختراع غيّر مسار الملاحة", "The Compass That Changed Seas", "الاختراعات", "Inventions", VideoStyle.EDUCATIONAL, coverKey = "space",
            hookAr = "كيف صنعت إبرة ممغنطة واحدة خريطة العالم الحديث", hookEn = "How a single magnetized needle unlocked the oceans of Earth"),
        SeedSpec(18, "negm-drama-018", "الرسالة الأخيرة قبل الرحيل", "Last Train at Midnight", "دراما قصيرة", "Short Drama", VideoStyle.STORYTELLING, coverKey = "cinema",
            hookAr = "مكالمة واحدة في محطة المطر تعيد وصل ما انقطع", hookEn = "One phone call at a rain-soaked station mends a decade of silence"),
        SeedSpec(19, "negm-facts-019", "5 حقائق مذهلة عن الدماغ", "5 Astonishing Brain Facts", "معلومات عامة", "General Facts", VideoStyle.SOCIAL_SHORTS, AspectRatioOption.RATIO_9_16, coverKey = "hero",
            hookAr = "طاقة عقلك البشري تكفي لإضاءة مصباح حيّ كامل", hookEn = "Your brain generates enough electrical pulses to power a beacon"),
        SeedSpec(20, "negm-motivation-020", "انهض وأكمل اللوحة", "Rise and Finish the Canvas", "تحفيز", "Motivation", VideoStyle.SOCIAL_SHORTS, AspectRatioOption.RATIO_9_16, coverKey = "pencil",
            hookAr = "لا تنتظر الإلهام المثالي؛ ابدأ بالخط الأول الآن", hookEn = "Never wait for perfect inspiration—draw the very first line today"),
        SeedSpec(21, "negm-pencil-021", "مبارزة القلم الرصاص", "Graphite Duel in Wind", "أنيمي Pencil Sketch", "Pencil Sketch Anime", VideoStyle.PENCIL_ANIME, coverKey = "pencil",
            hookAr = "تحريك يدوي كامل بظلال الفحم وخطوط الحركة السريعة", hookEn = "Full frame-by-frame hand-drawn pencil animation with dynamic speed lines"),
        SeedSpec(22, "negm-bw-anime-022", "محطة المطر الأبيض والأسود", "Monochrome Rain Station", "أنيمي أبيض وأسود", "B&W Anime", VideoStyle.PENCIL_ANIME, coverKey = "pencil",
            hookAr = "أنيمي أبيض وأسود بظلال سينمائية وتفاصيل جرافيت دقيقة", hookEn = "Black-and-white anime sketch with dramatic charcoal shadows and rain"),
        SeedSpec(23, "negm-cybercity-023", "طوكيو السحابية 2099", "Cloud Tokyo 2099", "مدينة مستقبلية", "Futuristic City", VideoStyle.CINEMATIC_ANIME, coverKey = "cinema",
            hookAr = "مطاردة أنيمي سينمائية بين أبراج النيون والمطر", hookEn = "A cinematic anime chase across rain-slicked neon skyscrapers"),
        SeedSpec(24, "negm-world-024", "أرخبيل الجزر المضيئة", "Archipelago of Light", "عالم خيالي", "Fantasy World", VideoStyle.CINEMATIC_ANIME, coverKey = "space",
            hookAr = "جزر معلّقة في السماء تحكمها تيارات السحب الذهبية", hookEn = "Skybound islands drifting along luminous stratospheric currents"),
        SeedSpec(25, "negm-doc-025", "نبض الصحراء الكبرى", "Pulse of the Great Desert", "وثائقي قصير", "Short Documentary", VideoStyle.EDUCATIONAL, coverKey = "hero",
            hookAr = "كيف تحولت بحار قديمة إلى أكبر صحراء مهيبة على الكوكب", hookEn = "How ancient inland seas transformed into Earth's grandest dunes"),
        SeedSpec(26, "negm-creativity-026", "سر الإلهام الإبداعي", "Anatomy of Creativity", "الإبداع", "Creativity", VideoStyle.STORYTELLING, coverKey = "pencil",
            hookAr = "كيف يولد العمل العظيم من مئة محاولة متواضعة", hookEn = "How masterpieces emerge from a hundred fearless rough sketches"),
        SeedSpec(27, "negm-courage-027", "الوقوف أمام العاصفة", "Standing Before the Storm", "الشجاعة", "Courage", VideoStyle.PENCIL_ANIME, coverKey = "pencil",
            hookAr = "لحظة تتغير فيها ملامح البطل من التردد إلى الثبات", hookEn = "The exact moment hesitation crystallizes into unshakeable courage"),
        SeedSpec(28, "negm-oceans-028", "أعماق خندق ماريانا", "Secrets of the Mariana Trench", "المحيطات", "Oceans", VideoStyle.EDUCATIONAL, coverKey = "space",
            hookAr = "كائنات مضيئة تعيش تحت ضغط هائل في أعمق نقطة بالمحيط", hookEn = "Bioluminescent wonders thriving miles beneath the ocean surface"),
        SeedSpec(29, "negm-planets-029", "رقصة الكواكب العملاقة", "Dance of the Gas Giants", "الكواكب", "Planets", VideoStyle.EDUCATIONAL, coverKey = "space",
            hookAr = "عواصف المشتري وحلقات زحل في جولة كونية خاطفة", hookEn = "Jupiter's crimson storms and Saturn's rings in a cosmic flyby"),
        SeedSpec(30, "negm-space-adv-030", "النجاة في سديم أوريون", "Escape from Orion Nebula", "مغامرة في الفضاء", "Space Adventure", VideoStyle.CINEMATIC_ANIME, coverKey = "space",
            hookAr = "طيار شاب يقود سفينته عبر عاصفة غبار نجمي متوهج", hookEn = "A rookie pilot threads a starship through an electric stellar storm"),
        SeedSpec(31, "negm-ancient-031", "هندسة الأهرامات الخفية", "Geometry of the Ancient Pyramids", "التاريخ القديم", "Ancient History", VideoStyle.EDUCATIONAL, coverKey = "hero",
            hookAr = "دقة الفلك والهندسة التي أبهرت العلماء لآلاف السنين", hookEn = "Astronomical precision engineered into stone five millennia ago"),
        SeedSpec(32, "negm-triumph-032", "انتصار الدقيقة الأخيرة", "Final Minute Triumph", "قصة عن النجاح", "Triumph Story", VideoStyle.SOCIAL_SHORTS, AspectRatioOption.RATIO_9_16, coverKey = "cinema",
            hookAr = "حين يتساوى الجميع في التعب، يصنع الإصرار الفارق", hookEn = "When everyone is exhausted, relentless discipline writes the win"),
        SeedSpec(33, "negm-nature-033", "لغة الأشجار السرية", "The Secret Language of Forests", "أسرار الطبيعة", "Nature Secrets", VideoStyle.EDUCATIONAL, coverKey = "pencil",
            hookAr = "كيف تتبادل الغابات الإشارات والغذاء تحت التربة", hookEn = "How ancient trees share nutrients and warnings beneath the soil"),
        SeedSpec(34, "negm-detective-034", "ملف الساعة الثالثة", "The 3 AM Casefile", "قصة بوليسية", "Detective Story", VideoStyle.STORYTELLING, coverKey = "cinema",
            hookAr = "محقق يربط بين ثلاث لوحات مرسومة في مسرح الجريمة", hookEn = "A detective decodes three graphite sketches left at the scene"),
        SeedSpec(35, "negm-future-tech-035", "مصاعد الفضاء الذكية", "Orbital Space Elevators", "اختراعات مستقبلية", "Future Inventions", VideoStyle.EDUCATIONAL, coverKey = "space",
            hookAr = "أنابيب الكربون النانوية التي قد تصل الأرض بالمدار", hookEn = "Carbon nanotube tethers linking Earth directly to low orbit"),
        SeedSpec(36, "negm-tech-story-036", "الروبوت الذي تعلّم الرسم", "The Robot Who Learned to Sketch", "قصة تكنولوجيا", "Tech Story", VideoStyle.PENCIL_ANIME, coverKey = "pencil",
            hookAr = "آلة تكتشف جمال الخط البشري غير المثالي", hookEn = "An AI arm discovers the soul hidden inside imperfect pencil lines"),
        SeedSpec(37, "negm-kids-edu-037", "مغامرة قطرة المطر", "Adventure of Little Raindrop", "تعليمي للأطفال", "Kids Education", VideoStyle.EDUCATIONAL, coverKey = "hero",
            hookAr = "دورة المياه في الطبيعة بقصة ممتعة وألوان مبهرة", hookEn = "The water cycle told as a joyful animated journey for kids"),
        SeedSpec(38, "negm-cinematic-038", "ظلال السيف البنفسجي", "Shadows of the Violet Blade", "أنيمي سينمائي", "Cinematic Anime", VideoStyle.CINEMATIC_ANIME, coverKey = "cinema",
            hookAr = "مشهد أنيمي سينمائي بإضاءة درامية وحركة كاميرا مذهلة", hookEn = "Cinematic anime sequence with dramatic rim lighting and sweeping camera"),
        SeedSpec(39, "negm-growth-039", "قاعدة الواحد بالمئة يومياً", "The 1% Daily Compound", "تطوير الذات", "Self Growth", VideoStyle.SOCIAL_SHORTS, AspectRatioOption.RATIO_9_16, coverKey = "hero",
            hookAr = "تحسّن بسيط كل يوم يصنع قفزة هائلة خلال عام واحد", hookEn = "Tiny daily improvements compound into extraordinary transformation"),
        SeedSpec(40, "negm-film-040", "نجم ما بعد الغسق", "Star Beyond Dusk", "فيلم قصير خيالي", "Sci-Fi Short Film", VideoStyle.CINEMATIC_ANIME, coverKey = "space",
            hookAr = "فيلم قصير خيالي مدته دقيقة عن أمل يضيء المجرة", hookEn = "A 60-second sci-fi short film about a beacon rekindling a quiet galaxy"),
    )

    val allVideos: List<DemoVideoSpec> by lazy {
        seeds.map { seed ->
            val scenes = build60SecondScenes(seed)
            val fullScript = scenes.joinToString("\n\n") { "[${it.title}] ${it.voiceoverText}" }
            DemoVideoSpec(
                index = seed.index,
                slug = seed.slug,
                titleAr = seed.titleAr,
                titleEn = seed.titleEn,
                descriptionAr = seed.hookAr,
                descriptionEn = seed.hookEn,
                categoryAr = seed.categoryAr,
                categoryEn = seed.categoryEn,
                style = seed.style,
                durationSec = 60,
                aspectRatio = seed.aspect,
                coverKey = seed.coverKey,
                viewsCount = 1200 + seed.index * 340,
                downloadsCount = 240 + seed.index * 55,
                sharesCount = 95 + seed.index * 24,
                script = GeneratedScript(
                    title = "${seed.titleAr} | ${seed.titleEn}",
                    description = seed.hookAr,
                    fullScript = fullScript,
                    characterBible = "Consistent character silhouette and costume design locked across all 5 scenes for ${seed.titleEn}.",
                    musicMood = seed.style.subtitleEn,
                    scenes = scenes,
                    engineUsed = "NEGM AI Studio Director",
                    isLiveAi = false,
                ),
            )
        }
    }

    fun findBySlug(slug: String): DemoVideoSpec? = allVideos.firstOrNull { it.slug == slug }

    private fun build60SecondScenes(seed: SeedSpec): List<ScriptScene> {
        val durations = listOf(10, 12, 14, 12, 12) // Exact 60s total
        val cameras = listOf(
            "Slow establishing pan",
            "Medium tracking dolly",
            "Dramatic close-up push",
            "Dynamic orbital sweep",
            "Wide hero pull-back",
        )
        val sfx = listOf(
            "Atmospheric wind & pencil texture",
            "Rhythmic pulse riser",
            "Crystalline impact chime",
            "Cinematic whoosh transition",
            "Warm harmonic resolve",
        )
        return durations.mapIndexed { idx, dur ->
            val num = idx + 1
            val vo = when (num) {
                1 -> seed.hookAr
                2 -> "تتحرك المشاهد بإيقاع متصاعد لتكشف تفاصيل ${seed.categoryAr} خطوة بخطوة."
                3 -> "في قلب اللحظة الحاسمة، تتحد الإضاءة والحركة لصناعة أثر بصري لا يُنسى."
                4 -> "كل تفصيلة في ${seed.titleAr} تخدم القصة وتحافظ على ثبات الشخصية والألوان."
                else -> "NEGM AI STUDIO — ${seed.titleEn}."
            }
            ScriptScene(
                sceneNumber = num,
                durationSec = dur,
                title = "${seed.titleAr} • S$num",
                backgroundDesc = "${seed.style.titleEn} environment for ${seed.titleEn} scene $num",
                characterAction = "Consistent subject motion & expressive framing ($num/5)",
                motionDesc = "Smooth animated motion, parallax depth, and dynamic strokes",
                cameraInstruction = cameras[idx],
                sfxCue = sfx[idx],
                musicMood = seed.style.subtitleEn,
                voiceoverText = vo,
                subtitleText = vo,
                transition = if (seed.style == VideoStyle.PENCIL_ANIME) TransitionType.PENCIL_DISSOLVE else TransitionType.CINEMATIC_FADE,
            )
        }
    }
}
