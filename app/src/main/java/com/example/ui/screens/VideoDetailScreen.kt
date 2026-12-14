package com.example.ui.screens

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.StudioJsonCodec
import com.example.engine.DemoLibraryCatalog
import com.example.model.AudioConfig
import com.example.model.RenderStatus
import com.example.ui.components.CoverArtThumbnail
import com.example.ui.components.GlassCard
import com.example.ui.components.LiveAnimatedSceneCanvas
import com.example.ui.components.StatusPill
import com.example.ui.theme.NegmAmber
import com.example.ui.theme.NegmElectricBlue
import com.example.ui.theme.NegmEmerald
import com.example.ui.theme.NegmTextSecondary
import com.example.ui.theme.NegmViolet
import com.example.viewmodel.StudioViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun VideoDetailScreen(
    slug: String,
    viewModel: StudioViewModel,
    isArabic: Boolean,
    onBack: () -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenEditor: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val batchProgress by viewModel.batchProgress.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()

    val demo = remember(slug) { DemoLibraryCatalog.findBySlug(slug) }
    val localProject = remember(slug, projects) { projects.firstOrNull { it.slug == slug } }

    var actionFeedback by remember { mutableStateOf<String?>(null) }
    var activeSceneIdx by remember { mutableIntStateOf(0) }

    val resolvedTitle = demo?.let { if (isArabic) it.titleAr else it.titleEn }
        ?: localProject?.title
        ?: slug
    val resolvedDesc = demo?.let { if (isArabic) it.descriptionAr else it.descriptionEn }
        ?: localProject?.description
        ?: ""
    val resolvedCreator = demo?.creatorName ?: localProject?.creatorName ?: "NEGM Creator"
    val resolvedStyle = demo?.style ?: localProject?.let { StudioJsonCodec.safeStyle(it.style) }
        ?: com.example.model.VideoStyle.PENCIL_ANIME
    val resolvedAspect = demo?.aspectRatio ?: localProject?.let { StudioJsonCodec.safeAspect(it.aspectRatio) }
        ?: com.example.model.AspectRatioOption.RATIO_16_9
    val resolvedScript = demo?.script
        ?: localProject?.let { StudioJsonCodec.scriptFromJson(it.scriptJson) }

    val renderState = batchProgress[slug]
    val mp4Path = renderState?.filePath ?: localProject?.outputMp4Path
    val mp4Exists = mp4Path != null && File(mp4Path).exists() && File(mp4Path).length() > 0L

    // Cycle scenes automatically during live animated preview if MP4 isn't rendered yet
    LaunchedEffect(mp4Exists, resolvedScript) {
        if (!mp4Exists && resolvedScript != null && resolvedScript.scenes.isNotEmpty()) {
            while (true) {
                delay(4500L)
                activeSceneIdx = (activeSceneIdx + 1) % resolvedScript.scenes.size
            }
        }
    }

    val similarVideos = remember(slug, resolvedStyle) {
        DemoLibraryCatalog.allVideos.filter { it.slug != slug && it.style == resolvedStyle }.take(4)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("video_detail_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(resolvedTitle, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                    Text("https://negm-ai-studio.app/video/$slug", style = MaterialTheme.typography.labelSmall, color = NegmElectricBlue)
                }
            }
        }

        // Video Player: Real VideoView for MP4 on disk, or Live Animated Canvas + Narration fallback
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                if (mp4Exists && mp4Path != null) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setVideoURI(Uri.fromFile(File(mp4Path)))
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    start()
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                    Spacer(Modifier.height(8.dp))
                    StatusPill(
                        text = if (isArabic) "تشغيل ملف MP4 حقيقي (${File(mp4Path).length() / 1024} KB)"
                        else "Playing Real MP4 (${File(mp4Path).length() / 1024} KB)",
                        color = NegmEmerald,
                    )
                } else {
                    val scene = resolvedScript?.scenes?.getOrNull(activeSceneIdx)
                    if (scene != null) {
                        LiveAnimatedSceneCanvas(
                            style = resolvedStyle,
                            scene = scene,
                            title = resolvedTitle,
                            aspectRatio = resolvedAspect,
                            isPlaying = true,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusPill(
                            text = if (renderState?.status == RenderStatus.RENDERING) {
                                "${(renderState.progress * 100).toInt()}% • ${renderState.stageLabel}"
                            } else if (isArabic) {
                                "معاينة حيّة • لم يُصدّر MP4 بعد"
                            } else {
                                "Live Preview • MP4 Not Rendered Yet"
                            },
                            color = NegmAmber,
                        )
                        OutlinedButton(
                            onClick = {
                                val vo = resolvedScript?.fullScript ?: resolvedDesc
                                scope.launch {
                                    viewModel.audioEngine.speakPreview(vo, AudioConfig())
                                }
                            },
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isArabic) "تشغيل التعليق" else "Narrate")
                        }
                    }

                    if (renderState?.status == RenderStatus.RENDERING) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { renderState.progress }, modifier = Modifier.fillMaxWidth())
                    } else if (demo != null) {
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { viewModel.renderDemoVideo(demo) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("video_detail_render_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = NegmViolet),
                        ) {
                            Icon(Icons.Default.MovieCreation, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isArabic) "توليد ملف MP4 حقيقي للتنزيل" else "Render Real MP4 File Now")
                        }
                    }
                }
            }
        }

        // Metadata + Action Buttons (Download, Share, Copy Link, Repost, Remix in Editor)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(resolvedTitle, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(resolvedDesc, style = MaterialTheme.typography.bodyMedium, color = NegmTextSecondary)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${if (isArabic) "المنشئ:" else "Creator:"} $resolvedCreator",
                        style = MaterialTheme.typography.labelLarge,
                        color = NegmElectricBlue,
                        modifier = Modifier.clickable(onClick = onOpenProfile),
                    )
                    Text(
                        text = "${demo?.viewsCount ?: localProject?.viewsCount ?: 1} ${if (isArabic) "مشاهدة" else "views"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = NegmTextSecondary,
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            viewModel.downloadMp4ToGallery(slug, resolvedTitle, mp4Path) { msg ->
                                actionFeedback = msg
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("video_download_btn"),
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isArabic) "تنزيل" else "Download")
                    }
                    OutlinedButton(
                        onClick = { viewModel.shareVideo(context, slug, resolvedTitle, mp4Path) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("video_share_btn"),
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isArabic) "مشاركة" else "Share")
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            viewModel.toggleVideoLike(slug) { res ->
                                res.onSuccess { liked ->
                                    actionFeedback = if (liked) {
                                        if (isArabic) "تم الإعجاب وحفظه في Firebase" else "Liked & synced to Firebase!"
                                    } else {
                                        if (isArabic) "تم إلغاء الإعجاب" else "Like removed"
                                    }
                                }.onFailure { err ->
                                    actionFeedback = err.localizedMessage
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("video_like_btn"),
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = NegmElectricBlue)
                        Spacer(Modifier.width(4.dp))
                        Text(if (isArabic) "إعجاب" else "Like")
                    }
                    OutlinedButton(
                        onClick = {
                            val link = viewModel.copyVideoLink(context, slug)
                            actionFeedback = if (isArabic) "تم نسخ الرابط: $link" else "Copied: $link"
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("video_copy_link_btn"),
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isArabic) "نسخ" else "Copy")
                    }
                    if (demo != null) {
                        OutlinedButton(
                            onClick = {
                                viewModel.repostDemoToMyProjects(demo) {
                                    actionFeedback = if (isArabic) "تمت إعادة النشر في مشاريعك" else "Reposted to your projects!"
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("video_repost_btn"),
                        ) {
                            Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isArabic) "إعادة نشر" else "Repost")
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.loadDemoIntoEditor(demo)
                                onOpenEditor()
                            },
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                if (!actionFeedback.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(text = actionFeedback!!, style = MaterialTheme.typography.bodyMedium, color = NegmEmerald)
                }
            }
        }

        // Firebase Real-Time Comments
        item {
            val comments by remember(slug) { viewModel.observeCommentsForVideo(slug) }
                .collectAsStateWithLifecycle(initialValue = emptyList())
            var commentDraft by remember { mutableStateOf("") }

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isArabic) "التعليقات المباشرة (Firebase • ${comments.size})"
                    else "Live Community Comments (Firebase • ${comments.size})",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.OutlinedTextField(
                        value = commentDraft,
                        onValueChange = { commentDraft = it },
                        label = { Text(if (isArabic) "أضف تعليقاً..." else "Write a comment...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("video_comment_input"),
                    )
                    Button(
                        onClick = {
                            val txt = commentDraft
                            commentDraft = ""
                            viewModel.postVideoComment(slug, txt) { res ->
                                res.onFailure { err -> actionFeedback = err.localizedMessage }
                            }
                        },
                        enabled = commentDraft.isNotBlank(),
                        modifier = Modifier.testTag("video_comment_send_btn"),
                    ) {
                        Text(if (isArabic) "إرسال" else "Post")
                    }
                }
                if (comments.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    comments.take(8).forEach { c ->
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(c.authorName, style = MaterialTheme.typography.labelLarge, color = NegmElectricBlue)
                            Text(c.text, style = MaterialTheme.typography.bodyMedium, color = NegmTextSecondary)
                        }
                    }
                }
            }
        }

        // Script & Subtitles Breakdown
        if (resolvedScript != null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (isArabic) "السيناريو والمشاهد (${resolvedScript.scenes.size})"
                        else "Full Script & Scenes (${resolvedScript.scenes.size})",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(6.dp))
                    resolvedScript.scenes.forEach { sc ->
                        Text(
                            text = "${sc.sceneNumber}. [${sc.durationSec}s] ${sc.voiceoverText}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NegmTextSecondary,
                            modifier = Modifier.padding(vertical = 3.dp),
                        )
                    }
                }
            }
        }

        // Similar Videos
        if (similarVideos.isNotEmpty()) {
            item {
                Text(
                    text = if (isArabic) "فيديوهات مشابهة" else "Similar Videos",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            items(similarVideos, key = { it.slug }) { sim ->
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenVideo(sim.slug) },
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CoverArtThumbnail(
                            coverKey = sim.coverKey,
                            contentDescription = sim.titleEn,
                            modifier = Modifier
                                .width(92.dp)
                                .height(60.dp),
                        )
                        Column {
                            Text(if (isArabic) sim.titleAr else sim.titleEn, style = MaterialTheme.typography.titleMedium)
                            Text(if (isArabic) sim.categoryAr else sim.categoryEn, style = MaterialTheme.typography.labelSmall, color = NegmElectricBlue)
                        }
                    }
                }
            }
        }
    }
}
