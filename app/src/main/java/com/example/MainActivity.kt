package com.example

import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VideoSettings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.FirebaseRuntime
import com.example.core.SettingsRepository
import com.example.core.UserSettings
import com.example.core.configureAppCheck
import com.example.ui.components.NegmBrandLogo
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.EngineManagerScreen
import com.example.ui.screens.ExploreDemosScreen
import com.example.ui.screens.PencilAnimeStudioScreen
import com.example.ui.screens.ProjectFilterTab
import com.example.ui.screens.ProjectsAndDownloadsScreen
import com.example.ui.screens.SettingsAndProfileScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.VideoDetailScreen
import com.example.ui.theme.NegmElectricBlue
import com.example.ui.theme.NegmObsidian
import com.example.ui.theme.NegmAiStudioTheme
import com.example.viewmodel.StudioViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

object NegmRoutes {
    const val DASHBOARD = "dashboard"
    const val STUDIO = "studio"
    const val PENCIL_STUDIO = "pencil_studio"
    const val EXPLORE = "explore"
    const val EDITOR = "editor"
    const val PROJECTS = "projects"
    const val DOWNLOADS = "downloads"
    const val ENGINES = "engines"
    const val SETTINGS = "settings"
    const val ADMIN = "admin"
    const val VIDEO_DETAIL = "video/{slug}"
    fun videoDetail(slug: String) = "video/$slug"
}

private data class TopNavItem(
    val route: String,
    val labelAr: String,
    val labelEn: String,
    val icon: ImageVector,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // STEP 1: Configure Firebase App Check with launch intent before setContent/ViewModels
        configureAppCheck(this, intent)

        val initialDeepLinkSlug = extractVideoSlugFromIntent(intent)

        setContent {
            NegmAiStudioTheme {
                NegmStudioAppRoot(initialDeepLinkSlug = initialDeepLinkSlug)
            }
        }
    }

    private fun extractVideoSlugFromIntent(intent: Intent?): String? {
        val data = intent?.data ?: return null
        val segments = data.pathSegments
        return when {
            data.scheme == "negmai" && data.host == "video" -> segments.firstOrNull()
            segments.size >= 2 && segments[0] == "video" -> segments[1]
            else -> null
        }
    }
}

