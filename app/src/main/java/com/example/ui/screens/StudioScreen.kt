package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoSettings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AspectRatioOption
import com.example.model.BgMusicMood
import com.example.model.PrivacyLevel
import com.example.model.RenderStatus
import com.example.model.ScriptScene
import com.example.model.VideoQuality
import com.example.model.VideoStyle
import com.example.model.VoiceDialect
import com.example.model.VoiceEmotion
import com.example.model.VoiceRole
import com.example.ui.components.GlassCard
import com.example.ui.components.LiveAnimatedSceneCanvas
import com.example.ui.components.StatusPill
import com.example.ui.theme.NegmAmber
import com.example.ui.theme.NegmElectricBlue
import com.example.ui.theme.NegmEmerald
import com.example.ui.theme.NegmTextSecondary
import com.example.ui.theme.NegmViolet
import com.example.viewmodel.AiScriptUiState
import com.example.viewmodel.StoryboardArtUiState
import com.example.viewmodel.StudioViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
    viewModel: StudioViewModel,
    isArabic: Boolean,
    onOpenEditor: () -> Unit,
    onWatchRendered: (String) -> Unit,
) {
    val ws by viewModel.workspace.collectAsStateWithLifecycle()
    val scriptState by viewModel.scriptState.collectAsStateWithLifecycle()
    val artState by viewModel.artState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var feedbackBanner by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker for Image-to-Video
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setPickedImageUri(uri.toString())
        }
    }

    val previewScene = ws.script?.scenes?.getOrNull(ws.selectedSceneIndex) ?: ScriptScene(
        sceneNumber = 1,
        durationSec = 12,
        title = if (isArabic) "معاينة الاستوديو" else "Studio Preview",
        backgroundDesc = ws.selectedStyle.subtitleEn,
        characterAction = "Protagonist in dynamic motion",
        motionDesc = "Wind & parallax strokes",
        cameraInstruction = "Cinematic pan",
        sfxCue = "Ambient wind",
        musicMood = ws.audioConfig.bgMusic.titleEn,
        voiceoverText = ws.promptIdea.ifBlank { if (isArabic) "أبدع بلا حدود مع NEGM AI" else "Create Beyond Imagination" },
        subtitleText = ws.promptIdea.ifBlank { if (isArabic) "أبدع بلا حدود مع NEGM AI" else "Create Beyond Imagination" },
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Pipeline Header
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isArabic) "استوديو الإنتاج المتكامل" else "Unified AI Video Studio",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    StatusPill(
                        text = if (isArabic) ws.selectedStyle.titleAr else ws.selectedStyle.titleEn,
                        color = NegmElectricBlue,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Script → Storyboard → Animation → Arabic Voice → SFX & Music → Subtitles → MP4",
                    style = MaterialTheme.typography.labelSmall,
                    color = NegmTextSecondary,
                )
            }
        }

        // Live Animated Preview
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                LiveAnimatedSceneCanvas(
                    style = ws.selectedStyle,
                    scene = previewScene,
                    title = ws.script?.title ?: "NEGM AI STUDIO",
                    aspectRatio = ws.aspectRatio,
                    isPlaying = true,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("studio_pick_image_btn"),
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "صورة مرجعية (Image2Video)" else "Attach Image")
                    }
                    OutlinedButton(
                        onClick = onOpenEditor,
                        modifier = Modifier.testTag("studio_open_editor_btn"),
                    ) {
                        Icon(Icons.Default.VideoSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "فتح المحرر" else "Timeline Editor")
                    }
                }
            }
        }

        // Video Style Selector
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isArabic) "1. نمط الفيديو" else "1. Video Style",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    VideoStyle.entries.forEach { style ->
                        FilterChip(
                            selected = ws.selectedStyle == style,
                            onClick = { viewModel.setStyle(style) },
                            label = { Text(if (isArabic) style.titleAr else style.titleEn) },
                            modifier = Modifier.testTag("style_chip_${style.name}"),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isArabic) ws.selectedStyle.subtitleAr else ws.selectedStyle.subtitleEn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = NegmElectricBlue,
                )
            }
        }

        // AI Script Writer
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isArabic) "2. كاتب السيناريو بالذكاء الاصطناعي" else "2. AI Script Writer",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = ws.promptIdea,
                    onValueChange = { viewModel.setPromptIdea(it) },
                    label = {
                        Text(
                            if (isArabic) "اكتب فكرة الفيديو (مثال: قصة أنيمي عن تحقيق الحلم)"
                            else "Enter your video idea (e.g., Anime story of resilience)",
                        )
                    },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_prompt_input"),
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { viewModel.generateScriptWithAi() },
                        enabled = scriptState !is AiScriptUiState.Streaming,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("generate_script_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = NegmViolet),
                    ) {
                        if (scriptState is AiScriptUiState.Streaming) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isArabic) "توليد السيناريو والمشاهد" else "Generate Script & Scenes")
                        }
                    }
                }

                when (val st = scriptState) {
                    is AiScriptUiState.Streaming -> {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            text = if (isArabic) "جاري كتابة السيناريو والمشاهد..." else "Streaming script & scene breakdown...",
                            style = MaterialTheme.typography.labelSmall,
                            color = NegmElectricBlue,
                        )
                    }
                    is AiScriptUiState.Error -> {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = st.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    is AiScriptUiState.Ready -> {
                        Spacer(Modifier.height(10.dp))
                        StatusPill(text = st.script.engineUsed, color = if (st.script.isLiveAi) NegmEmerald else NegmAmber)
                        Spacer(Modifier.height(6.dp))
                        Text(text = st.script.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = st.script.characterBible,
                            style = MaterialTheme.typography.bodyMedium,
                            color = NegmTextSecondary,
                        )
                    }
                    AiScriptUiState.Idle -> {}
                }
            }
        }

        // Storyboard Scenes & Optional Nano Banana Frame Generation
        ws.script?.let { activeScript ->
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isArabic) "3. لوحة القصة (${activeScript.scenes.size} مشاهد)"
                            else "3. Storyboard (${activeScript.scenes.size} Scenes)",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        OutlinedButton(
                            onClick = { viewModel.generateStoryboardArtForSelectedScene() },
                            enabled = artState !is StoryboardArtUiState.Loading,
                            modifier = Modifier.testTag("generate_scene_art_btn"),
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isArabic) "رسم المشهد AI" else "AI Frame Art")
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(activeScript.scenes) { idx, scene ->
                            val selected = idx == ws.selectedSceneIndex
                            GlassCard(
                                modifier = Modifier
                                    .width(220.dp)
                                    .clickable { viewModel.selectSceneForEdit(idx) },
                                borderColor = if (selected) NegmElectricBlue else NegmViolet.copy(alpha = 0.25f),
                            ) {
                                Text(
                                    text = "${scene.sceneNumber}. ${scene.title} (${scene.durationSec}s)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) NegmElectricBlue else Color.White,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = scene.cameraInstruction,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NegmAmber,
                                )
                                Text(
                                    text = scene.voiceoverText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NegmTextSecondary,
                                    maxLines = 3,
                                )
                            }
                        }
                    }

                    when (val a = artState) {
                        is StoryboardArtUiState.Loading -> {
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                text = if (isArabic) "جاري توليد إطار المشهد عبر Nano Banana 2.1 (قد يستغرق 30-60 ثانية)..."
                                else "Generating storyboard frame via Nano Banana 2.1 (30-60s)...",
                                style = MaterialTheme.typography.labelSmall,
                                color = NegmElectricBlue,
                            )
                        }
                        is StoryboardArtUiState.Ready -> {
                            Spacer(Modifier.height(10.dp))
                            Image(
                                bitmap = a.bitmap.asImageBitmap(),
                                contentDescription = "AI Storyboard Frame",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                                contentScale = ContentScale.Crop,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (isArabic) "تطبيق فلتر Pencil Anime الفوري على الصورة:" else "Apply Quick Pencil Sketch Filter:",
                                style = MaterialTheme.typography.labelLarge,
                                color = NegmElectricBlue,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                com.example.model.SketchFilterPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { viewModel.applyQuickSketchPresetToStoryboardArt(preset) },
                                        label = { Text(if (isArabic) preset.titleAr else preset.titleEn) },
                                    )
                                }
                            }
                        }
                        is StoryboardArtUiState.Error -> {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = a.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        StoryboardArtUiState.Idle -> {}
                    }
                }
            }
        }

        // AI Audio Studio
        item {
            val audio = ws.audioConfig
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isArabic) "4. استوديو الصوت والموسيقى AI" else "4. AI Audio & Voice Studio",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    viewModel.audioEngine.speakPreview(
                                        text = previewScene.voiceoverText,
                                        config = audio,
                                    )
                                    viewModel.audioEngine.playAmbientMusicPreview(audio.bgMusic, 5)
                                }
                            },
                            modifier = Modifier.testTag("audio_preview_btn"),
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isArabic) "معاينة" else "Preview")
                        }
                        OutlinedButton(onClick = { viewModel.audioEngine.stopPreview() }) {
                            Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(if (isArabic) "اللهجة واللغة" else "Language / Dialect", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VoiceDialect.entries.forEach { d ->
                        FilterChip(
                            selected = audio.dialect == d,
                            onClick = { viewModel.setAudioConfig(audio.copy(dialect = d)) },
                            label = { Text(if (isArabic) d.titleAr else d.titleEn) },
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(if (isArabic) "نوع الصوت" else "Voice Role", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VoiceRole.entries.forEach { r ->
                        FilterChip(
                            selected = audio.role == r,
                            onClick = { viewModel.setAudioConfig(audio.copy(role = r)) },
                            label = { Text(if (isArabic) r.titleAr else r.titleEn) },
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(if (isArabic) "المشاعر والأسلوب" else "Emotion", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VoiceEmotion.entries.forEach { em ->
                        FilterChip(
                            selected = audio.emotion == em,
                            onClick = { viewModel.setAudioConfig(audio.copy(emotion = em)) },
                            label = { Text(if (isArabic) em.titleAr else em.titleEn) },
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${if (isArabic) "السرعة" else "Speed"}: ${"%.2f".format(audio.speed)}x • ${if (isArabic) "النبرة" else "Pitch"}: ${"%.2f".format(audio.pitch)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = NegmElectricBlue,
                )
                Slider(
                    value = audio.speed,
                    onValueChange = { viewModel.setAudioConfig(audio.copy(speed = it)) },
                    valueRange = 0.6f..1.6f,
                )
                Slider(
                    value = audio.pitch,
                    onValueChange = { viewModel.setAudioConfig(audio.copy(pitch = it)) },
                    valueRange = 0.7f..1.4f,
                )

                Text(if (isArabic) "الموسيقى الخلفية" else "Background Music", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BgMusicMood.entries.forEach { m ->
                        FilterChip(
                            selected = audio.bgMusic == m,
                            onClick = { viewModel.setAudioConfig(audio.copy(bgMusic = m)) },
                            label = { Text(if (isArabic) m.titleAr else m.titleEn) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (isArabic) "مؤثرات صوتية + ترجمة متزامنة" else "SFX + Synced Subtitles")
                    Switch(
                        checked = audio.sfxEnabled && audio.syncSubtitles,
                        onCheckedChange = {
                            viewModel.setAudioConfig(audio.copy(sfxEnabled = it, syncSubtitles = it))
                        },
                    )
                }
            }
        }

        // Export & Render MP4 Controls
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isArabic) "5. الجودة والأبعاد وتصدير MP4 الحقيقي" else "5. Quality, Aspect & Real MP4 Export",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoQuality.entries.forEach { q ->
                        FilterChip(
                            selected = ws.quality == q,
                            onClick = { viewModel.setQuality(q) },
                            label = { Text(q.label) },
                        )
                    }
                    AspectRatioOption.entries.forEach { ar ->
                        FilterChip(
                            selected = ws.aspectRatio == ar,
                            onClick = { viewModel.setAspectRatio(ar) },
                            label = { Text(ar.label) },
                        )
                    }
                    PrivacyLevel.entries.forEach { p ->
                        FilterChip(
                            selected = ws.privacy == p,
                            onClick = { viewModel.setPrivacy(p) },
                            label = { Text(if (isArabic) p.titleAr else p.titleEn) },
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { viewModel.renderCurrentProjectMp4() },
                    enabled = ws.renderState.status != RenderStatus.RENDERING,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("render_mp4_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = NegmElectricBlue, contentColor = Color(0xFF04101A)),
                ) {
                    Icon(Icons.Default.MovieCreation, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (ws.renderState.status == RenderStatus.RENDERING) {
                            "${(ws.renderState.progress * 100).toInt()}% • ${ws.renderState.stageLabel}"
                        } else if (isArabic) {
                            "تجميع وتصدير فيديو MP4 حقيقي"
                        } else {
                            "Render & Export Real MP4"
                        }
                    )
                }

                if (ws.renderState.status == RenderStatus.RENDERING) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { ws.renderState.progress },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (ws.renderState.status == RenderStatus.READY) {
                    Spacer(Modifier.height(12.dp))
                    val sizeKb = (ws.renderState.fileSizeBytes / 1024).coerceAtLeast(1)
                    StatusPill(
                        text = if (isArabic) "ملف MP4 جاهز ($sizeKb KB)" else "MP4 Ready ($sizeKb KB)",
                        color = NegmEmerald,
                    )
                    Spacer(Modifier.height(8.dp))
                    val slug = "negm-${ws.activeProjectId.lowercase().replace(Regex("[^a-z0-9\\-]"), "-")}"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { onWatchRendered(slug) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isArabic) "تشغيل" else "Play")
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.downloadMp4ToGallery(
                                    slug = slug,
                                    title = ws.script?.title ?: "NEGM_Video",
                                    sourcePath = ws.renderState.filePath,
                                ) { msg -> feedbackBanner = msg }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isArabic) "تنزيل" else "Save")
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.shareVideo(
                                    context = context,
                                    slug = slug,
                                    title = ws.script?.title ?: "NEGM AI Video",
                                    filePath = ws.renderState.filePath,
                                )
                            },
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (!ws.renderState.errorMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = ws.renderState.errorMessage!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                if (!feedbackBanner.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(text = feedbackBanner!!, style = MaterialTheme.typography.bodyMedium, color = NegmEmerald)
                }
            }
        }
    }
}
