package com.example.ui

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.auth.AuthRepository
import com.example.data.CpanelRepository
import com.example.data.model.AccentPreset
import com.example.data.model.ManagedApp
import com.example.data.model.SavedBrowserTab
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import com.example.ui.components.CpanelBrandLogo
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AddEditAppScreen
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AppDetailsScreen
import com.example.ui.screens.AppsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DomainManagerScreen
import com.example.ui.screens.HostingManagerScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.WebViewBrowserScreen
import com.example.ui.theme.BannerIndigo
import com.example.ui.theme.BannerPurple
import com.example.ui.theme.CpanelTheme
import com.example.ui.theme.LocalCpanelColors

object CpanelRoutes {
    const val DASHBOARD = "dashboard"
    const val APPS = "apps"
    const val APPS_WITH_CAT = "apps?categoryId={categoryId}"
    const val ADD_APP = "add_app?categoryId={categoryId}&prefillTitle={prefillTitle}&prefillUrl={prefillUrl}"
    const val EDIT_APP = "edit_app/{appId}"
    const val APP_DETAILS = "app_details/{appId}"
    const val WEBVIEW = "webview"
    const val DOMAINS = "domains"
    const val HOSTING = "hosting"
    const val ADMIN = "admin"
    const val CATEGORIES = "categories"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val MORE = "more"

    fun apps(categoryId: String? = null): String =
        if (categoryId.isNullOrBlank()) APPS else "apps?categoryId=${Uri.encode(categoryId)}"

    fun addApp(categoryId: String? = null, prefillTitle: String? = null, prefillUrl: String? = null): String {
        val params = buildList {
            if (!categoryId.isNullOrBlank()) add("categoryId=${Uri.encode(categoryId)}")
            if (!prefillTitle.isNullOrBlank()) add("prefillTitle=${Uri.encode(prefillTitle)}")
            if (!prefillUrl.isNullOrBlank()) add("prefillUrl=${Uri.encode(prefillUrl)}")
        }
        return if (params.isEmpty()) "add_app" else "add_app?${params.joinToString("&")}"
    }

    fun editApp(appId: String): String = "edit_app/${Uri.encode(appId)}"
    fun appDetails(appId: String): String = "app_details/${Uri.encode(appId)}"
}

