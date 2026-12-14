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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ProjectEntity
import com.example.model.ProjectStatus
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.NegmAmber
import com.example.ui.theme.NegmElectricBlue
import com.example.ui.theme.NegmEmerald
import com.example.ui.theme.NegmRose
import com.example.ui.theme.NegmTextSecondary
import com.example.ui.theme.NegmViolet
import com.example.viewmodel.StudioViewModel

enum class ProjectFilterTab(val titleAr: String, val titleEn: String) {
    ALL("كل المشاريع", "All"),
    DRAFT("مسودات", "Drafts"),
    COMPLETED("مكتملة", "Completed"),
    PROCESSING("قيد التنفيذ", "Processing"),
    FAILED("فاشلة", "Failed"),
    DOWNLOADS("سجل التحميلات", "Downloads"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectsAndDownloadsScreen(
    viewModel: StudioViewModel,
    isArabic: Boolean,
    initialTab: ProjectFilterTab = ProjectFilterTab.ALL,
    onCreateNew: () -> Unit,
    onResumeInEditor: (ProjectEntity) -> Unit,
    onOpenVideo: (String) -> Unit,
) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val downloads by viewModel.downloadHistory.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var feedback by remember { mutableStateOf<String?>(null) }

    val filteredProjects = remember(projects, selectedTab) {
        when (selectedTab) {
            ProjectFilterTab.ALL -> projects
            ProjectFilterTab.DRAFT -> projects.filter { it.status == ProjectStatus.DRAFT.name }
            ProjectFilterTab.COMPLETED -> projects.filter { it.status == ProjectStatus.COMPLETED.name }
            ProjectFilterTab.PROCESSING -> projects.filter { it.status == ProjectStatus.PROCESSING.name }
            ProjectFilterTab.FAILED -> projects.filter { it.status == ProjectStatus.FAILED.name }
            ProjectFilterTab.DOWNLOADS -> emptyList()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isArabic) "مشاريعي ومركز التحميلات" else "Projects & Download Center",
                    style = MaterialTheme.typography.titleLarge,
                )
                Button(
                    onClick = onCreateNew,
                    colors = ButtonDefaults.buttonColors(containerColor = NegmViolet),
                    modifier = Modifier.testTag("projects_new_btn"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isArabic) "مشروع جديد" else "New")
                }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProjectFilterTab.entries.forEach { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(if (isArabic) tab.titleAr else tab.titleEn) },
                        modifier = Modifier.testTag("project_tab_${tab.name}"),
                    )
                }
            }
            if (!feedback.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(text = feedback!!, style = MaterialTheme.typography.bodyMedium, color = NegmEmerald)
            }
        }

        if (selectedTab == ProjectFilterTab.DOWNLOADS) {
            if (downloads.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (isArabic) "لا توجد تحميلات محفوظة بعد. قم بتنزيل أي فيديو MP4 ليظهر هنا."
                            else "No downloaded MP4 files yet. Save any rendered video to see it here.",
                            color = NegmTextSecondary,
                        )
                    }
                }
            } else {
                items(downloads, key = { it.id }) { dl ->
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenVideo(dl.slug) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dl.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${dl.quality} • ${dl.fileSizeBytes / 1024} KB • ${dl.filePath}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NegmTextSecondary,
                                )
                            }
                            StatusPill(text = "SAVED", color = NegmEmerald)
                        }
                    }
                }
            }
        } else {
            if (filteredProjects.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (isArabic) "لا توجد مشاريع في هذا التصنيف حالياً."
                            else "No projects in this category yet.",
                            color = NegmTextSecondary,
                        )
                    }
                }
            } else {
                items(filteredProjects, key = { it.id }) { proj ->
                    val statusColor = when (proj.status) {
                        ProjectStatus.COMPLETED.name -> NegmEmerald
                        ProjectStatus.PROCESSING.name -> NegmElectricBlue
                        ProjectStatus.FAILED.name -> NegmRose
                        else -> NegmAmber
                    }
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(proj.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${proj.style} • ${proj.aspectRatio} • ${proj.quality} • ${proj.privacy}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NegmTextSecondary,
                                )
                            }
                            StatusPill(text = proj.status, color = statusColor)
                        }
                        if (!proj.errorMessage.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(proj.errorMessage, style = MaterialTheme.typography.bodyMedium, color = NegmRose)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onResumeInEditor(proj) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isArabic) "استكمال" else "Resume")
                            }
                            OutlinedButton(
                                onClick = { onOpenVideo(proj.slug) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isArabic) "عرض" else "Watch")
                            }
                            if (!proj.outputMp4Path.isNullOrBlank()) {
                                IconButton(
                                    onClick = {
                                        viewModel.downloadMp4ToGallery(proj.slug, proj.title, proj.outputMp4Path) {
                                            feedback = it
                                        }
                                    },
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = "Download MP4", tint = NegmEmerald)
                                }
                                IconButton(
                                    onClick = {
                                        viewModel.shareVideo(context, proj.slug, proj.title, proj.outputMp4Path)
                                    },
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Share Video", tint = NegmElectricBlue)
                                }
                            }
                            IconButton(onClick = { viewModel.deleteProject(proj.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Project", tint = NegmRose)
                            }
                        }
                    }
                }
            }
        }
    }
}