@Composable
fun NegmStudioAppRoot(initialDeepLinkSlug: String? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsRepo = remember(context) { SettingsRepository(context) }
    val settings by settingsRepo.settingsFlow.collectAsStateWithLifecycle(initialValue = UserSettings())
    val isFirebaseReady = remember(context) { FirebaseRuntime.isFirebaseReady(context) }
    val firebaseAuth = remember(context) { FirebaseRuntime.getAuthOrNull(context) }

    var currentUser by remember { mutableStateOf<FirebaseUser?>(firebaseAuth?.currentUser) }
    var localStudioEntered by remember { mutableStateOf(false) }

    DisposableEffect(firebaseAuth) {
        if (firebaseAuth == null) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
            }
            firebaseAuth.addAuthStateListener(listener)
            onDispose { firebaseAuth.removeAuthStateListener(listener) }
        }
    }

    val layoutDir = if (settings.isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        val user = currentUser
        if (user == null && !localStudioEntered && !settings.localStudioModeEnabled) {
            AuthScreen(
                isArabic = settings.isArabic,
                onToggleLanguage = { scope.launch { settingsRepo.setArabic(!settings.isArabic) } },
                onAuthSuccess = {
                    currentUser = firebaseAuth?.currentUser
                    localStudioEntered = false
                    scope.launch { settingsRepo.setLocalStudioMode(false) }
                },
                onEnterLocalStudio = {
                    localStudioEntered = true
                    scope.launch { settingsRepo.setLocalStudioMode(true) }
                },
            )
        } else {
            val uid = user?.uid ?: "local_creator"
            val displayName = user?.displayName?.takeIf { it.isNotBlank() } ?: settings.localCreatorName
            key(uid) {
                val studioViewModel: StudioViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) as Application
                            StudioViewModel(app, currentUserId = uid, currentUserName = displayName)
                        }
                    },
                )
                NegmMainShell(
                    viewModel = studioViewModel,
                    isArabic = settings.isArabic,
                    creatorName = displayName,
                    creatorEmail = user?.email,
                    isLocalMode = user == null,
                    initialDeepLinkSlug = initialDeepLinkSlug,
                    onSignedOut = {
                        localStudioEntered = false
                        scope.launch { settingsRepo.setLocalStudioMode(false) }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NegmMainShell(
    viewModel: StudioViewModel,
    isArabic: Boolean,
    creatorName: String,
    creatorEmail: String?,
    isLocalMode: Boolean,
    initialDeepLinkSlug: String?,
    onSignedOut: () -> Unit,
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: NegmRoutes.DASHBOARD

    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val downloads by viewModel.downloadHistory.collectAsStateWithLifecycle()
    val batchProgress by viewModel.batchProgress.collectAsStateWithLifecycle()

    LaunchedEffect(initialDeepLinkSlug) {
        if (!initialDeepLinkSlug.isNullOrBlank()) {
            navController.navigate(NegmRoutes.videoDetail(initialDeepLinkSlug)) {
                launchSingleTop = true
            }
        }
    }

    val navItems = listOf(
        TopNavItem(NegmRoutes.DASHBOARD, "الرئيسية", "Home", Icons.Default.Home),
        TopNavItem(NegmRoutes.STUDIO, "الاستوديو", "Studio", Icons.Default.AutoAwesome),
        TopNavItem(NegmRoutes.EXPLORE, "40 فيديو", "Explore", Icons.Default.Explore),
        TopNavItem(NegmRoutes.EDITOR, "المحرر", "Editor", Icons.Default.VideoSettings),
        TopNavItem(NegmRoutes.PROJECTS, "مشاريعي", "Projects", Icons.Default.FolderCopy),
    )

    fun navigateTop(route: String) {
        navController.navigate(route) {
            popUpTo(NegmRoutes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = NegmObsidian,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = NegmObsidian.copy(alpha = 0.94f)),
                    title = { NegmBrandLogo(size = 34.dp, showWordmark = true, isArabic = isArabic) },
                    actions = {
                        if (isLocalMode) {
                            IconButton(
                                onClick = onSignedOut,
                                modifier = Modifier.testTag("topbar_signin_btn"),
                            ) {
                                Icon(Icons.Default.Login, contentDescription = "Sign In / Create Account", tint = NegmElectricBlue)
                            }
                        }
                        IconButton(
                            onClick = { viewModel.toggleLanguage(!isArabic) },
                            modifier = Modifier.testTag("topbar_lang_btn"),
                        ) {
                            Icon(Icons.Default.Language, contentDescription = "Toggle Arabic/English", tint = NegmElectricBlue)
                        }
                        IconButton(
                            onClick = { navigateTop(NegmRoutes.SETTINGS) },
                            modifier = Modifier.testTag("topbar_profile_btn"),
                        ) {
                            Icon(Icons.Default.Person, contentDescription = "Profile & Settings")
                        }
                    },
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = NegmObsidian) {
                        navItems.forEach { item ->
                            NavigationBarItem(
                                selected = currentRoute == item.route,
                                onClick = { navigateTop(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.labelEn) },
                                label = { Text(if (isArabic) item.labelAr else item.labelEn) },
                                modifier = Modifier.testTag("nav_${item.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(containerColor = NegmObsidian) {
                        navItems.forEach { item ->
                            NavigationRailItem(
                                selected = currentRoute == item.route,
                                onClick = { navigateTop(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.labelEn) },
                                label = { Text(if (isArabic) item.labelAr else item.labelEn) },
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = NegmRoutes.DASHBOARD,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(NegmRoutes.DASHBOARD) {
                        DashboardScreen(
                            isArabic = isArabic,
                            projects = projects,
                            downloads = downloads,
                            batchProgress = batchProgress,
                            onOpenStudio = { style, aspect ->
                                viewModel.startNewProject(style, aspect)
                                navigateTop(NegmRoutes.STUDIO)
                            },
                            onOpenPencilStudio = { navController.navigate(NegmRoutes.PENCIL_STUDIO) },
                            onOpenEditor = { navigateTop(NegmRoutes.EDITOR) },
                            onOpenExplore = { navigateTop(NegmRoutes.EXPLORE) },
                            onOpenProjects = { navigateTop(NegmRoutes.PROJECTS) },
                            onOpenDownloads = { navController.navigate(NegmRoutes.DOWNLOADS) },
                            onOpenEngines = { navController.navigate(NegmRoutes.ENGINES) },
                            onOpenSettings = { navController.navigate(NegmRoutes.SETTINGS) },
                            onOpenAdmin = { navController.navigate(NegmRoutes.ADMIN) },
                            onOpenVideo = { slug -> navController.navigate(NegmRoutes.videoDetail(slug)) },
                        )
                    }
                    composable(NegmRoutes.PENCIL_STUDIO) {
                        PencilAnimeStudioScreen(
                            viewModel = viewModel,
                            isArabic = isArabic,
                            onAppliedToVideo = { navigateTop(NegmRoutes.STUDIO) },
                        )
                    }
                    composable(NegmRoutes.STUDIO) {
                        StudioScreen(
                            viewModel = viewModel,
                            isArabic = isArabic,
                            onOpenEditor = { navigateTop(NegmRoutes.EDITOR) },
                            onWatchRendered = { slug -> navController.navigate(NegmRoutes.videoDetail(slug)) },
                        )
                    }
                    composable(NegmRoutes.EXPLORE) {
                        ExploreDemosScreen(
                            viewModel = viewModel,
                            isArabic = isArabic,
                            onOpenVideo = { slug -> navController.navigate(NegmRoutes.videoDetail(slug)) },
                        )
                    }
                    composable(NegmRoutes.EDITOR) {
                        EditorScreen(viewModel = viewModel, isArabic = isArabic)
                    }
                    composable(NegmRoutes.PROJECTS) {
                        ProjectsAndDownloadsScreen(
                            viewModel = viewModel,
                            isArabic = isArabic,
                            initialTab = ProjectFilterTab.ALL,
                            onCreateNew = {
                                viewModel.startNewProject()
                                navigateTop(NegmRoutes.STUDIO)
                            },
                            onResumeInEditor = { proj ->
                                viewModel.loadProjectIntoWorkspace(proj)
                                navigateTop(NegmRoutes.EDITOR)
                            },
                            onOpenVideo = { slug -> navController.navigate(NegmRoutes.videoDetail(slug)) },
                        )
                    }
                    composable(NegmRoutes.DOWNLOADS) {
                        ProjectsAndDownloadsScreen(
                            viewModel = viewModel,
                            isArabic = isArabic,
                            initialTab = ProjectFilterTab.DOWNLOADS,
                            onCreateNew = { navigateTop(NegmRoutes.STUDIO) },
                            onResumeInEditor = { proj ->
                                viewModel.loadProjectIntoWorkspace(proj)
                                navigateTop(NegmRoutes.EDITOR)
                            },
                            onOpenVideo = { slug -> navController.navigate(NegmRoutes.videoDetail(slug)) },
                        )
                    }
                    composable(NegmRoutes.ENGINES) {
                        EngineManagerScreen(viewModel = viewModel, isArabic = isArabic)
                    }
                    composable(NegmRoutes.SETTINGS) {
                        SettingsAndProfileScreen(
                            viewModel = viewModel,
                            isArabic = isArabic,
                            creatorName = creatorName,
                            creatorEmail = creatorEmail,
                            isLocalMode = isLocalMode,
                            onSignedOut = onSignedOut,
                            onOpenEngines = { navController.navigate(NegmRoutes.ENGINES) },
                            onOpenAdmin = { navController.navigate(NegmRoutes.ADMIN) },
                        )
                    }
                    composable(NegmRoutes.ADMIN) {
                        AdminDashboardScreen(
                            viewModel = viewModel,
                            isArabic = isArabic,
                            onOpenEngines = { navController.navigate(NegmRoutes.ENGINES) },
                        )
                    }
                    composable(
                        route = NegmRoutes.VIDEO_DETAIL,
                        arguments = listOf(navArgument("slug") { type = NavType.StringType }),
                    ) { entry ->
                        val slug = entry.arguments?.getString("slug") ?: "negm-anime-001"
                        VideoDetailScreen(
                            slug = slug,
                            viewModel = viewModel,
                            isArabic = isArabic,
                            onBack = { navController.popBackStack() },
                            onOpenVideo = { nextSlug -> navController.navigate(NegmRoutes.videoDetail(nextSlug)) },
                            onOpenEditor = { navigateTop(NegmRoutes.EDITOR) },
                            onOpenProfile = { navController.navigate(NegmRoutes.SETTINGS) },
                        )
                    }
                }
            }
        }
    }
}
