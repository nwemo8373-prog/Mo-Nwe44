package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatchPrediction
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.DemoLibraryCatalog
import com.example.model.RenderStatus
import com.example.model.VideoStyle
import com.example.ui.components.CoverArtThumbnail
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.NegmAmber
import com.example.ui.theme.NegmElectricBlue
import com.example.ui.theme.NegmEmerald
import com.example.ui.theme.NegmRose
import com.example.ui.theme.NegmTextSecondary
import com.example.ui.theme.NegmViolet
import com.example.viewmodel.StudioViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExploreDemosScreen(
    viewModel: StudioViewModel,
    isArabic: Boolean,
    onOpenVideo: (String) -> Unit,
) {
    val batchProgress by viewModel.batchProgress.collectAsStateWithLifecycle()
    val isBatchRunning by viewModel.isBatchRunning.collectAsStateWithLifecycle()
    val cloudPublicVideos by viewModel.cloudPublicVideos.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedStyleFilter by remember { mutableStateOf<VideoStyle?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val filteredDemos = remember(searchQuery, selectedStyleFilter) {
        DemoLibraryCatalog.allVideos.filter { demo ->
            val styleOk = selectedStyleFilter == null || demo.style == selectedStyleFilter
            val q = searchQuery.trim().lowercase()
            val queryOk = q.isEmpty() ||
                demo.titleAr.lowercase().contains(q) ||
                demo.titleEn.lowercase().contains(q) ||
                demo.categoryAr.lowercase().contains(q) ||
                demo.categoryEn.lowercase().contains(q) ||
                demo.slug.lowercase().contains(q)
            styleOk && queryOk
        }
    }

    val readyCount = batchProgress.values.count { it.status == RenderStatus.READY }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Batch MP4 Queue Header
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isArabic) "مكتبة الـ 40 فيديو التجريبية" else "40 Demo Videos & Public Feed",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    StatusPill(
                        text = "$readyCount / 40 MP4",
                        color = if (readyCount == 40) NegmEmerald else NegmElectricBlue,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isArabic) {
                        "لا يُعرض أي فيديو كمكتمل إلا بعد تصدير ملف MP4 حقيقي على الجهاز. يمكنك توليد دفعات أو تشغيل أي فيديو الآن."
                    } else {
                        "Files are marked MP4 READY only after real H.264/AAC MP4 files exist on disk. Batch-render below or stream live preview anytime."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = NegmTextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { viewModel.startBatchRenderDemos(5) },
                        enabled = !isBatchRunning && readyCount < 40,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("batch_render_5_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = NegmViolet),
                    ) {
                        Icon(Icons.Default.BatchPrediction, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "توليد 5 MP4" else "Render 5 MP4s")
                    }
                    OutlinedButton(
                        onClick = {
                            if (isBatchRunning) viewModel.cancelBatchRender()
                            else viewModel.startBatchRenderDemos(40)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("batch_render_all_btn"),
                    ) {
                        Icon(
                            imageVector = if (isBatchRunning) Icons.Default.Cancel else Icons.Default.MovieCreation,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = if (isBatchRunning) NegmRose else NegmElectricBlue,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isBatchRunning) {
                                if (isArabic) "إيقاف الدفعة" else "Stop Batch"
                            } else {
                                if (isArabic) "توليد الكل (40)" else "Render All 40"
                            },
                            color = if (isBatchRunning) NegmRose else NegmElectricBlue,
                        )
                    }
                }
                if (!statusNotice.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(text = statusNotice!!, style = MaterialTheme.typography.bodyMedium, color = NegmEmerald)
                }
            }
        }

        // Cloud Public Videos from Firestore (if signed in & published)
        if (cloudPublicVideos.isNotEmpty()) {
            item {
                Text(
                    text = if (isArabic) "منشورات المجتمع السحابية (Firebase)" else "Community Cloud Public Videos",
                    style = MaterialTheme.typography.titleMedium,
                    color = NegmElectricBlue,
                )
            }
            items(cloudPublicVideos, key = { "cloud_${it.slug}_${it.id}" }) { pub ->
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenVideo(pub.slug) },
                    borderColor = NegmEmerald.copy(alpha = 0.45f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pub.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${pub.creatorName} • /video/${pub.slug}", style = MaterialTheme.typography.labelSmall, color = NegmTextSecondary)
                        }
                        StatusPill(text = "CLOUD", color = NegmEmerald)
                    }
                }
            }
        }

        // Search & Filter Chips
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                label = { Text(if (isArabic) "ابحث في 40 فيديو..." else "Search 40 videos...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explore_search_input"),
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedStyleFilter == null,
                    onClick = { selectedStyleFilter = null },
                    label = { Text(if (isArabic) "الكل (40)" else "All (40)") },
                )
                VideoStyle.entries.forEach { st ->
                    FilterChip(
                        selected = selectedStyleFilter == st,
                        onClick = { selectedStyleFilter = st },
                        label = { Text(if (isArabic) st.titleAr else st.titleEn) },
                    )
                }
            }
        }

        // All 40 Demo Videos
        items(filteredDemos, key = { it.slug }) { demo ->
            val renderState = batchProgress[demo.slug]
            val status = renderState?.status ?: RenderStatus.NOT_RENDERED
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenVideo(demo.slug) }
                    .testTag("demo_card_${demo.slug}"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CoverArtThumbnail(
                        coverKey = demo.coverKey,
                        contentDescription = demo.titleEn,
                        modifier = Modifier
                            .width(116.dp)
                            .height(82.dp),
                        badge = "#${demo.index}",
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) demo.titleAr else demo.titleEn,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isArabic) demo.descriptionAr else demo.descriptionEn,
                            style = MaterialTheme.typography.bodyMedium,
                            color = NegmTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusPill(
                                text = when (status) {
                                    RenderStatus.READY -> "MP4 READY (${(renderState?.fileSizeBytes ?: 0L) / 1024} KB)"
                                    RenderStatus.RENDERING -> "${((renderState?.progress ?: 0f) * 100).toInt()}%"
                                    RenderStatus.FAILED -> "FAILED"
                                    RenderStatus.NOT_RENDERED -> if (isArabic) "غير مُصدّر بعد" else "Not Rendered"
                                },
                                color = when (status) {
                                    RenderStatus.READY -> NegmEmerald
                                    RenderStatus.RENDERING -> NegmElectricBlue
                                    RenderStatus.FAILED -> NegmRose
                                    RenderStatus.NOT_RENDERED -> NegmAmber
                                },
                            )
                            Text(
                                text = "/video/${demo.slug}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NegmTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (status == RenderStatus.RENDERING) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { renderState?.progress ?: 0f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { onOpenVideo(demo.slug) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isArabic) "مشاهدة" else "Watch")
                    }
                    if (status == RenderStatus.READY) {
                        OutlinedButton(
                            onClick = {
                                viewModel.downloadMp4ToGallery(
                                    slug = demo.slug,
                                    title = demo.titleEn,
                                    sourcePath = renderState?.filePath,
                                ) { msg -> statusNotice = msg }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isArabic) "تنزيل MP4" else "Download")
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.shareVideo(context, demo.slug, demo.titleAr, renderState?.filePath)
                            },
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    } else {
                        Button(
                            onClick = { viewModel.renderDemoVideo(demo) },
                            enabled = status != RenderStatus.RENDERING,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = NegmViolet),
                        ) {
                            Icon(Icons.Default.MovieCreation, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isArabic) "توليد MP4" else "Render MP4")
                        }
                    }
                }
            }
        }
    }
}
