package com.example.viewmodel

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.FirebaseRuntime
import com.example.core.SettingsRepository
import com.example.core.UserSettings
import com.example.data.local.DemoRenderEntity
import com.example.data.local.DownloadHistoryEntity
import com.example.data.local.LocalLogEntity
import com.example.data.local.NegmDatabase
import com.example.data.local.ProjectEntity
import com.example.data.local.StudioJsonCodec
import com.example.data.remote.FirestoreRepository
import com.example.engine.AiAudioEngine
import com.example.engine.AiEngineManager
import com.example.engine.AiScriptEngine
import com.example.engine.DemoLibraryCatalog
import com.example.engine.OfflineScriptDirector
import com.example.engine.PencilSketchFilterEngine
import com.example.engine.RenderConfig
import com.example.engine.VideoRendererEngine
import com.example.model.AiEngineInfo
import com.example.model.AspectRatioOption
import com.example.model.AudioConfig
import com.example.model.CreatorProfileDoc
import com.example.model.DemoVideoSpec
import com.example.model.GeneratedScript
import com.example.model.PencilStudioConfig
import com.example.model.PrivacyLevel
import com.example.model.ProjectStatus
import com.example.model.PublicVideoDoc
import com.example.model.RenderState
import com.example.model.RenderStatus
import com.example.model.ScriptScene
import com.example.model.SketchFilterPreset
import com.example.model.SketchPresetDoc
import com.example.model.TransitionType
import com.example.model.VideoCommentDoc
import com.example.model.VideoProjectDoc
import com.example.model.VideoQuality
import com.example.model.VideoStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private const val TAG = "StudioViewModel"

sealed interface AiScriptUiState {
    data object Idle : AiScriptUiState
    data class Streaming(val rawBuffer: String) : AiScriptUiState
    data class Ready(val script: GeneratedScript) : AiScriptUiState
    data class Error(val message: String) : AiScriptUiState
}

sealed interface StoryboardArtUiState {
    data object Idle : StoryboardArtUiState
    data object Loading : StoryboardArtUiState
    data class Ready(val bitmap: Bitmap) : StoryboardArtUiState
    data class Error(val message: String) : StoryboardArtUiState
}

data class StudioWorkspaceState(
    val activeProjectId: String = "proj_${System.currentTimeMillis()}",
    val promptIdea: String = "",
    val selectedStyle: VideoStyle = VideoStyle.PENCIL_ANIME,
    val aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_16_9,
    val quality: VideoQuality = VideoQuality.HD_720P,
    val privacy: PrivacyLevel = PrivacyLevel.PUBLIC,
    val audioConfig: AudioConfig = AudioConfig(),
    val script: GeneratedScript? = null,
    val selectedSceneIndex: Int = 0,
    val pickedImageUri: String? = null,
    val renderState: RenderState = RenderState(),
    val statusBanner: String? = null,
)

data class PencilStudioState(
    val prompt: String = "",
    val sourceBitmap: Bitmap? = null,
    val filteredBitmap: Bitmap? = null,
    val config: PencilStudioConfig = PencilStudioConfig(),
    val isProcessing: Boolean = false,
    val isGeneratingAiArt: Boolean = false,
    val savedSketchPath: String? = null,
    val statusMessage: String? = null,
)

