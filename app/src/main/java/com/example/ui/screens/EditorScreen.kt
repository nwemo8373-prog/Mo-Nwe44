package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.OfflineScriptDirector
import com.example.model.AspectRatioOption
import com.example.model.RenderStatus
import com.example.model.TransitionType
import com.example.ui.components.GlassCard
import com.example.ui.components.LiveAnimatedSceneCanvas
import com.example.ui.components.StatusPill
import com.example.ui.theme.NegmAmber
import com.example.ui.theme.NegmElectricBlue
import com.example.ui.theme.NegmEmerald
import com.example.ui.theme.NegmTextSecondary
import com.example.ui.theme.NegmViolet
import com.example.viewmodel.StudioViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    viewModel: StudioViewModel,
    isArabic: Boolean,
) {
    val ws by viewModel.workspace.collectAsStateWithLifecycle()
    var isPreviewPlaying by remember { mutableStateOf(true) }

    val activeScript = ws.script ?: remember(ws.selectedStyle, isArabic) {
        OfflineScriptDirector.synthesize(
            idea = ws.promptIdea.ifBlank { if (isArabic) "مشروع محرر نجم" else "NEGM Timeline Project" },
            style = ws.selectedStyle,
            isArabic = isArabic,
        )
    }

    val safeIndex = ws.selectedSceneIndex.coerceIn(0, (activeScript.scenes.size - 1).coerceAtLeast(0))
    val activeScene = activeScript.scenes[safeIndex]

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.updateSceneInEditor(safeIndex) { it.copy(imageOverlayPath = uri.toString()) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isArabic) "محرر الفيديو متعدد المسارات" else "Multi-Track Timeline Editor",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    IconButton(
                        onClick = { isPreviewPlaying = !isPreviewPlaying },
                        modifier = Modifier.testTag("editor_play_pause_btn"),
                    ) {
                        Icon(
                            imageVector = if (isPreviewPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play or Pause Preview",
                            tint = NegmElectricBlue,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LiveAnimatedSceneCanvas(
                    style = ws.selectedStyle,
                    scene = activeScene,
                    title = activeScript.title,
                    aspectRatio = ws.aspectRatio,
                    isPlaying = isPreviewPlaying,
                )
            }
        }

        // Multi-Track Visual Timeline
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isArabic) "الخط الزمني (Video • Audio • Subtitles • Image)"
                    else "Timeline Tracks (Video • Audio • Subtitles • Image)",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(10.dp))

                // Track 1: Video Clips
                Text("VIDEO TRACK", style = MaterialTheme.typography.labelSmall, color = NegmElectricBlue)
                Spacer(Modifier.height(4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(activeScript.scenes) { idx, scene ->
                        val selected = idx == safeIndex
                        Box(
                            modifier = Modifier
                                .width((scene.durationSec * 11).dp.coerceIn(96.dp, 180.dp))
                                .height(54.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) NegmViolet.copy(alpha = 0.45f) else Color(0xFF161C34))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) NegmElectricBlue else NegmViolet.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .clickable { viewModel.selectSceneForEdit(idx) }
                                .padding(8.dp)
                                .testTag("timeline_scene_$idx"),
                        ) {
                            Column {
                                Text(
                                    text = "S${scene.sceneNumber} (${scene.durationSec}s)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                )
                                Text(
                                    text = scene.transition.titleEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NegmTextSecondary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                // Track 2: Audio & Music Track
                Text("AUDIO & VOICE TRACK", style = MaterialTheme.typography.labelSmall, color = NegmEmerald)
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(NegmEmerald.copy(alpha = 0.16f))
                        .border(1.dp, NegmEmerald.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = "${ws.audioConfig.dialect.titleEn} • ${ws.audioConfig.bgMusic.titleEn} • SFX ${if (ws.audioConfig.sfxEnabled) "ON" else "OFF"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NegmEmerald,
                    )
                }

                Spacer(Modifier.height(8.dp))
                // Track 3: Text & Subtitles Layer
                Text("TEXT & SUBTITLE LAYER", style = MaterialTheme.typography.labelSmall, color = NegmAmber)
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(NegmAmber.copy(alpha = 0.14f))
                        .border(1.dp, NegmAmber.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = activeScene.subtitleText,
                        style = MaterialTheme.typography.labelSmall,
                        color = NegmAmber,
                        maxLines = 1,
                    )
                }
            }
        }

        // Scene Inspector (Duration, Subtitles, Transition, Crop/Resize, Image Overlay)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isArabic) "تعديل المشهد ${activeScene.sceneNumber}" else "Edit Scene ${activeScene.sceneNumber}",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))

                Text(
                    text = "${if (isArabic) "مدة المشهد" else "Scene Duration"}: ${activeScene.durationSec}s",
                    style = MaterialTheme.typography.labelLarge,
                    color = NegmElectricBlue,
                )
                Slider(
                    value = activeScene.durationSec.toFloat(),
                    onValueChange = { dur ->
                        viewModel.updateSceneInEditor(safeIndex) { it.copy(durationSec = dur.toInt()) }
                    },
                    valueRange = 4f..25f,
                )

                OutlinedTextField(
                    value = activeScene.subtitleText,
                    onValueChange = { sub ->
                        viewModel.updateSceneInEditor(safeIndex) { it.copy(subtitleText = sub, voiceoverText = sub) }
                    },
                    label = { Text(if (isArabic) "الترجمة والنص على الشاشة" else "On-Screen Subtitle & Caption") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_subtitle_input"),
                )

                Spacer(Modifier.height(10.dp))
                Text(if (isArabic) "الانتقال (Transition)" else "Scene Transition", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TransitionType.entries.forEach { t ->
                        FilterChip(
                            selected = activeScene.transition == t,
                            onClick = { viewModel.updateSceneInEditor(safeIndex) { it.copy(transition = t) } },
                            label = { Text(if (isArabic) t.titleAr else t.titleEn) },
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(if (isArabic) "القص والأبعاد (Crop / Resize)" else "Crop & Resize", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AspectRatioOption.entries.forEach { ar ->
                        FilterChip(
                            selected = ws.aspectRatio == ar,
                            onClick = { viewModel.setAspectRatio(ar) },
                            label = { Text(ar.label) },
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "طبقة صورة" else "Image Layer")
                    }
                    Button(
                        onClick = { viewModel.renderCurrentProjectMp4() },
                        enabled = ws.renderState.status != RenderStatus.RENDERING,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_export_mp4_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = NegmViolet),
                    ) {
                        Icon(Icons.Default.MovieCreation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "تصدير MP4" else "Export MP4")
                    }
                }

                if (ws.renderState.status == RenderStatus.RENDERING) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { ws.renderState.progress }, modifier = Modifier.fillMaxWidth())
                } else if (ws.renderState.status == RenderStatus.READY) {
                    Spacer(Modifier.height(8.dp))
                    StatusPill(
                        text = if (isArabic) "تم التصدير بنجاح" else "MP4 Exported",
                        color = NegmEmerald,
                    )
                }
            }
        }
    }
}