private enum class RootStage { SPLASH, AUTH, MAIN }

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val primaryTabs = listOf(
    BottomTab(CpanelRoutes.DASHBOARD, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    BottomTab(CpanelRoutes.APPS, "Apps", Icons.Filled.GridView, Icons.Outlined.GridView, "nav_apps"),
    BottomTab(CpanelRoutes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings"),
    BottomTab(CpanelRoutes.MORE, "More", Icons.Filled.Apps, Icons.Outlined.Apps, "nav_more"),
)

@Composable
fun CpanelRootApp() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val authRepository = remember(appContext) { AuthRepository(appContext) }

    var activeUser by remember { mutableStateOf<UserProfile?>(null) }
    var splashDone by remember { mutableStateOf(false) }
    var pendingAuthNotice by remember { mutableStateOf<String?>(null) }

    val stage = when {
        !splashDone -> RootStage.SPLASH
        activeUser == null -> RootStage.AUTH
        else -> RootStage.MAIN
    }

    AnimatedContent(
        targetState = stage,
        transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(240)) },
        label = "root_stage_transition"
    ) { target ->
        when (target) {
            RootStage.SPLASH -> {
                CpanelTheme(darkTheme = true, accentPreset = AccentPreset.ORANGE) {
                    SplashScreen(onFinished = { splashDone = true })
                }
            }
            RootStage.AUTH -> {
                CpanelTheme(darkTheme = true, accentPreset = AccentPreset.ORANGE) {
                    AuthScreen(
                        authRepository = authRepository,
                        onAuthenticated = { profile, notice ->
                            pendingAuthNotice = notice
                            activeUser = profile
                        }
                    )
                }
            }
            RootStage.MAIN -> {
                val user = activeUser
                if (user != null) {
                    val accountLabel = "Passkey Vault • ${user.displayName?.takeIf { it.isNotBlank() } ?: "salam864.shop"}"

                    key(user.userId) {
                        val vm: CpanelViewModel = viewModel(
                            key = user.userId,
                            factory = viewModelFactory {
                                initializer {
                                    CpanelViewModel(
                                        userId = user.userId,
                                        userDisplayName = user.displayName,
                                        userEmail = user.email,
                                        userPhoneNumber = user.phoneNumber,
                                        repository = CpanelRepository(appContext),
                                        appContext = appContext
                                    )
                                }
                            }
                        )

                        LaunchedEffect(user.userId, pendingAuthNotice) {
                            val notice = pendingAuthNotice
                            if (!notice.isNullOrBlank()) {
                                vm.notify(notice)
                                pendingAuthNotice = null
                            }
                        }

                        CpanelMainShell(
                            viewModel = vm,
                            userDisplayName = user.displayName,
                            userAccountLabel = accountLabel,
                            onSignOut = {
                                authRepository.lockVault()
                                pendingAuthNotice = null
                                activeUser = null
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CpanelMainShell(
    viewModel: CpanelViewModel,
    userDisplayName: String?,
    userAccountLabel: String?,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val appsState by viewModel.appsState.collectAsStateWithLifecycle()
    val categoriesState by viewModel.categoriesState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val savedTabs by viewModel.savedTabs.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val busyMessage by viewModel.busyMessage.collectAsStateWithLifecycle()
    val browserSession by viewModel.activeBrowserSession.collectAsStateWithLifecycle()

    val apps = (appsState as? UiState.Success)?.data.orEmpty()
    val categories = (categoriesState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(viewModel) {
        viewModel.toastMessages.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun openInWebView(title: String, url: String, appId: String? = null) {
        val req = viewModel.prepareBrowserLaunch(title, url, appId)
        if (req != null) {
            navController.navigate(CpanelRoutes.WEBVIEW) {
                launchSingleTop = true
            }
        }
    }

    fun resumeRecentTab(tab: SavedBrowserTab?) {
        val req = viewModel.prepareResumeSavedTab(tab)
        if (req != null) {
            navController.navigate(CpanelRoutes.WEBVIEW) {
                launchSingleTop = true
            }
        }
    }

    CpanelTheme(
        darkTheme = settings.darkModeEnabled,
        accentPreset = settings.resolvedAccent()
    ) {
        val colors = LocalCpanelColors.current
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: CpanelRoutes.DASHBOARD

        val isWebViewRoute = currentRoute == CpanelRoutes.WEBVIEW
        val showChromeNav = currentRoute in setOf(
            CpanelRoutes.DASHBOARD,
            CpanelRoutes.APPS,
            CpanelRoutes.APPS_WITH_CAT,
            CpanelRoutes.SETTINGS,
            CpanelRoutes.MORE
        )

        fun navigateTab(route: String) {
            navController.navigate(route) {
                popUpTo(CpanelRoutes.DASHBOARD) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.backgroundBrush)
        ) {
            val useRail = maxWidth >= 680.dp && showChromeNav

            if (colors.isDark && !isWebViewRoute) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Subtle Data Center rack blueprint grid lines
                    val gridStep = 44.dp.toPx()
                    val gridColor = Color(0xFF38BDF8).copy(alpha = 0.045f)
                    var x = 0f
                    while (x <= size.width) {
                        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                        x += gridStep
                    }
                    var y = 0f
                    while (y <= size.height) {
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        y += gridStep
                    }

                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(BannerIndigo.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset(size.width * 0.9f, size.height * 0.08f),
                            radius = size.minDimension * 0.65f
                        ),
                        radius = size.minDimension * 0.65f,
                        center = Offset(size.width * 0.9f, size.height * 0.08f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(BannerPurple.copy(alpha = 0.11f), Color.Transparent),
                            center = Offset(size.width * 0.08f, size.height * 0.85f),
                            radius = size.minDimension * 0.6f
                        ),
                        radius = size.minDimension * 0.6f,
                        center = Offset(size.width * 0.08f, size.height * 0.85f)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        containerColor = colors.navBarBg,
                        modifier = Modifier
                            .fillMaxHeight()
                            .border(1.dp, colors.subtleBorder)
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(vertical = 12.dp),
                        header = {
                            CpanelBrandLogo(size = 42.dp, cornerRadius = 11.dp, fontSize = 19.sp)
                            Spacer(Modifier.height(16.dp))
                        }
                    ) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route ||
                                (tab.route == CpanelRoutes.APPS && currentRoute == CpanelRoutes.APPS_WITH_CAT)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = colors.accentStart,
                                    selectedTextColor = colors.accentStart,
                                    indicatorColor = colors.accentMid.copy(alpha = 0.18f),
                                    unselectedIconColor = colors.textMuted,
                                    unselectedTextColor = colors.textMuted
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.navigationBarsPadding()
                        ) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = colors.cardElevated,
                                contentColor = colors.textPrimary,
                                actionColor = colors.accentStart,
                                shape = RoundedCornerShape(14.dp)
                            )
                        }
                    },
                    bottomBar = {
                        if (showChromeNav && !useRail) {
                            CpanelBottomBar(
                                currentRoute = currentRoute,
                                onSelectTab = ::navigateTab
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .then(if (!isWebViewRoute) Modifier.statusBarsPadding() else Modifier)
                            .then(if (!showChromeNav && !isWebViewRoute) Modifier.navigationBarsPadding() else Modifier)
                            .then(if (!isWebViewRoute) Modifier.consumeWindowInsets(innerPadding).imePadding() else Modifier),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = CpanelRoutes.DASHBOARD,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (!isWebViewRoute) Modifier.widthIn(max = 920.dp) else Modifier),
                            enterTransition = {
                                fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 16 }
                            },
                            exitTransition = {
                                fadeOut(tween(180))
                            },
                            popEnterTransition = {
                                fadeIn(tween(220)) + slideInHorizontally(tween(220)) { -it / 16 }
                            },
                            popExitTransition = {
                                fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { it / 16 }
                            }
                        ) {
                            // 2. Dashboard
                            composable(CpanelRoutes.DASHBOARD) {
                                DashboardScreen(
                                    appsState = appsState,
                                    categoriesState = categoriesState,
                                    settings = settings,
                                    isOnline = isOnline,
                                    isRefreshing = isRefreshing,
                                    userDisplayName = userDisplayName,
                                    userAccountLabel = userAccountLabel,
                                    onRefresh = viewModel::refreshWorkspace,
                                    onOpenUrl = ::openInWebView,
                                    savedTabs = savedTabs,
                                    onResumeTab = ::resumeRecentTab,
                                    onRemoveSavedTab = viewModel::removeSavedTab,
                                    onClearSavedTabs = viewModel::clearSavedTabs,
                                    onOpenAppDetails = { appId -> navController.navigate(CpanelRoutes.appDetails(appId)) },
                                    onEditApp = { app -> navController.navigate(CpanelRoutes.editApp(app.id)) },
                                    onDeleteApp = { app -> viewModel.deleteApp(app) },
                                    onToggleQuickAccess = viewModel::toggleQuickAccess,
                                    onToggleLayout = viewModel::setLayoutMode,
                                    onNavigateApps = { navigateTab(CpanelRoutes.APPS) },
                                    onNavigateDomains = { navController.navigate(CpanelRoutes.DOMAINS) },
                                    onNavigateHosting = { navController.navigate(CpanelRoutes.HOSTING) },
                                    onNavigateAdmin = { navController.navigate(CpanelRoutes.ADMIN) },
                                    onNavigateCategories = { navController.navigate(CpanelRoutes.CATEGORIES) },
                                    onNavigateAddApp = { navController.navigate(CpanelRoutes.addApp()) },
                                    onNavigateSearch = { navController.navigate(CpanelRoutes.SEARCH) },
                                    onNavigateSettings = { navigateTab(CpanelRoutes.SETTINGS) },
                                    onSignOut = onSignOut
                                )
                            }

                            // 3. All Apps (with optional categoryId filter)
                            composable(
                                route = CpanelRoutes.APPS_WITH_CAT,
                                arguments = listOf(
                                    navArgument("categoryId") {
                                        type = NavType.StringType
                                        nullable = true
                                        defaultValue = null
                                    }
                                )
                            ) { entry ->
                                val catId = entry.arguments?.getString("categoryId")
                                AppsScreen(
                                    appsState = appsState,
                                    categories = categories,
                                    layoutMode = settings.resolvedLayout(),
                                    initialCategoryId = catId,
                                    onBack = if (catId != null) { { navController.popBackStack() } } else null,
                                    onToggleLayout = viewModel::setLayoutMode,
                                    onAddApp = { navController.navigate(CpanelRoutes.addApp(categoryId = catId)) },
                                    onOpenApp = { app -> openInWebView(app.name, app.url, app.id) },
                                    onOpenDetails = { app -> navController.navigate(CpanelRoutes.appDetails(app.id)) },
                                    onEditApp = { app -> navController.navigate(CpanelRoutes.editApp(app.id)) },
                                    onDeleteApp = { app -> viewModel.deleteApp(app) },
                                    onOpenGlobalSearch = { navController.navigate(CpanelRoutes.SEARCH) }
                                )
                            }

                            // 4. Add App
                            composable(
                                route = CpanelRoutes.ADD_APP,
                                arguments = listOf(
                                    navArgument("categoryId") { type = NavType.StringType; nullable = true; defaultValue = null },
                                    navArgument("prefillTitle") { type = NavType.StringType; nullable = true; defaultValue = null },
                                    navArgument("prefillUrl") { type = NavType.StringType; nullable = true; defaultValue = null }
                                )
                            ) { entry ->
                                val catId = entry.arguments?.getString("categoryId")
                                val prefillTitle = entry.arguments?.getString("prefillTitle")
                                val prefillUrl = entry.arguments?.getString("prefillUrl")
                                val draftSeed = remember(prefillTitle, prefillUrl, catId) {
                                    if (!prefillUrl.isNullOrBlank()) {
                                        ManagedApp(
                                            id = "",
                                            name = prefillTitle.orEmpty(),
                                            url = prefillUrl,
                                            categoryId = catId.orEmpty()
                                        )
                                    } else null
                                }
                                AddEditAppScreen(
                                    existingApp = draftSeed?.takeIf { it.id.isNotEmpty() },
                                    categories = categories,
                                    preselectedCategoryId = catId,
                                    isBusy = busyMessage != null,
                                    onImportPickedIcon = viewModel::importPickedIcon,
                                    onSave = { name, url, selectedCatId, customCat, customColor, iconUrl, localPath, iconKey, accentHex, desc, pinned, onErr ->
                                        viewModel.saveNewApp(
                                            name = name,
                                            rawUrl = url,
                                            selectedCategoryId = selectedCatId,
                                            customCategoryName = customCat,
                                            customCategoryColor = customColor,
                                            rawIconUrl = iconUrl,
                                            localIconPath = localPath,
                                            iconKey = iconKey,
                                            accentHex = accentHex,
                                            description = desc,
                                            pinnedQuickAccess = pinned,
                                            onSuccess = { navController.popBackStack() },
                                            onError = onErr
                                        )
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            // 5. Edit App
                            composable(
                                route = CpanelRoutes.EDIT_APP,
                                arguments = listOf(navArgument("appId") { type = NavType.StringType })
                            ) { entry ->
                                val appId = entry.arguments?.getString("appId").orEmpty()
                                val targetApp = apps.firstOrNull { it.id == appId }
                                AddEditAppScreen(
                                    existingApp = targetApp,
                                    categories = categories,
                                    isBusy = busyMessage != null,
                                    onImportPickedIcon = viewModel::importPickedIcon,
                                    onSave = { name, url, selectedCatId, customCat, customColor, iconUrl, localPath, iconKey, accentHex, desc, pinned, onErr ->
                                        if (targetApp != null) {
                                            viewModel.updateExistingApp(
                                                app = targetApp,
                                                name = name,
                                                rawUrl = url,
                                                selectedCategoryId = selectedCatId,
                                                customCategoryName = customCat,
                                                customCategoryColor = customColor,
                                                rawIconUrl = iconUrl,
                                                localIconPath = localPath,
                                                iconKey = iconKey,
                                                accentHex = accentHex,
                                                description = desc,
                                                pinnedQuickAccess = pinned,
                                                onSuccess = { navController.popBackStack() },
                                                onError = onErr
                                            )
                                        } else {
                                            onErr("App no longer exists.")
                                        }
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            // 6. App Details
                            composable(
                                route = CpanelRoutes.APP_DETAILS,
                                arguments = listOf(navArgument("appId") { type = NavType.StringType })
                            ) { entry ->
                                val appId = entry.arguments?.getString("appId").orEmpty()
                                val targetApp = apps.firstOrNull { it.id == appId }
                                AppDetailsScreen(
                                    app = targetApp,
                                    categories = categories,
                                    onBack = { navController.popBackStack() },
                                    onOpenApp = { app -> openInWebView(app.name, app.url, app.id) },
                                    onEditApp = { app -> navController.navigate(CpanelRoutes.editApp(app.id)) },
                                    onDeleteApp = { app ->
                                        viewModel.deleteApp(app) { navController.popBackStack() }
                                    },
                                    onChangeCategory = viewModel::changeAppCategory,
                                    onToggleQuickAccess = viewModel::toggleQuickAccess,
                                    onCopiedToast = viewModel::notify
                                )
                            }

                            // 7. Integrated In-App WebView Browser
                            composable(CpanelRoutes.WEBVIEW) {
                                val session = browserSession ?: BrowserLaunchRequest(
                                    title = "My Domain",
                                    url = settings.defaultHomeUrl
                                )
                                WebViewBrowserScreen(
                                    initialTitle = session.title,
                                    initialUrl = session.url,
                                    appId = session.appId,
                                    settings = settings,
                                    savedApps = apps,
                                    initialSavedTabs = savedTabs,
                                    focusTabId = session.focusTabId,
                                    openNewTabOnLaunch = session.openNewTab,
                                    onPersistTabs = viewModel::persistBrowserTabs,
                                    onClose = { navController.popBackStack() },
                                    onEditApp = { id -> navController.navigate(CpanelRoutes.editApp(id)) },
                                    onQuickSaveUrl = { title, url ->
                                        viewModel.saveNewApp(
                                            name = title.take(50).ifBlank { "Saved Website" },
                                            rawUrl = url,
                                            selectedCategoryId = categories.firstOrNull()?.id.orEmpty(),
                                            customCategoryName = "",
                                            customCategoryColor = "#10B981",
                                            rawIconUrl = "",
                                            localIconPath = null,
                                            iconKey = "globe",
                                            accentHex = "#FF5E0E",
                                            description = "Bookmarked from Cpanel in-app browser",
                                            pinnedQuickAccess = false,
                                            onSuccess = { },
                                            onError = viewModel::notify
                                        )
                                    },
                                    onNotify = viewModel::notify
                                )
                            }

                            // 8. Domain Manager
                            composable(CpanelRoutes.DOMAINS) {
                                DomainManagerScreen(
                                    apps = apps,
                                    categories = categories,
                                    mainDomainUrl = UserSettings.DEFAULT_MAIN_DOMAIN,
                                    isOnline = isOnline,
                                    onBack = { navController.popBackStack() },
                                    onOpenUrl = ::openInWebView,
                                    onOpenDetails = { app -> navController.navigate(CpanelRoutes.appDetails(app.id)) },
                                    onAddDomainApp = { catId -> navController.navigate(CpanelRoutes.addApp(categoryId = catId)) },
                                    onCopiedToast = viewModel::notify
                                )
                            }

                            // 9. Hosting Manager
                            composable(CpanelRoutes.HOSTING) {
                                HostingManagerScreen(
                                    apps = apps,
                                    categories = categories,
                                    mainDomainUrl = UserSettings.DEFAULT_MAIN_DOMAIN,
                                    isOnline = isOnline,
                                    onBack = { navController.popBackStack() },
                                    onOpenUrl = ::openInWebView,
                                    onOpenDetails = { app -> navController.navigate(CpanelRoutes.appDetails(app.id)) },
                                    onAddHostingApp = { catId -> navController.navigate(CpanelRoutes.addApp(categoryId = catId)) }
                                )
                            }

                            // 10. Admin Panel
                            composable(CpanelRoutes.ADMIN) {
                                AdminPanelScreen(
                                    apps = apps,
                                    categories = categories,
                                    onBack = { navController.popBackStack() },
                                    onAddApp = { navController.navigate(CpanelRoutes.addApp()) },
                                    onEditApp = { app -> navController.navigate(CpanelRoutes.editApp(app.id)) },
                                    onDeleteApp = { app -> viewModel.deleteApp(app) },
                                    onMoveApp = viewModel::moveApp,
                                    onToggleQuickAccess = viewModel::toggleQuickAccess,
                                    onOpenCategoriesManager = { navController.navigate(CpanelRoutes.CATEGORIES) },
                                    onRestoreStarters = viewModel::restoreStarterCatalog,
                                    onOpenUrl = ::openInWebView
                                )
                            }

                            // 11. Categories Manager
                            composable(CpanelRoutes.CATEGORIES) {
                                CategoriesScreen(
                                    categories = categories,
                                    apps = apps,
                                    onBack = { navController.popBackStack() },
                                    onSelectCategory = { cat -> navController.navigate(CpanelRoutes.apps(cat.id)) },
                                    onCreateCategory = { n, c, i -> viewModel.addCategory(n, c, i) },
                                    onUpdateCategory = { cat, n, c, i -> viewModel.editCategory(cat, n, c, i) },
                                    onDeleteCategory = viewModel::deleteCategory
                                )
                            }

                            // 12. Global Search
                            composable(CpanelRoutes.SEARCH) {
                                SearchScreen(
                                    apps = apps,
                                    categories = categories,
                                    onBack = { navController.popBackStack() },
                                    onOpenUrl = ::openInWebView,
                                    onOpenDetails = { app -> navController.navigate(CpanelRoutes.appDetails(app.id)) }
                                )
                            }

                            // 13. Settings
                            composable(CpanelRoutes.SETTINGS) {
                                SettingsScreen(
                                    settings = settings,
                                    userAccountLabel = userAccountLabel,
                                    onDarkModeChange = viewModel::setDarkMode,
                                    onAccentPresetChange = viewModel::setAccentPreset,
                                    onLayoutModeChange = viewModel::setLayoutMode,
                                    onDefaultHomeUrlChange = { url -> viewModel.setDefaultHomeUrl(url) },
                                    onJavascriptChange = viewModel::setJavascriptEnabled,
                                    onDomStorageChange = viewModel::setDomStorageEnabled,
                                    onDesktopModeChange = viewModel::setDesktopModeEnabled,
                                    onBlockPopupsChange = viewModel::setBlockPopupsEnabled,
                                    onAdBlockChange = viewModel::setAdBlockEnabled,
                                    onHttpsOnlyChange = viewModel::setHttpsOnlyEnabled,
                                    onSafeBrowsingChange = viewModel::setSafeBrowsingEnabled,
                                    onAutoReloadChange = viewModel::setAutoReloadEnabled,
                                    onFullScreenDefaultChange = viewModel::setFullScreenBrowserDefault,
                                    onClearCache = { viewModel.clearBrowserCache(context) },
                                    onExportBackup = viewModel::exportBackupToUri,
                                    onImportBackup = viewModel::importBackupFromUri,
                                    onOpenAbout = { navController.navigate(CpanelRoutes.ABOUT) },
                                    onOpenMainDomain = { openInWebView("My Domain", UserSettings.DEFAULT_MAIN_DOMAIN, null) },
                                    onNotificationEmailChange = { mail -> viewModel.setNotificationEmail(mail) },
                                    onSignOut = onSignOut
                                )
                            }

                            // 14. About Cpanel
                            composable(CpanelRoutes.ABOUT) {
                                AboutScreen(
                                    onBack = { navController.popBackStack() },
                                    onOpenMainDomain = { openInWebView("My Domain", UserSettings.DEFAULT_MAIN_DOMAIN, null) }
                                )
                            }

                            // More / Control Hub
                            composable(CpanelRoutes.MORE) {
                                MoreHubScreen(
                                    totalApps = apps.size,
                                    totalCategories = categories.size,
                                    onNavigateDomains = { navController.navigate(CpanelRoutes.DOMAINS) },
                                    onNavigateHosting = { navController.navigate(CpanelRoutes.HOSTING) },
                                    onNavigateAdmin = { navController.navigate(CpanelRoutes.ADMIN) },
                                    onNavigateCategories = { navController.navigate(CpanelRoutes.CATEGORIES) },
                                    onNavigateSearch = { navController.navigate(CpanelRoutes.SEARCH) },
                                    onNavigateAddApp = { navController.navigate(CpanelRoutes.addApp()) },
                                    onNavigateSettings = { navigateTab(CpanelRoutes.SETTINGS) },
                                    onNavigateAbout = { navController.navigate(CpanelRoutes.ABOUT) },
                                    onOpenMainDomain = { openInWebView("My Domain", UserSettings.DEFAULT_MAIN_DOMAIN, null) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CpanelBottomBar(
    currentRoute: String,
    onSelectTab: (String) -> Unit
) {
    val colors = LocalCpanelColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.navBarBg)
            .border(1.dp, colors.subtleBorder)
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            primaryTabs.forEach { tab ->
                val selected = currentRoute == tab.route ||
                    (tab.route == CpanelRoutes.APPS && currentRoute == CpanelRoutes.APPS_WITH_CAT)
                val shape = RoundedCornerShape(15.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 52.dp)
                        .clip(shape)
                        .background(
                            if (selected) colors.accentMid.copy(alpha = 0.16f) else Color.Transparent
                        )
                        .border(
                            width = if (selected) 1.dp else 0.dp,
                            color = if (selected) colors.accentMid.copy(alpha = 0.45f) else Color.Transparent,
                            shape = shape
                        )
                        .clickable { onSelectTab(tab.route) }
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                        .testTag(tab.tag),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.label,
                        tint = if (selected) colors.accentStart else colors.textSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) colors.accentStart else colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
