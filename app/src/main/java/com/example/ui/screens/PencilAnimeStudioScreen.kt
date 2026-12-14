package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.SketchFilterPreset
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.NegmAmber
import com.example.ui.theme.NegmDeepSpace
import com.example.ui.theme.NegmElectricBlue
import com.example.ui.theme.NegmEmerald
import com.example.ui.theme.NegmTextSecondary
import com.example.ui.theme.NegmViolet
import com.example.viewmodel.StudioViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PencilAnimeStudioScreen(
    viewModel: StudioViewModel,
    isArabic: Boolean,
    onAppliedToVideo: () -> Unit,
) {
    val state by viewModel.pencilStudio.collectAsStateWithLifecycle()
    val cloudPresets by viewModel.cloudSketchPresets.collectAsStateWithLifecycle()
    var showOriginal by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.loadPencilSourceFromUri(uri.toString())
        }
    }

    // Seed an instant anime frame on first entry so the user can test sketch filters immediately
    LaunchedEffect(Unit) {
        if (state.sourceBitmap == null) {
            viewModel.renderProceduralSourceForPencilStudio()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pencil_studio_list"),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.Brush, contentDescription = null, tint = NegmElectricBlue)
                        Text(
                            text = if (isArabic) "استوديو أنيمي القلم الرصاص" else "Pencil Anime Studio",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                    StatusPill(
                        text = if (isArabic) state.config.preset.titleAr else state.config.preset.titleEn,
                        color = NegmViolet,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isArabic) {
                        "حوّل صور الذكاء الاصطناعي أو صورك الشخصية إلى رسومات أنيمي بالقلم الرصاص، حبر المانجا، الفحم، أو التهشير اليدوي."
                    } else {
                        "Transform generated AI imagery or photos into Graphite Pencil, Manga Ink, Charcoal Noir, Cross-Hatch, and Cyber Blueprint line art."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = NegmTextSecondary,
                )
            }
        }

        // Canvas Preview + Before/After Toggle
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                val activeBitmap = if (showOriginal) state.sourceBitmap else (state.filteredBitmap ?: state.sourceBitmap)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(NegmDeepSpace),
                    contentAlignment = Alignment.Center,
                ) {
                    if (activeBitmap != null) {
                        Image(
                            bitmap = activeBitmap.asImageBitmap(),
                            contentDescription = "Pencil Anime Preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        CircularProgressIndicator(color = NegmElectricBlue)
                    }

                    if (state.isProcessing || state.isGeneratingAiArt) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0x8805060D)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = NegmElectricBlue)
                        }
                    }

                    StatusPill(
                        text = if (showOriginal) (if (isArabic) "الأصل" else "ORIGINAL")
                        else (if (isArabic) state.config.preset.titleAr else state.config.preset.titleEn),
                        color = if (showOriginal) NegmAmber else NegmEmerald,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { showOriginal = !showOriginal },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pencil_compare_btn"),
                    ) {
                        Icon(Icons.Default.Compare, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showOriginal) (if (isArabic) "عرض الفلتر" else "Show Sketch") else (if (isArabic) "مقارنة بالأصل" else "Compare Original"))
                    }
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pencil_pick_photo_btn"),
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isArabic) "اختر صورة" else "Pick Image")
                    }
                }
            }
        }

        // AI Image Generator Input -> Filtered Sketch
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isArabic) "توليد صورة أنيمي وتحويلها لرسمة" else "Generate AI Imagery & Apply Line Art",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.prompt,
                    onValueChange = { viewModel.setPencilPrompt(it) },
                    label = {
                        Text(
                            if (isArabic) "وصف المشهد أو الشخصية (مثال: ساموراي تحت المطر)"
                            else "Describe character or scene (e.g., Samurai under neon rain)",
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pencil_prompt_input"),
                    maxLines = 2,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { viewModel.generateAiImageForPencilStudio(state.prompt) },
                        enabled = !state.isGeneratingAiArt,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pencil_generate_ai_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = NegmViolet),
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "توليد ورسم AI" else "Generate & Sketch")
                    }
                    OutlinedButton(
                        onClick = { viewModel.renderProceduralSourceForPencilStudio() },
                        modifier = Modifier.testTag("pencil_local_frame_btn"),
                    ) {
                        Text(if (isArabic) "إطار سريع" else "Sample")
                    }
                }
                if (state.isGeneratingAiArt) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        // 6 Sketch & Line Art Filter Presets + Fine Tuning Sliders
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isArabic) "فلاتر القلم الرصاص والخطوط الفنية (Line Art)" else "Artistic Sketch & Line Art Filters",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SketchFilterPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = state.config.preset == preset,
                            onClick = {
                                showOriginal = false
                                viewModel.setPencilFilterConfig(state.config.copy(preset = preset))
                            },
                            label = { Text(if (isArabic) preset.titleAr else preset.titleEn) },
                            modifier = Modifier.testTag("sketch_preset_${preset.name}"),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isArabic) state.config.preset.descAr else state.config.preset.descEn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = NegmElectricBlue,
                )

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "${if (isArabic) "حدة الخطوط" else "Line Weight"}: ${"%.2f".format(state.config.lineStrength)}",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = state.config.lineStrength,
                    onValueChange = { viewModel.setPencilFilterConfig(state.config.copy(lineStrength = it)) },
                    valueRange = 0.3f..2.2f,
                )

                Text(
                    text = "${if (isArabic) "تباين الفحم والظلال" else "Sketch Contrast"}: ${"%.2f".format(state.config.contrast)}",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = state.config.contrast,
                    onValueChange = { viewModel.setPencilFilterConfig(state.config.copy(contrast = it)) },
                    valueRange = 0.5f..2.4f,
                )

                Text(
                    text = "${if (isArabic) "ملمس الورق والتهشير" else "Paper Grain & Hatch"}: ${(state.config.textureIntensity * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = state.config.textureIntensity,
                    onValueChange = { viewModel.setPencilFilterConfig(state.config.copy(textureIntensity = it)) },
                    valueRange = 0f..1f,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (isArabic) "عكس الحبر (أبيض على أسود)" else "Invert Ink (White on Dark)")
                    Switch(
                        checked = state.config.invertInk,
                        onCheckedChange = { viewModel.setPencilFilterConfig(state.config.copy(invertInk = it)) },
                    )
                }
            }
        }

        // Cloud Presets (Firebase Firestore) & Export Actions
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isArabic) "حفظ الفلتر في Firebase وتصدير النتيجة" else "Save Cloud Preset & Export Sketch",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = presetName,
                        onValueChange = { presetName = it },
                        label = { Text(if (isArabic) "اسم الفلتر السحابي" else "Preset Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = {
                            viewModel.saveCurrentSketchPresetToCloud(presetName)
                            presetName = ""
                        },
                        modifier = Modifier.testTag("pencil_save_cloud_preset_btn"),
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isArabic) "حفظ سحابي" else "Sync")
                    }
                }

                if (cloudPresets.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (isArabic) "فلاترك المحفوظة على Firebase (${cloudPresets.size})" else "Saved Firebase Presets (${cloudPresets.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = NegmElectricBlue,
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(cloudPresets, key = { it.id.ifBlank { it.name } }) { doc ->
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.applyCloudSketchPreset(doc) },
                                label = { Text(doc.name) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { viewModel.saveCurrentSketchToGallery() },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pencil_save_gallery_btn"),
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isArabic) "حفظ كصورة" else "Save PNG")
                    }
                    Button(
                        onClick = { viewModel.applyCurrentSketchToVideoScene(onAppliedToVideo) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pencil_apply_to_video_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = NegmElectricBlue, contentColor = Color(0xFF04101A)),
                    ) {
                        Icon(Icons.Default.MovieCreation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isArabic) "تحويل لفيديو MP4" else "Use in Video")
                    }
                }

                if (!state.statusMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = state.statusMessage!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = NegmEmerald,
                    )
                }
            }
        }
    }
}