class StudioViewModel @JvmOverloads constructor(
    application: Application,
    private val currentUserId: String = "local_creator",
    private val currentUserName: String = "NEGM Creator",
) : AndroidViewModel(application) {

    private val db = NegmDatabase.getInstance(application)
    private val settingsRepo = SettingsRepository(application)
    private val firestoreRepo = FirestoreRepository(application)
    private val scriptEngine = AiScriptEngine(application)
    val audioEngine = AiAudioEngine(application)
    val videoRenderer = VideoRendererEngine(application)
    val pencilFilterEngine = PencilSketchFilterEngine(application)

    val settings: StateFlow<UserSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSettings())

    val projects: StateFlow<List<ProjectEntity>> = db.projectDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val demoRenders: StateFlow<List<DemoRenderEntity>> = db.demoRenderDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val downloadHistory: StateFlow<List<DownloadHistoryEntity>> = db.downloadHistoryDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val localLogs: StateFlow<List<LocalLogEntity>> = db.localLogDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val cloudPublicVideos: StateFlow<List<PublicVideoDoc>> = firestoreRepo.observePublicVideos()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Cloud public videos unavailable: ${error.message}")
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val cloudCreators: StateFlow<List<CreatorProfileDoc>> = firestoreRepo.observeCreators()
        .catch { error ->
            if (error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val cloudSketchPresets: StateFlow<List<SketchPresetDoc>> = firestoreRepo.observeSketchPresets(currentUserId)
        .catch { error ->
            if (error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _workspace = MutableStateFlow(StudioWorkspaceState())
    val workspace: StateFlow<StudioWorkspaceState> = _workspace.asStateFlow()

    private val _pencilStudio = MutableStateFlow(PencilStudioState())
    val pencilStudio: StateFlow<PencilStudioState> = _pencilStudio.asStateFlow()

    private val _scriptState = MutableStateFlow<AiScriptUiState>(AiScriptUiState.Idle)
    val scriptState: StateFlow<AiScriptUiState> = _scriptState.asStateFlow()

    private val _artState = MutableStateFlow<StoryboardArtUiState>(StoryboardArtUiState.Idle)
    val artState: StateFlow<StoryboardArtUiState> = _artState.asStateFlow()

    private val _batchProgress = MutableStateFlow<Map<String, RenderState>>(emptyMap())
    val batchProgress: StateFlow<Map<String, RenderState>> = _batchProgress.asStateFlow()

    private val _isBatchRunning = MutableStateFlow(false)
    val isBatchRunning: StateFlow<Boolean> = _isBatchRunning.asStateFlow()

    private val _engines = MutableStateFlow<List<AiEngineInfo>>(AiEngineManager.getRegisteredEngines(application))
    val engines: StateFlow<List<AiEngineInfo>> = _engines.asStateFlow()

    private var batchJob: Job? = null
    private var filterJob: Job? = null

    init {
        viewModelScope.launch {
            if (firestoreRepo.isAvailable && currentUserId != "local_creator") {
                firestoreRepo.ensureUserAndCreatorProfile(
                    displayName = currentUserName,
                    preferredLanguage = if (settings.value.isArabic) "ar" else "en",
                )
            }
        }
        // Reconcile persisted demo render records with actual files on disk
        viewModelScope.launch {
            db.demoRenderDao().observeAll().collect { records ->
                val verified = records.associate { rec ->
                    val file = rec.filePath?.let { File(it) }
                    val realReady = rec.status == RenderStatus.READY.name && file != null && file.exists() && file.length() > 0L
                    rec.slug to RenderState(
                        status = when {
                            realReady -> RenderStatus.READY
                            rec.status == RenderStatus.FAILED.name -> RenderStatus.FAILED
                            else -> RenderStatus.NOT_RENDERED
                        },
                        progress = if (realReady) 1f else 0f,
                        filePath = if (realReady) rec.filePath else null,
                        fileSizeBytes = if (realReady) file!!.length() else 0L,
                        errorMessage = rec.errorMessage,
                    )
                }
                _batchProgress.update { current ->
                    val merged = current.toMutableMap()
                    verified.forEach { (slug, st) ->
                        if (merged[slug]?.status != RenderStatus.RENDERING) {
                            merged[slug] = st
                        }
                    }
                    merged
                }
            }
        }
    }

    fun refreshEngines() {
        _engines.value = AiEngineManager.getRegisteredEngines(getApplication())
    }

    fun toggleLanguage(isArabic: Boolean) {
        viewModelScope.launch { settingsRepo.setArabic(isArabic) }
    }

    fun updateDefaultQuality(q: VideoQuality) {
        viewModelScope.launch { settingsRepo.setDefaultQuality(q) }
        _workspace.update { it.copy(quality = q) }
    }

    fun updateDefaultAspectRatio(r: AspectRatioOption) {
        viewModelScope.launch { settingsRepo.setDefaultAspectRatio(r) }
        _workspace.update { it.copy(aspectRatio = r) }
    }

    fun setPromptIdea(text: String) {
        _workspace.update { it.copy(promptIdea = text) }
    }

    fun setStyle(style: VideoStyle) {
        _workspace.update { it.copy(selectedStyle = style) }
    }

    fun setAspectRatio(ratio: AspectRatioOption) {
        _workspace.update { it.copy(aspectRatio = ratio) }
    }

    fun setQuality(quality: VideoQuality) {
        _workspace.update { it.copy(quality = quality) }
    }

    fun setPrivacy(privacy: PrivacyLevel) {
        _workspace.update { it.copy(privacy = privacy) }
    }

    fun setAudioConfig(config: AudioConfig) {
        _workspace.update { it.copy(audioConfig = config) }
    }

    fun setPickedImageUri(uri: String?) {
        _workspace.update { state ->
            val currentScript = state.script
            val updatedScript = if (currentScript != null && uri != null) {
                val scenes = currentScript.scenes.mapIndexed { idx, sc ->
                    if (idx == state.selectedSceneIndex) sc.copy(imageOverlayPath = uri) else sc
                }
                currentScript.copy(scenes = scenes)
            } else currentScript
            state.copy(pickedImageUri = uri, script = updatedScript)
        }
    }

    fun selectSceneForEdit(index: Int) {
        _workspace.update { it.copy(selectedSceneIndex = index.coerceAtLeast(0)) }
    }

    fun updateSceneInEditor(index: Int, transform: (ScriptScene) -> ScriptScene) {
        _workspace.update { state ->
            val sc = state.script ?: return@update state
            val updated = sc.scenes.mapIndexed { i, scene -> if (i == index) transform(scene) else scene }
            state.copy(script = sc.copy(scenes = updated))
        }
        autoSaveCurrentDraft()
    }

    fun loadProjectIntoWorkspace(project: ProjectEntity) {
        val parsedScript = StudioJsonCodec.scriptFromJson(project.scriptJson)
        val parsedAudio = StudioJsonCodec.audioFromJson(project.audioConfigJson)
        val file = project.outputMp4Path?.let { File(it) }
        val fileExists = file != null && file.exists() && file.length() > 0L
        _workspace.value = StudioWorkspaceState(
            activeProjectId = project.id,
            promptIdea = project.description,
            selectedStyle = StudioJsonCodec.safeStyle(project.style),
            aspectRatio = StudioJsonCodec.safeAspect(project.aspectRatio),
            quality = StudioJsonCodec.safeQuality(project.quality),
            privacy = StudioJsonCodec.safePrivacy(project.privacy),
            audioConfig = parsedAudio,
            script = parsedScript,
            renderState = if (fileExists) {
                RenderState(RenderStatus.READY, 1f, "Ready", file!!.absolutePath, file.length())
            } else RenderState(),
        )
        if (parsedScript != null) {
            _scriptState.value = AiScriptUiState.Ready(parsedScript)
        }
    }

    fun loadDemoIntoEditor(demo: DemoVideoSpec) {
        _workspace.value = StudioWorkspaceState(
            activeProjectId = "remix_${demo.slug}_${System.currentTimeMillis()}",
            promptIdea = demo.descriptionAr,
            selectedStyle = demo.style,
            aspectRatio = demo.aspectRatio,
            quality = settings.value.defaultQuality,
            privacy = PrivacyLevel.PUBLIC,
            script = demo.script,
        )
        _scriptState.value = AiScriptUiState.Ready(demo.script)
    }

    fun generateScriptWithAi(customIdea: String? = null) {
        val idea = (customIdea ?: _workspace.value.promptIdea).trim()
        val style = _workspace.value.selectedStyle
        val isArabic = settings.value.isArabic
        viewModelScope.launch {
            _scriptState.value = AiScriptUiState.Streaming("")
            val result = scriptEngine.generateScript(
                ideaPrompt = idea,
                style = style,
                isArabic = isArabic,
                onStreamProgress = { raw ->
                    _scriptState.value = AiScriptUiState.Streaming(raw)
                },
            )
            result.onSuccess { generated ->
                _scriptState.value = AiScriptUiState.Ready(generated)
                _workspace.update {
                    it.copy(
                        promptIdea = idea.ifBlank { generated.description },
                        script = generated,
                        selectedSceneIndex = 0,
                        statusBanner = "${generated.engineUsed}",
                    )
                }
                autoSaveCurrentDraft()
                logEvent("INFO", "AiScriptEngine", "Generated script via ${generated.engineUsed}")
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Failed to generate script"
                _scriptState.value = AiScriptUiState.Error(msg)
                logEvent("ERROR", "AiScriptEngine", msg)
            }
        }
    }

    fun generateStoryboardArtForSelectedScene() {
        val ws = _workspace.value
        val scene = ws.script?.scenes?.getOrNull(ws.selectedSceneIndex) ?: return
        viewModelScope.launch {
            _artState.value = StoryboardArtUiState.Loading
            val prompt = "${scene.backgroundDesc}. ${scene.characterAction}. ${scene.cameraInstruction}"
            val res = scriptEngine.generateStoryboardImage(prompt, ws.selectedStyle, ws.aspectRatio)
            res.onSuccess { bmp ->
                _artState.value = StoryboardArtUiState.Ready(bmp)
                _pencilStudio.update { it.copy(sourceBitmap = bmp, prompt = prompt) }
                applyPencilFilterNow(bmp, _pencilStudio.value.config)
                logEvent("INFO", "NanoBanana", "Generated storyboard frame for scene ${scene.sceneNumber}")
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Image generation failed"
                _artState.value = StoryboardArtUiState.Error(msg)
                logEvent("ERROR", "NanoBanana", msg)
            }
        }
    }

    fun applyQuickSketchPresetToStoryboardArt(preset: SketchFilterPreset) {
        val current = (_artState.value as? StoryboardArtUiState.Ready)?.bitmap ?: return
        val source = _pencilStudio.value.sourceBitmap ?: current
        _pencilStudio.update { it.copy(sourceBitmap = source, config = it.config.copy(preset = preset)) }
        viewModelScope.launch {
            val filtered = pencilFilterEngine.applyFilter(source, _pencilStudio.value.config)
            _artState.value = StoryboardArtUiState.Ready(filtered)
            _pencilStudio.update { it.copy(filteredBitmap = filtered) }
            val saved = pencilFilterEngine.saveSketchToInternalFile(filtered, "storyboard_${preset.name.lowercase()}")
            setPickedImageUri(saved.absolutePath)
        }
    }

    fun setPencilPrompt(text: String) {
        _pencilStudio.update { it.copy(prompt = text) }
    }

    fun setPencilFilterConfig(config: PencilStudioConfig) {
        _pencilStudio.update { it.copy(config = config, statusMessage = null) }
        val src = _pencilStudio.value.sourceBitmap ?: return
        applyPencilFilterNow(src, config)
    }

    fun loadPencilSourceFromUri(uri: String) {
        viewModelScope.launch {
            _pencilStudio.update { it.copy(isProcessing = true, statusMessage = null) }
            val bmp = pencilFilterEngine.loadBitmapFromUriOrPath(uri)
            if (bmp != null) {
                _pencilStudio.update { it.copy(sourceBitmap = bmp) }
                applyPencilFilterNow(bmp, _pencilStudio.value.config)
            } else {
                _pencilStudio.update {
                    it.copy(
                        isProcessing = false,
                        statusMessage = if (settings.value.isArabic) "تعذر قراءة الصورة المختارة" else "Could not decode selected image",
                    )
                }
            }
        }
    }

    fun renderProceduralSourceForPencilStudio() {
        val ws = _workspace.value
        val activeScene = ws.script?.scenes?.getOrNull(ws.selectedSceneIndex) ?: OfflineScriptDirector.synthesize(
            idea = _pencilStudio.value.prompt.ifBlank { "Cinematic anime hero in dramatic lighting" },
            style = VideoStyle.CINEMATIC_ANIME,
            isArabic = settings.value.isArabic,
        ).scenes.first()
        val bmp = videoRenderer.renderPreviewBitmap(
            style = VideoStyle.CINEMATIC_ANIME,
            scene = activeScene,
            frameIdx = (System.currentTimeMillis() % 120).toInt(),
            sceneProgress = 0.45f,
            title = activeScene.title,
            width = 720,
            height = 405,
        )
        _pencilStudio.update { it.copy(sourceBitmap = bmp, statusMessage = null) }
        applyPencilFilterNow(bmp, _pencilStudio.value.config)
    }

    fun generateAiImageForPencilStudio(prompt: String) {
        val cleanPrompt = prompt.trim().ifBlank {
            "Anime protagonist standing on a rainy futuristic rooftop, dramatic rim light"
        }
        viewModelScope.launch {
            _pencilStudio.update { it.copy(isGeneratingAiArt = true, statusMessage = null) }
            val res = scriptEngine.generateStoryboardImage(
                scenePrompt = cleanPrompt,
                style = VideoStyle.CINEMATIC_ANIME,
                aspectRatio = _workspace.value.aspectRatio,
            )
            res.onSuccess { bmp ->
                _pencilStudio.update { it.copy(isGeneratingAiArt = false, sourceBitmap = bmp) }
                applyPencilFilterNow(bmp, _pencilStudio.value.config)
                logEvent("INFO", "PencilAnimeStudio", "Generated AI base frame & applied sketch filter")
            }.onFailure { err ->
                // Fallback to procedural cinema scene so user still gets immediate filtered sketch art even offline/without Blaze
                val scene = OfflineScriptDirector.synthesize(cleanPrompt, VideoStyle.CINEMATIC_ANIME, settings.value.isArabic).scenes.first()
                val fallbackBmp = videoRenderer.renderPreviewBitmap(
                    style = VideoStyle.CINEMATIC_ANIME,
                    scene = scene,
                    frameIdx = 24,
                    sceneProgress = 0.5f,
                    title = cleanPrompt.take(28),
                    width = 720,
                    height = 405,
                )
                _pencilStudio.update {
                    it.copy(
                        isGeneratingAiArt = false,
                        sourceBitmap = fallbackBmp,
                        statusMessage = if (settings.value.isArabic) {
                            "تعذر اتصال Nano Banana (${err.localizedMessage}); تم توليد إطار أنيمي محلي وتطبيق الفلتر عليه"
                        } else {
                            "Cloud art unavailable (${err.localizedMessage}); generated local anime frame with sketch filter"
                        },
                    )
                }
                applyPencilFilterNow(fallbackBmp, _pencilStudio.value.config)
            }
        }
    }

    private fun applyPencilFilterNow(source: Bitmap, config: PencilStudioConfig) {
        filterJob?.cancel()
        filterJob = viewModelScope.launch {
            _pencilStudio.update { it.copy(isProcessing = true) }
            val result = pencilFilterEngine.applyFilter(source, config)
            _pencilStudio.update { it.copy(filteredBitmap = result, isProcessing = false) }
        }
    }

    fun saveCurrentSketchToGallery() {
        val bmp = _pencilStudio.value.filteredBitmap ?: _pencilStudio.value.sourceBitmap ?: return
        viewModelScope.launch {
            val res = pencilFilterEngine.saveSketchToPicturesGallery(bmp, "NEGM_Pencil_Anime")
            res.onSuccess {
                _pencilStudio.update {
                    it.copy(
                        statusMessage = if (settings.value.isArabic) "تم حفظ الرسمة في Pictures/NEGM_AI_STUDIO" else "Saved sketch to Pictures/NEGM_AI_STUDIO",
                    )
                }
            }.onFailure { err ->
                _pencilStudio.update { it.copy(statusMessage = err.localizedMessage ?: "Save failed") }
            }
        }
    }

    fun applyCurrentSketchToVideoScene(onApplied: () -> Unit) {
        val bmp = _pencilStudio.value.filteredBitmap ?: _pencilStudio.value.sourceBitmap ?: return
        viewModelScope.launch {
            val file = pencilFilterEngine.saveSketchToInternalFile(bmp, "pencil_scene")
            _workspace.update { it.copy(selectedStyle = VideoStyle.PENCIL_ANIME) }
            setPickedImageUri(file.absolutePath)
            _pencilStudio.update {
                it.copy(
                    savedSketchPath = file.absolutePath,
                    statusMessage = if (settings.value.isArabic) "تم ربط الرسمة بالمشهد في استوديو الفيديو!" else "Sketch attached to active video scene!",
                )
            }
            onApplied()
        }
    }

    fun saveCurrentSketchPresetToCloud(name: String) {
        val cfg = _pencilStudio.value.config
        viewModelScope.launch {
            val res = firestoreRepo.saveSketchPreset(
                SketchPresetDoc(
                    userId = currentUserId,
                    name = name.ifBlank { cfg.preset.titleEn },
                    preset = cfg.preset.name,
                    lineStrength = cfg.lineStrength.toDouble(),
                    contrast = cfg.contrast.toDouble(),
                    textureIntensity = cfg.textureIntensity.toDouble(),
                    invertInk = cfg.invertInk,
                )
            )
            res.onSuccess {
                _pencilStudio.update {
                    it.copy(statusMessage = if (settings.value.isArabic) "تم حفظ الفلتر في سحابة Firebase" else "Saved preset to Firebase Cloud")
                }
            }.onFailure { err ->
                _pencilStudio.update {
                    it.copy(statusMessage = err.localizedMessage ?: "Cloud preset save failed")
                }
            }
        }
    }

    fun applyCloudSketchPreset(doc: SketchPresetDoc) {
        val preset = SketchFilterPreset.entries.firstOrNull { it.name == doc.preset } ?: SketchFilterPreset.GRAPHITE_PENCIL
        setPencilFilterConfig(
            PencilStudioConfig(
                preset = preset,
                lineStrength = doc.lineStrength.toFloat().coerceIn(0.3f, 2.2f),
                contrast = doc.contrast.toFloat().coerceIn(0.5f, 2.4f),
                textureIntensity = doc.textureIntensity.toFloat().coerceIn(0f, 1f),
                invertInk = doc.invertInk,
            )
        )
    }

    fun observeCommentsForVideo(slug: String) = firestoreRepo.observeVideoComments(slug)

    fun postVideoComment(slug: String, text: String, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = firestoreRepo.postVideoComment(slug, currentUserName, text)
            onDone(res)
        }
    }

    fun toggleVideoLike(slug: String, onDone: (Result<Boolean>) -> Unit) {
        viewModelScope.launch {
            val res = firestoreRepo.toggleLikeVideo(slug)
            onDone(res)
        }
    }

    fun updateCreatorProfile(displayName: String, bio: String, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            settingsRepo.setLocalCreatorName(displayName)
            val res = if (firestoreRepo.isAvailable && currentUserId != "local_creator") {
                firestoreRepo.updateCreatorBio(displayName, bio)
            } else {
                Result.success(Unit)
            }
            onDone(res)
        }
    }

    fun startNewProject(style: VideoStyle = VideoStyle.PENCIL_ANIME, aspect: AspectRatioOption = AspectRatioOption.RATIO_16_9) {
        _workspace.value = StudioWorkspaceState(
            activeProjectId = "proj_${UUID.randomUUID().toString().take(8)}",
            selectedStyle = style,
            aspectRatio = aspect,
            quality = settings.value.defaultQuality,
        )
        _scriptState.value = AiScriptUiState.Idle
        _artState.value = StoryboardArtUiState.Idle
    }

    fun renderCurrentProjectMp4() {
        val ws = _workspace.value
        val activeScript = ws.script ?: OfflineScriptDirector.synthesize(
            idea = ws.promptIdea.ifBlank { "NEGM AI Creative Short" },
            style = ws.selectedStyle,
            isArabic = settings.value.isArabic,
        ).also { synth ->
            _workspace.update { it.copy(script = synth) }
        }

        val projId = ws.activeProjectId
        val slug = "negm-${projId.lowercase().replace(Regex("[^a-z0-9\\-]"), "-")}"
        viewModelScope.launch {
            _workspace.update {
                it.copy(renderState = RenderState(RenderStatus.RENDERING, 0.04f, "Initializing pipeline..."))
            }
            persistProjectRecord(
                id = projId,
                slug = slug,
                script = activeScript,
                status = ProjectStatus.PROCESSING,
                outputFile = null,
                error = null,
            )

            val res = videoRenderer.renderMp4(
                config = RenderConfig(
                    slug = slug,
                    script = activeScript,
                    style = ws.selectedStyle,
                    aspectRatio = ws.aspectRatio,
                    quality = ws.quality,
                    audioConfig = ws.audioConfig,
                    fps = 18,
                    exportSecondsCap = 16,
                ),
                audioEngine = audioEngine,
            ) { pct, stage ->
                _workspace.update {
                    it.copy(renderState = RenderState(RenderStatus.RENDERING, pct, stage))
                }
            }

            res.onSuccess { mp4File ->
                _workspace.update {
                    it.copy(
                        renderState = RenderState(
                            status = RenderStatus.READY,
                            progress = 1f,
                            stageLabel = "MP4 Ready",
                            filePath = mp4File.absolutePath,
                            fileSizeBytes = mp4File.length(),
                        )
                    )
                }
                persistProjectRecord(
                    id = projId,
                    slug = slug,
                    script = activeScript,
                    status = ProjectStatus.COMPLETED,
                    outputFile = mp4File,
                    error = null,
                )
                if (ws.privacy != PrivacyLevel.PRIVATE && firestoreRepo.isAvailable && currentUserId != "local_creator") {
                    firestoreRepo.publishPublicVideo(
                        PublicVideoDoc(
                            ownerId = currentUserId,
                            creatorName = currentUserName,
                            slug = slug,
                            title = activeScript.title,
                            description = activeScript.description,
                            category = ws.selectedStyle.titleAr,
                            style = ws.selectedStyle.name,
                            privacy = ws.privacy.name,
                            aspectRatio = ws.aspectRatio.name,
                            quality = ws.quality.name,
                            durationSec = activeScript.scenes.sumOf { it.durationSec }.toLong().coerceIn(5L, 600L),
                        )
                    )
                }
                logEvent("INFO", "VideoRenderer", "Rendered MP4 (${mp4File.length() / 1024} KB)")
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "MP4 rendering failed"
                _workspace.update {
                    it.copy(renderState = RenderState(RenderStatus.FAILED, 0f, "Failed", errorMessage = msg))
                }
                persistProjectRecord(
                    id = projId,
                    slug = slug,
                    script = activeScript,
                    status = ProjectStatus.FAILED,
                    outputFile = null,
                    error = msg,
                )
                logEvent("ERROR", "VideoRenderer", msg)
            }
        }
    }

    private fun autoSaveCurrentDraft() {
        val ws = _workspace.value
        val script = ws.script ?: return
        viewModelScope.launch {
            val slug = "negm-${ws.activeProjectId.lowercase().replace(Regex("[^a-z0-9\\-]"), "-")}"
            persistProjectRecord(
                id = ws.activeProjectId,
                slug = slug,
                script = script,
                status = if (ws.renderState.status == RenderStatus.READY) ProjectStatus.COMPLETED else ProjectStatus.DRAFT,
                outputFile = ws.renderState.filePath?.let { File(it) },
                error = null,
            )
        }
    }

    private suspend fun persistProjectRecord(
        id: String,
        slug: String,
        script: GeneratedScript,
        status: ProjectStatus,
        outputFile: File?,
        error: String?,
    ) {
        val ws = _workspace.value
        val entity = ProjectEntity(
            id = id,
            ownerId = currentUserId,
            creatorName = currentUserName,
            slug = slug,
            title = script.title,
            description = script.description,
            style = ws.selectedStyle.name,
            status = status.name,
            privacy = ws.privacy.name,
            aspectRatio = ws.aspectRatio.name,
            quality = ws.quality.name,
            durationSec = script.scenes.sumOf { it.durationSec }.coerceIn(5, 600),
            scriptJson = StudioJsonCodec.scriptToJson(script),
            audioConfigJson = StudioJsonCodec.audioToJson(ws.audioConfig),
            outputMp4Path = outputFile?.absolutePath,
            outputFileSizeBytes = outputFile?.length() ?: 0L,
            viewsCount = 0,
            downloadsCount = 0,
            sharesCount = 0,
            errorMessage = error,
            updatedAtMillis = System.currentTimeMillis(),
        )
        db.projectDao().upsert(entity)
        if (firestoreRepo.isAvailable && currentUserId != "local_creator") {
            firestoreRepo.saveProject(
                id,
                VideoProjectDoc(
                    userId = currentUserId,
                    title = script.title,
                    description = script.description,
                    style = ws.selectedStyle.name,
                    status = status.name,
                    privacy = ws.privacy.name,
                    aspectRatio = ws.aspectRatio.name,
                    quality = ws.quality.name,
                    durationSec = entity.durationSec.toLong(),
                    scriptSummary = script.fullScript,
                ),
            )
        }
    }

    fun renderDemoVideo(demo: DemoVideoSpec) {
        viewModelScope.launch {
            renderSingleDemoSuspend(demo)
        }
    }

    fun startBatchRenderDemos(count: Int) {
        if (_isBatchRunning.value) return
        batchJob = viewModelScope.launch {
            _isBatchRunning.value = true
            try {
                val pending = DemoLibraryCatalog.allVideos.filter { demo ->
                    _batchProgress.value[demo.slug]?.status != RenderStatus.READY
                }.take(count)

                for (demo in pending) {
                    renderSingleDemoSuspend(demo)
                }
            } finally {
                _isBatchRunning.value = false
            }
        }
    }

    fun cancelBatchRender() {
        batchJob?.cancel()
        _isBatchRunning.value = false
    }

    private suspend fun renderSingleDemoSuspend(demo: DemoVideoSpec) {
        _batchProgress.update {
            it + (demo.slug to RenderState(RenderStatus.RENDERING, 0.05f, "Starting MP4 render..."))
        }
        val res = videoRenderer.renderMp4(
            config = RenderConfig(
                slug = demo.slug,
                script = demo.script,
                style = demo.style,
                aspectRatio = demo.aspectRatio,
                quality = VideoQuality.HD_720P,
                audioConfig = AudioConfig(),
                fps = 16,
                exportSecondsCap = 10, // Crisp fast real MP4 per demo in batch queue
            ),
            audioEngine = audioEngine,
        ) { pct, stage ->
            _batchProgress.update {
                it + (demo.slug to RenderState(RenderStatus.RENDERING, pct, stage))
            }
        }

        res.onSuccess { file ->
            val st = RenderState(
                status = RenderStatus.READY,
                progress = 1f,
                stageLabel = "MP4 Ready",
                filePath = file.absolutePath,
                fileSizeBytes = file.length(),
            )
            _batchProgress.update { it + (demo.slug to st) }
            db.demoRenderDao().upsert(
                DemoRenderEntity(
                    slug = demo.slug,
                    status = RenderStatus.READY.name,
                    filePath = file.absolutePath,
                    fileSizeBytes = file.length(),
                    errorMessage = null,
                    updatedAtMillis = System.currentTimeMillis(),
                )
            )
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "Render failed"
            _batchProgress.update {
                it + (demo.slug to RenderState(RenderStatus.FAILED, 0f, "Failed", errorMessage = msg))
            }
            db.demoRenderDao().upsert(
                DemoRenderEntity(
                    slug = demo.slug,
                    status = RenderStatus.FAILED.name,
                    filePath = null,
                    fileSizeBytes = 0L,
                    errorMessage = msg,
                    updatedAtMillis = System.currentTimeMillis(),
                )
            )
            logEvent("ERROR", "BatchDemoRenderer", "${demo.slug}: $msg")
        }
    }

    fun downloadMp4ToGallery(slug: String, title: String, sourcePath: String?, onResult: (String) -> Unit) {
        if (sourcePath.isNullOrBlank()) {
            onResult(if (settings.value.isArabic) "يرجى تصدير ملف MP4 أولاً" else "Please render the MP4 file first")
            return
        }
        val file = File(sourcePath)
        if (!file.exists()) {
            onResult(if (settings.value.isArabic) "ملف الفيديو غير موجود على الجهاز" else "Video file missing on disk")
            return
        }
        viewModelScope.launch {
            val res = videoRenderer.saveMp4ToMoviesGallery(file, title)
            res.onSuccess { uri ->
                db.downloadHistoryDao().insert(
                    DownloadHistoryEntity(
                        id = "dl_${System.currentTimeMillis()}",
                        slug = slug,
                        title = title,
                        filePath = uri.toString(),
                        fileSizeBytes = file.length(),
                        quality = settings.value.defaultQuality.label,
                        downloadedAtMillis = System.currentTimeMillis(),
                    )
                )
                if (firestoreRepo.isAvailable && currentUserId != "local_creator") {
                    firestoreRepo.incrementVideoMetric(slug, "downloadsCount")
                }
                onResult(if (settings.value.isArabic) "تم الحفظ في Movies/NEGM_AI_STUDIO" else "Saved to Movies/NEGM_AI_STUDIO")
            }.onFailure { err ->
                onResult(err.localizedMessage ?: "Download failed")
            }
        }
    }

    fun shareVideo(context: Context, slug: String, title: String, filePath: String?) {
        val shareUrl = "https://negm-ai-studio.app/video/$slug"
        val intent = Intent(Intent.ACTION_SEND).apply {
            val file = filePath?.let { File(it) }
            if (file != null && file.exists()) {
                val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                type = "text/plain"
            }
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, "$title\n$shareUrl\n#NEGMAISTUDIO")
        }
        context.startActivity(Intent.createChooser(intent, title))
        viewModelScope.launch {
            if (firestoreRepo.isAvailable && currentUserId != "local_creator") {
                firestoreRepo.incrementVideoMetric(slug, "sharesCount")
            }
        }
    }

    fun copyVideoLink(context: Context, slug: String): String {
        val url = "https://negm-ai-studio.app/video/$slug"
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText("NEGM Video Link", url))
        return url
    }

    fun repostDemoToMyProjects(demo: DemoVideoSpec, onDone: () -> Unit) {
        viewModelScope.launch {
            val newId = "repost_${demo.slug}_${System.currentTimeMillis()}"
            val newSlug = "repost-${demo.slug}-${(100..999).random()}"
            val entity = ProjectEntity(
                id = newId,
                ownerId = currentUserId,
                creatorName = currentUserName,
                slug = newSlug,
                title = "${demo.titleAr} (Repost)",
                description = demo.descriptionAr,
                style = demo.style.name,
                status = ProjectStatus.DRAFT.name,
                privacy = PrivacyLevel.PUBLIC.name,
                aspectRatio = demo.aspectRatio.name,
                quality = settings.value.defaultQuality.name,
                durationSec = demo.durationSec,
                scriptJson = StudioJsonCodec.scriptToJson(demo.script),
                audioConfigJson = StudioJsonCodec.audioToJson(AudioConfig()),
                outputMp4Path = _batchProgress.value[demo.slug]?.filePath,
                outputFileSizeBytes = _batchProgress.value[demo.slug]?.fileSizeBytes ?: 0L,
                viewsCount = 0,
                downloadsCount = 0,
                sharesCount = 0,
                errorMessage = null,
                updatedAtMillis = System.currentTimeMillis(),
            )
            db.projectDao().upsert(entity)
            if (firestoreRepo.isAvailable && currentUserId != "local_creator") {
                firestoreRepo.publishPublicVideo(
                    PublicVideoDoc(
                        ownerId = currentUserId,
                        creatorName = currentUserName,
                        slug = newSlug,
                        title = entity.title,
                        description = entity.description,
                        category = demo.categoryAr,
                        style = demo.style.name,
                        privacy = PrivacyLevel.PUBLIC.name,
                        aspectRatio = demo.aspectRatio.name,
                        quality = entity.quality,
                        durationSec = demo.durationSec.toLong(),
                        repostedFromSlug = demo.slug,
                    )
                )
            }
            onDone()
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch { db.projectDao().deleteById(projectId) }
    }

    fun logEvent(level: String, source: String, message: String) {
        viewModelScope.launch {
            db.localLogDao().insert(
                LocalLogEntity(
                    level = level,
                    source = source,
                    message = message,
                    createdAtMillis = System.currentTimeMillis(),
                )
            )
            if (firestoreRepo.isAvailable && currentUserId != "local_creator") {
                firestoreRepo.logAdminEvent(level, source, message)
            }
        }
    }

    fun clearLocalLogs() {
        viewModelScope.launch { db.localLogDao().clearAll() }
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.release()
    }
}
