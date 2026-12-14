package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShortText
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VideoSettings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DownloadHistoryEntity
import com.example.data.local.ProjectEntity
import com.example.engine.DemoLibraryCatalog
import com.example.model.AspectRatioOption
import com.example.model.RenderState
import com.example.model.RenderStatus
import com.example.model.VideoStyle
import com.example.ui.components.CoverArtThumbnail
import com.example.ui.components.GlassCard
import com.example.ui.components.StatMetricTile
import com.example.ui.components.StatusPill
import com.example.ui.theme.NegmAmber
import com.example.ui.theme.NegmElectricBlue
import com.example.ui.theme.NegmEmerald
import com.example.ui.theme.NegmRose
import com.example.ui.theme.NegmTextSecondary
import com.example.ui.theme.NegmViolet
import com.example.ui.theme.NegmVioletGlow

private data class StudioToolAction(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val icon: ImageVector,
    val accent: Color,
    val onClick: () -> Unit,
)

@Composable
fun DashboardScreen(
    isArabic: Boolean,
    projects: List<ProjectEntity>,
    downloads: List<DownloadHistoryEntity>,
    batchProgress: Map<String, RenderState>,
    onOpenStudio: (VideoStyle, AspectRatioOption) -> Unit,
    onOpenPencilStudio: () -> Unit = {},
    onOpenEditor: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenEngines: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenVideo: (String) -> Unit,
) {
    val renderedDemoCount = batchProgress.values.count { it.status == RenderStatus.READY }
    val completedProjectCount = projects.count { it.status == "COMPLETED" }
    val totalVideosCount = DemoLibraryCatalog.allVideos.size + completedProjectCount
    val totalViews = DemoLibraryCatalog.allVideos.sumOf { it.viewsCount } + projects.sumOf { it.viewsCount }
    val totalDownloads = DemoLibraryCatalog.allVideos.sumOf { it.downloadsCount } + downloads.size
    val totalShares = DemoLibraryCatalog.allVideos.sumOf { it.sharesCount } + projects.sumOf { it.sharesCount }

    val tools = listOf(
        StudioToolAction("create_video", "إنشاء فيديو", "Create Video", Icons.Default.MovieCreation, NegmViolet) {
            onOpenStudio(VideoStyle.PENCIL_ANIME, AspectRatioOption.RATIO_16_9)
        },
        StudioToolAction("text_to_video", "نص إلى فيديو", "Text to Video", Icons.Default.ShortText, NegmElectricBlue) {
            onOpenStudio(VideoStyle.STORYTELLING, AspectRatioOption.RATIO_16_9)
        },
        StudioToolAction("image_to_video", "صورة إلى فيديو", "Image to Video", Icons.Default.Image, NegmEmerald) {
            onOpenStudio(VideoStyle.CINEMATIC_ANIME, AspectRatioOption.RATIO_16_9)
        },
        StudioToolAction("ai_anime", "استوديو الأنيمي", "AI Anime Studio", Icons.Default.AutoAwesome, NegmVioletGlow) {
            onOpenStudio(VideoStyle.CINEMATIC_ANIME, AspectRatioOption.RATIO_16_9)
        },
        StudioToolAction("pencil_anime", "استوديو القلم الرصاص", "Pencil Anime Studio", Icons.Default.Brush, Color(0xFFE2E8F0)) {
            onOpenPencilStudio()
        },
        StudioToolAction("ai_voice", "مولّد الصوت العربي", "AI Voice Generator", Icons.Default.GraphicEq, NegmElectricBlue) {
            onOpenStudio(VideoStyle.EDUCATIONAL, AspectRatioOption.RATIO_16_9)
        },
        StudioToolAction("ai_script", "كاتب السيناريو AI", "AI Script Writer", Icons.Default.EditNote, NegmAmber) {
            onOpenStudio(VideoStyle.STORYTELLING, AspectRatioOption.RATIO_16_9)
        },
        StudioToolAction("ai_story", "مولّد القصص", "AI Story Generator", Icons.Default.SmartDisplay, NegmRose) {
            onOpenStudio(VideoStyle.STORYTELLING, AspectRatioOption.RATIO_16_9)
        },
        StudioToolAction("shorts_maker", "صانع الشورتس 9:16", "AI Shorts Maker", Icons.Default.PlayCircle, NegmElectricBlue) {
            onOpenStudio(VideoStyle.SOCIAL_SHORTS, AspectRatioOption.RATIO_9_16)
        },
        StudioToolAction("video_editor", "محرر الفيديو", "AI Video Editor", Icons.Default.VideoSettings, NegmViolet, onOpenEditor),
        StudioToolAction("my_projects", "مشاريعي", "My Projects", Icons.Default.FolderCopy, NegmEmerald, onOpenProjects),
        StudioToolAction("public_videos", "الفيديوهات العامة", "Public Videos", Icons.Default.Public, NegmElectricBlue, onOpenExplore),
        StudioToolAction("trending", "الأكثر رواجاً", "Trending Videos", Icons.Default.TrendingUp, NegmAmber, onOpenExplore),
        StudioToolAction("downloads", "مركز التحميلات", "Download Center", Icons.Default.Download, NegmEmerald, onOpenDownloads),
        StudioToolAction("engines", "مدير المحركات", "AI Engines", Icons.Default.Memory, NegmVioletGlow, onOpenEngines),
        StudioToolAction("settings", "الإعدادات", "Settings", Icons.Default.Settings, NegmTextSecondary, onOpenSettings),
    )

    val featured = DemoLibraryCatalog.allVideos.take(6)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(24.dp)),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_studio_1797279930460),
                    contentDescription = "NEGM AI STUDIO Hero",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xE805060D), Color(0x9905060D), Color(0xCC05060D)),
                            )
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusPill(
                            text = if (isArabic) "محرك MP4 مجاني على الجهاز • $renderedDemoCount/40 مُصدّر"
                            else "Free On-Device MP4 Engine • $renderedDemoCount/40 Rendered",
                            color = NegmElectricBlue,
                        )
                        OutlinedButton(
                            onClick = onOpenAdmin,
                            modifier = Modifier.testTag("dashboard_admin_btn"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isArabic) "الإدارة" else "Admin", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Column {
                        Text(
                            text = if (isArabic) "اصنع فيديوهات أنيمي وسينما بالذكاء الاصطناعي"
                            else "Direct Pencil Anime & AI Cinema",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isArabic) "سيناريو كامل • صوت عربي • تحريك رصاصي حقيقي • تصدير MP4"
                            else "Full Script • Arabic/English Voice • Hand-Drawn Motion • Real MP4",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NegmTextSecondary,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onOpenStudio(VideoStyle.PENCIL_ANIME, AspectRatioOption.RATIO_16_9) },
                                modifier = Modifier.testTag("hero_create_video_btn"),
                                colors = ButtonDefaults.buttonColors(containerColor = NegmViolet),
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isArabic) "ابدأ الإنشاء الآن" else "Create Video")
                            }
                            OutlinedButton(
                                onClick = onOpenExplore,
                                modifier = Modifier.testTag("hero_explore_40_btn"),
                            ) {
                                Icon(Icons.Default.Explore, contentDescription = null, modifier = Modifier.size(18.dp), tint = NegmElectricBlue)
                                Spacer(Modifier.width(6.dp))
                                Text(if (isArabic) "مكتبة 40 فيديو" else "40 Demos", color = NegmElectricBlue)
                            }
                        }
                    }
                }
            }
        }

        // 5 Live Platform Stats
        item {
            Text(
                text = if (isArabic) "إحصائيات المنصة المباشرة" else "Live Studio Telemetry",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    StatMetricTile(
                        label = if (isArabic) "إجمالي الفيديوهات" else "Total Videos",
                        value = totalVideosCount.toString(),
                        accent = NegmElectricBlue,
                        modifier = Modifier.width(140.dp),
                    )
                }
                item {
                    StatMetricTile(
                        label = if (isArabic) "عدد المشاريع" else "Projects",
                        value = projects.size.toString(),
                        accent = NegmVioletGlow,
                        modifier = Modifier.width(130.dp),
                    )
                }
                item {
                    StatMetricTile(
                        label = if (isArabic) "المشاهدات" else "Views",
                        value = "%,d".format(totalViews),
                        accent = NegmEmerald,
                        modifier = Modifier.width(145.dp),
                    )
                }
                item {
                    StatMetricTile(
                        label = if (isArabic) "التحميلات" else "Downloads",
                        value = "%,d".format(totalDownloads),
                        accent = NegmAmber,
                        modifier = Modifier.width(140.dp),
                    )
                }
                item {
                    StatMetricTile(
                        label = if (isArabic) "المشاركات" else "Shares",
                        value = "%,d".format(totalShares),
                        accent = NegmRose,
                        modifier = Modifier.width(130.dp),
                    )
                }
            }
        }

        // All Studio Tools Grid (2-column pairs)
        item {
            Text(
                text = if (isArabic) "أدوات استوديو NEGM AI" else "NEGM AI Production Suite",
                style = MaterialTheme.typography.titleMedium,
            )
        }

        items(tools.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pair.forEach { tool ->
                    GlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = tool.onClick)
                            .testTag("tool_${tool.id}"),
                        borderColor = tool.accent.copy(alpha = 0.42f),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(tool.accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = tool.icon,
                                    contentDescription = tool.titleEn,
                                    tint = tool.accent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Text(
                                text = if (isArabic) tool.titleAr else tool.titleEn,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        // Featured Videos
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isArabic) "نماذج أنيمي القلم الرصاص والأفلام" else "Featured Pencil Anime & Cinema",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = if (isArabic) "عرض الـ 40" else "See all 40",
                    style = MaterialTheme.typography.labelLarge,
                    color = NegmElectricBlue,
                    modifier = Modifier
                        .clickable(onClick = onOpenExplore)
                        .padding(6.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(featured, key = { it.slug }) { demo ->
                    val renderStatus = batchProgress[demo.slug]?.status
                    GlassCard(
                        modifier = Modifier
                            .width(235.dp)
                            .clickable { onOpenVideo(demo.slug) }
                            .testTag("featured_${demo.slug}"),
                    ) {
                        CoverArtThumbnail(
                            coverKey = demo.coverKey,
                            contentDescription = demo.titleEn,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(118.dp),
                            badge = if (renderStatus == RenderStatus.READY) "MP4 READY" else "${demo.durationSec}s",
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (isArabic) demo.titleAr else demo.titleEn,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isArabic) demo.categoryAr else demo.categoryEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = NegmElectricBlue,
                        )
                    }
                }
            }
        }
    }
}
