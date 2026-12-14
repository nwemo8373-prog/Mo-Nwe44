package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.FirebaseRuntime
import com.example.engine.DemoLibraryCatalog
import com.example.model.AspectRatioOption
import com.example.model.RenderStatus
import com.example.model.VideoQuality
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.NegmAmber
import com.example.ui.theme.NegmElectricBlue
import com.example.ui.theme.NegmEmerald
import com.example.ui.theme.NegmRose
import com.example.ui.theme.NegmTextSecondary
import com.example.ui.theme.NegmViolet
import com.example.viewmodel.StudioViewModel

@Composable
fun EngineManagerScreen(
    viewModel: StudioViewModel,
    isArabic: Boolean,
) {
    val engines by viewModel.engines.collectAsStateWithLifecycle()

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
                    text = if (isArabic) "مدير محركات الذكاء الاصطناعي" else "AI Engine Manager",
                    style = MaterialTheme.typography.titleLarge,
                )
                OutlinedButton(
                    onClick = { viewModel.refreshEngines() },
                    modifier = Modifier.testTag("refresh_engines_btn"),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isArabic) "فحص" else "Refresh")
                }
            }
        }

        items(engines, key = { it.id }) { eng ->
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (eng.isAvailableNow) NegmEmerald.copy(alpha = 0.45f) else NegmAmber.copy(alpha = 0.35f),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Memory, contentDescription = null, tint = NegmElectricBlue)
                        Text(eng.name, style = MaterialTheme.typography.titleMedium)
                    }
                    StatusPill(
                        text = if (eng.isAvailableNow) {
                            if (isArabic) "متصل" else "ACTIVE"
                        } else {
                            if (isArabic) "محوّل جاهز" else "STANDBY"
                        },
                        color = if (eng.isAvailableNow) NegmEmerald else NegmAmber,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isArabic) eng.categoryAr else eng.categoryEn,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = eng.outputsSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = NegmElectricBlue,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        text = if (eng.isFreeTier) (if (isArabic) "مجاني" else "FREE") else (if (isArabic) "مدفوع/Blaze" else "PAID/BLAZE"),
                        color = if (eng.isFreeTier) NegmEmerald else NegmAmber,
                    )
                    if (eng.supportsAudio) StatusPill(text = "AUDIO", color = NegmViolet)
                    if (eng.supportsVideo) StatusPill(text = "VIDEO MP4", color = NegmElectricBlue)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${if (isArabic) eng.limitsAr else eng.limitsEn} • ${if (isArabic) eng.statusNoteAr else eng.statusNoteEn}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NegmTextSecondary,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsAndProfileScreen(
    viewModel: StudioViewModel,
    isArabic: Boolean,
    creatorName: String,
    creatorEmail: String?,
    isLocalMode: Boolean,
    onSignedOut: () -> Unit,
    onOpenEngines: () -> Unit,
    onOpenAdmin: () -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val downloads by viewModel.downloadHistory.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            var editName by androidx.compose.runtime.remember(creatorName) { androidx.compose.runtime.mutableStateOf(creatorName) }
            var editBio by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
            var profileMsg by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isArabic) "الملف الشخصي للمنشئ" else "Creator Profile",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(6.dp))
                Text(creatorName, style = MaterialTheme.typography.titleMedium, color = NegmElectricBlue)
                Text(
                    text = creatorEmail ?: if (isArabic) "وضع الزائر المحلي • سجّل الدخول للمزامنة السحابية" else "Guest Local Mode • Sign in for Firebase sync",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NegmTextSecondary,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(text = "${projects.size} Projects", color = NegmViolet)
                    StatusPill(text = "${downloads.size} Downloads", color = NegmEmerald)
                }

                Spacer(Modifier.height(12.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = editName,
                    onValueChange = { editName = it },
                    label = { Text(if (isArabic) "اسم المنشئ العام" else "Creator Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = editBio,
                    onValueChange = { editBio = it },
                    label = { Text(if (isArabic) "النبذة التعريفية (Bio)" else "Creator Bio") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        viewModel.updateCreatorProfile(editName, editBio) { res ->
                            profileMsg = res.fold(
                                onSuccess = { if (isArabic) "تم تحديث الملف الشخصي في Firebase" else "Creator profile updated!" },
                                onFailure = { it.localizedMessage ?: "Failed to update profile" },
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (isArabic) "حفظ الملف الشخصي" else "Save Profile")
                }
                if (!profileMsg.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(profileMsg!!, style = MaterialTheme.typography.bodyMedium, color = NegmEmerald)
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isArabic) "اللغة والاتجاه (RTL / LTR)" else "Language & Layout Direction",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.isArabic,
                        onClick = { viewModel.toggleLanguage(true) },
                        label = { Text("العربية (RTL)") },
                        leadingIcon = { Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("settings_lang_ar"),
                    )
                    FilterChip(
                        selected = !settings.isArabic,
                        onClick = { viewModel.toggleLanguage(false) },
                        label = { Text("English (LTR)") },
                        modifier = Modifier.testTag("settings_lang_en"),
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (isArabic) "جودة التصدير الافتراضية" else "Default Export Quality",
                    style = MaterialTheme.typography.labelLarge,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoQuality.entries.forEach { q ->
                        FilterChip(
                            selected = settings.defaultQuality == q,
                            onClick = { viewModel.updateDefaultQuality(q) },
                            label = { Text(q.label) },
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isArabic) "الأبعاد الافتراضية" else "Default Aspect Ratio",
                    style = MaterialTheme.typography.labelLarge,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AspectRatioOption.entries.forEach { r ->
                        FilterChip(
                            selected = settings.defaultAspectRatio == r,
                            onClick = { viewModel.updateDefaultAspectRatio(r) },
                            label = { Text(r.label) },
                        )
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(onClick = onOpenEngines, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Memory, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isArabic) "المحركات" else "AI Engines")
                    }
                    OutlinedButton(onClick = onOpenAdmin, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isArabic) "لوحة الإدارة" else "Admin")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        signOutFromStudio(context, credentialManager, scope, onSignedOut)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isLocalMode) NegmViolet else NegmRose,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_out_btn"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isLocalMode) {
                            if (isArabic) "تسجيل الدخول أو إنشاء حساب" else "Sign In / Create Account"
                        } else {
                            if (isArabic) "تسجيل الخروج" else "Sign Out"
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun AdminDashboardScreen(
    viewModel: StudioViewModel,
    isArabic: Boolean,
    onOpenEngines: () -> Unit,
) {
    val context = LocalContext.current
    val firebaseReady = remember(context) { FirebaseRuntime.isFirebaseReady(context) }
    val currentUser = remember(context) { FirebaseRuntime.getAuthOrNull(context)?.currentUser }
    val isVerifiedAdmin = currentUser?.isEmailVerified == true && currentUser.email == "nwemo8373@gmail.com"

    val creators by viewModel.cloudCreators.collectAsStateWithLifecycle()
    val cloudVideos by viewModel.cloudPublicVideos.collectAsStateWithLifecycle()
    val localLogs by viewModel.localLogs.collectAsStateWithLifecycle()
    val batchProgress by viewModel.batchProgress.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()

    val renderedDemos = batchProgress.values.count { it.status == RenderStatus.READY }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isArabic) "لوحة تحكم الإدارة" else "Admin Control Center",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    StatusPill(
                        text = when {
                            isVerifiedAdmin -> "VERIFIED ADMIN"
                            !firebaseReady -> "LOCAL DIAGNOSTICS"
                            else -> "RESTRICTED (FIRESTORE ENFORCED)"
                        },
                        color = if (isVerifiedAdmin) NegmEmerald else NegmAmber,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (firebaseReady && !isVerifiedAdmin) {
                        if (isArabic) "صلاحيات الإدارة محمية في قواعد Firestore لحساب المسؤول الموثّق فقط (لا يعتمد على إخفاء الواجهة)."
                        else "Cloud admin mutations and logs are strictly enforced by Firestore Security Rules for verified admin accounts."
                    } else {
                        if (isArabic) "مراقبة المستخدمين، الفيديوهات العامة، محركات الذكاء الاصطناعي، وسجل الأخطاء."
                        else "Monitor creators, public videos, AI engines, render queue, and diagnostics logs."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = NegmTextSecondary,
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassCard(modifier = Modifier.weight(1f)) {
                    Text("${creators.size}", style = MaterialTheme.typography.headlineMedium, color = NegmElectricBlue)
                    Text(if (isArabic) "المنشئون" else "Creators", style = MaterialTheme.typography.bodyMedium)
                }
                GlassCard(modifier = Modifier.weight(1f)) {
                    Text("${cloudVideos.size + projects.size}", style = MaterialTheme.typography.headlineMedium, color = NegmViolet)
                    Text(if (isArabic) "الفيديوهات" else "Videos", style = MaterialTheme.typography.bodyMedium)
                }
                GlassCard(modifier = Modifier.weight(1f)) {
                    Text("$renderedDemos / ${DemoLibraryCatalog.allVideos.size}", style = MaterialTheme.typography.headlineMedium, color = NegmEmerald)
                    Text(if (isArabic) "MP4 جاهز" else "Demos MP4", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = onOpenEngines, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Memory, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isArabic) "حالة المحركات" else "AI Engines")
                }
                OutlinedButton(
                    onClick = { viewModel.clearLocalLogs() },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isArabic) "مسح السجل" else "Clear Logs")
                }
            }
        }

        item {
            Text(
                text = if (isArabic) "سجل المهام والأخطاء (${localLogs.size})" else "Execution & Error Logs (${localLogs.size})",
                style = MaterialTheme.typography.titleMedium,
            )
        }

        items(localLogs, key = { it.id }) { log ->
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (log.level == "ERROR") NegmRose.copy(alpha = 0.5f) else NegmElectricBlue.copy(alpha = 0.3f),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(log.source, style = MaterialTheme.typography.labelLarge, color = NegmElectricBlue)
                    StatusPill(
                        text = log.level,
                        color = if (log.level == "ERROR") NegmRose else NegmEmerald,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(log.message, style = MaterialTheme.typography.bodyMedium, color = NegmTextSecondary)
            }
        }
    }
}
