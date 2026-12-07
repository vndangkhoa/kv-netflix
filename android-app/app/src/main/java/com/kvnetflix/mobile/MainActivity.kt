package com.kvnetflix.mobile

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kvnetflix.mobile.data.api.ApiClient
import com.kvnetflix.mobile.data.model.UserProfile
import com.kvnetflix.mobile.data.repository.UserDataRepository
import com.kvnetflix.mobile.ui.adaptive.ChromePadding
import com.kvnetflix.mobile.ui.adaptive.LocalChromePadding
import com.kvnetflix.mobile.ui.adaptive.LocalWindowState
import com.kvnetflix.mobile.ui.adaptive.NavigationChromeMode
import com.kvnetflix.mobile.ui.adaptive.ProvideWidthClass
import com.kvnetflix.mobile.ui.components.AppleAdaptiveSidebar
import com.kvnetflix.mobile.ui.components.AppleTopOverlayBar
import com.kvnetflix.mobile.ui.components.FloatingBottomBarClearanceDp
import com.kvnetflix.mobile.ui.components.FloatingGlassBottomTabBar
import com.kvnetflix.mobile.ui.components.FloatingGlassTopTabBar
import com.kvnetflix.mobile.ui.components.FloatingTopBarClearanceDp
import com.kvnetflix.mobile.ui.components.KvNavigationRail
import com.kvnetflix.mobile.ui.components.LocalSidebarExpanded
import com.kvnetflix.mobile.ui.navigation.AppNavHost
import com.kvnetflix.mobile.ui.navigation.Routes
import com.kvnetflix.mobile.ui.theme.KvTheme
import com.kvnetflix.mobile.viewmodel.AccountViewModel
import com.kvnetflix.mobile.viewmodel.DetailViewModel
import com.kvnetflix.mobile.viewmodel.HomeViewModel
import com.kvnetflix.mobile.viewmodel.MyListViewModel
import com.kvnetflix.mobile.viewmodel.PairingViewModel
import com.kvnetflix.mobile.viewmodel.PlayerViewModel
import com.kvnetflix.mobile.viewmodel.SearchViewModel
import com.kvnetflix.mobile.viewmodel.UpdateViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var isInPipMode = false
    private var isInPipModeState by mutableStateOf(false)
    private var isInWatchMode = false
    private var navController: NavHostController? = null

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        navController?.handleDeepLink(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val userRepo = UserDataRepository(applicationContext)

        setContent {
            KvTheme(darkTheme = isSystemInDarkTheme()) {
                ProvideWidthClass {
                    val navController = rememberNavController()
                    this@MainActivity.navController = navController
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = navBackStackEntry?.destination?.route ?: Routes.HOME
                    val currentCategory = if (currentRoute.startsWith("home")) {
                        navBackStackEntry?.arguments?.getString("category")
                    } else {
                        null
                    }

                    val homeViewModel: HomeViewModel = viewModel()
                    val detailViewModel: DetailViewModel = viewModel()
                    val playerViewModel: PlayerViewModel = viewModel()
                    val searchViewModel: SearchViewModel = viewModel()
                    val myListViewModel: MyListViewModel = viewModel()
                    val accountViewModel: AccountViewModel = viewModel()
                    val pairingViewModel = remember { PairingViewModel(userRepo) }
                    val updateViewModel: UpdateViewModel = viewModel(
                        factory = object : ViewModelProvider.Factory {
                            @Suppress("UNCHECKED_CAST")
                            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                                UpdateViewModel(applicationContext) as T
                        }
                    )

                    val scope = rememberCoroutineScope()
                    var isAuthenticated by remember { mutableStateOf(false) }
                    var language by remember { mutableStateOf("vi") }
                    var userProfile by remember { mutableStateOf<UserProfile?>(null) }
                    var activeServerUrl by remember { mutableStateOf<String?>(null) }

                    LaunchedEffect(Unit) {
                        userRepo.authToken.collect { token ->
                            isAuthenticated = token != null
                            ApiClient.authToken = token
                            if (token != null) {
                                launch {
                                    ApiClient.baseUrl = userRepo.serverUrl.first()
                                    userRepo.syncWithRemote()
                                    myListViewModel.loadExplore()
                                }
                            }
                        }
                    }

                    LaunchedEffect(Unit) {
                        userRepo.userProfile.collect { profile ->
                            userProfile = profile
                        }
                    }

                    LaunchedEffect(Unit) {
                        userRepo.serverUrl.collect { url ->
                            ApiClient.baseUrl = url
                            activeServerUrl = url
                            homeViewModel.onServerUrlChanged(url)
                            myListViewModel.onServerUrlChanged(url)
                        }
                    }

                    LaunchedEffect(Unit) {
                        userRepo.language.collect { lang -> language = lang }
                    }

                    val isChromeHiddenRoute = currentRoute.contains("watch/") ||
                        currentRoute == Routes.LOGIN ||
                        currentRoute == Routes.REGISTER ||
                        currentRoute == Routes.DEVICE_PAIR ||
                        currentRoute == Routes.DEVICE_LOGIN ||
                        currentRoute == Routes.RESET_PASSWORD

                    LaunchedEffect(currentRoute) {
                        isInWatchMode = currentRoute.contains("watch/")
                    }

                    val selectedTabIndex = when {
                        currentRoute == Routes.SEARCH -> 4
                        currentRoute == Routes.MY_LIST -> 3
                        currentRoute == Routes.HOME -> 0
                        currentRoute.startsWith("home") -> when (currentCategory) {
                            "phim-le" -> 1
                            "phim-bo" -> 2
                            else -> 0
                        }
                        else -> -1
                    }

                    val homeUiState by homeViewModel.uiState.collectAsState()
                    val isSettingsActive = currentRoute == Routes.SETTINGS
                    val isHomeHeroRoute = currentRoute == Routes.HOME ||
                        (currentRoute.startsWith("home") && currentCategory == null)
                    val hasHeroMedia = isHomeHeroRoute &&
                        homeUiState.heroMovies.isNotEmpty() &&
                        homeUiState.error == null

                    val onTabSelected: (String) -> Unit = { tab ->
                        when (tab) {
                            "home" -> {
                                if (currentRoute != Routes.HOME) {
                                    navController.navigate(Routes.HOME) {
                                        popUpTo(Routes.HOME) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            }
                            "my-list" -> {
                                myListViewModel.loadExplore(forceRefresh = false)
                                if (currentRoute != Routes.MY_LIST) {
                                    navController.navigate(Routes.MY_LIST) {
                                        launchSingleTop = true
                                    }
                                }
                            }
                            "search" -> {
                                if (currentRoute != Routes.SEARCH) {
                                    navController.navigate(Routes.SEARCH) {
                                        launchSingleTop = true
                                    }
                                }
                            }
                            "settings" -> {
                                if (currentRoute != Routes.SETTINGS) {
                                    navController.navigate(Routes.SETTINGS) {
                                        launchSingleTop = true
                                    }
                                }
                            }
                            else -> {
                                if (currentCategory != tab) {
                                    navController.navigate(Routes.homeRoute(tab)) {
                                        launchSingleTop = true
                                    }
                                }
                            }
                        }
                    }

                    val onLanguageChange: (String) -> Unit = { newLang ->
                        language = newLang
                        scope.launch { userRepo.setLanguage(newLang) }
                    }

                    val onLanguageToggle: () -> Unit = {
                        onLanguageChange(if (language == "vi") "en" else "vi")
                    }

                    val onLogout: () -> Unit = {
                        scope.launch {
                            userRepo.clearAuthData()
                            ApiClient.authToken = null
                        }
                    }

                    val onAuthClick: () -> Unit = {
                        if (isAuthenticated) navController.navigate(Routes.MY_LIST)
                        else navController.navigate(Routes.LOGIN)
                    }

                    val windowState = LocalWindowState.current
                    val chromeMode = windowState.navigationChromeMode

                    var sidebarExpanded by rememberSaveable(chromeMode) {
                        mutableStateOf(chromeMode == NavigationChromeMode.CollapsibleSidebar)
                    }
                    var foldableDrawerOpen by rememberSaveable { mutableStateOf(false) }

                    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    val chromePadding = when {
                        isChromeHiddenRoute -> ChromePadding()
                        chromeMode == NavigationChromeMode.FloatingBottomTabBar -> ChromePadding(
                            top = statusBarTop,
                            bottom = FloatingBottomBarClearanceDp.dp
                        )
                        chromeMode == NavigationChromeMode.VerticalRail -> ChromePadding(
                            top = statusBarTop,
                            bottom = 16.dp
                        )
                        chromeMode == NavigationChromeMode.TopTabBarWithSidebarToggle -> ChromePadding(
                            top = statusBarTop + FloatingTopBarClearanceDp.dp,
                            bottom = 16.dp
                        )
                        chromeMode == NavigationChromeMode.CollapsibleSidebar -> ChromePadding(
                            top = statusBarTop + if (sidebarExpanded) 64.dp else FloatingTopBarClearanceDp.dp,
                            bottom = 16.dp
                        )
                        else -> ChromePadding()
                    }

                    CompositionLocalProvider(
                        LocalChromePadding provides chromePadding,
                        LocalSidebarExpanded provides sidebarExpanded
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(KvTheme.colors.bgPrimary)
                                .onPreviewKeyEvent { keyEvent ->
                                    if (keyEvent.type == KeyEventType.KeyDown && !isInWatchMode) {
                                        val mod = keyEvent.isCtrlPressed || keyEvent.isMetaPressed
                                        when {
                                            mod && keyEvent.key == Key.K -> {
                                                onTabSelected("search")
                                                true
                                            }
                                            mod && keyEvent.key == Key.Comma -> {
                                                onTabSelected("settings")
                                                true
                                            }
                                            else -> false
                                        }
                                    } else {
                                        false
                                    }
                                }
                        ) {
                            MainAdaptiveShell(
                                isChromeHiddenRoute = isChromeHiddenRoute,
                                isHomeHeroRoute = isHomeHeroRoute,
                                clearOverMedia = hasHeroMedia,
                                isSearchRoute = currentRoute == Routes.SEARCH,
                                isSettingsActive = isSettingsActive,
                                selectedTabIndex = selectedTabIndex,
                                currentCategory = currentCategory,
                                isAuthenticated = isAuthenticated,
                                userProfile = userProfile,
                                language = language,
                                sidebarExpanded = sidebarExpanded,
                                foldableDrawerOpen = foldableDrawerOpen,
                                onToggleSidebar = {
                                    if (chromeMode == NavigationChromeMode.CollapsibleSidebar) {
                                        sidebarExpanded = !sidebarExpanded
                                    } else {
                                        foldableDrawerOpen = !foldableDrawerOpen
                                    }
                                },
                                onCloseFoldableDrawer = { foldableDrawerOpen = false },
                                onTabSelected = { tab ->
                                    foldableDrawerOpen = false
                                    onTabSelected(tab)
                                },
                                onGenreSelected = { slug ->
                                    foldableDrawerOpen = false
                                    navController.navigate(Routes.homeRoute(slug))
                                },
                                onLanguageToggle = onLanguageToggle,
                                onSettingsClick = {
                                    foldableDrawerOpen = false
                                    onTabSelected("settings")
                                },
                                onAuthClick = {
                                    foldableDrawerOpen = false
                                    onAuthClick()
                                }
                            ) {
                                AppNavHost(
                                    navController = navController,
                                    userRepo = userRepo,
                                    serverUrl = activeServerUrl,
                                    homeViewModel = homeViewModel,
                                    detailViewModel = detailViewModel,
                                    playerViewModel = playerViewModel,
                                    searchViewModel = searchViewModel,
                                    myListViewModel = myListViewModel,
                                    pairingViewModel = pairingViewModel,
                                    accountViewModel = accountViewModel,
                                    updateViewModel = updateViewModel,
                                    language = language,
                                    isAuthenticated = isAuthenticated,
                                    userProfile = userProfile,
                                    isInPip = isInPipModeState,
                                    onLanguageChange = onLanguageChange,
                                    onLogout = onLogout,
                                    onEnterPip = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !isInPipMode) {
                                            val params = PictureInPictureParams.Builder()
                                                .setAspectRatio(Rational(16, 9))
                                                .build()
                                            enterPictureInPictureMode(params)
                                            isInPipMode = true
                                            isInPipModeState = true
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
        isInPipModeState = isInPictureInPictureMode
        if (!isInPictureInPictureMode) {
            enableEdgeToEdge()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isInWatchMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !isInPipMode) {
            try {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
                isInPipMode = true
                isInPipModeState = true
            } catch (_: Exception) {}
        }
    }
}

@Composable
private fun MainAdaptiveShell(
    isChromeHiddenRoute: Boolean,
    isHomeHeroRoute: Boolean,
    clearOverMedia: Boolean,
    isSearchRoute: Boolean,
    isSettingsActive: Boolean,
    selectedTabIndex: Int,
    currentCategory: String?,
    isAuthenticated: Boolean,
    userProfile: UserProfile?,
    language: String,
    sidebarExpanded: Boolean,
    foldableDrawerOpen: Boolean,
    onToggleSidebar: () -> Unit,
    onCloseFoldableDrawer: () -> Unit,
    onTabSelected: (String) -> Unit,
    onGenreSelected: (String) -> Unit,
    onLanguageToggle: () -> Unit,
    onSettingsClick: () -> Unit,
    onAuthClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val windowState = LocalWindowState.current
    val chromeMode = windowState.navigationChromeMode

    if (isChromeHiddenRoute) {
        Box(modifier = Modifier.fillMaxSize()) {
            content()
        }
        return
    }

    when (chromeMode) {
        NavigationChromeMode.CollapsibleSidebar -> {
            Row(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(visible = sidebarExpanded) {
                    AppleAdaptiveSidebar(
                        selectedTabIndex = selectedTabIndex,
                        currentCategory = currentCategory,
                        isAuthenticated = isAuthenticated,
                        userProfile = userProfile,
                        language = language,
                        onTabSelected = onTabSelected,
                        onGenreSelected = onGenreSelected,
                        onLanguageToggle = onLanguageToggle,
                        onSettingsClick = onSettingsClick,
                        onAuthClick = onAuthClick,
                        onCollapseSidebar = onToggleSidebar,
                        isSettingsActive = isSettingsActive
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    content()

                    if (!sidebarExpanded) {
                        FloatingGlassTopTabBar(
                            selectedTabIndex = selectedTabIndex,
                            onTabSelected = onTabSelected,
                            language = language,
                            showSidebarToggle = true,
                            onToggleSidebar = onToggleSidebar,
                            onSettingsClick = onSettingsClick,
                            onAuthClick = onAuthClick,
                            isAuthenticated = isAuthenticated,
                            onLanguageToggle = onLanguageToggle,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    } else {
                        AppleTopOverlayBar(
                            isAuthenticated = isAuthenticated,
                            language = language,
                            showSearchShortcut = !isSearchRoute,
                            onLanguageToggle = onLanguageToggle,
                            onSettingsClick = onSettingsClick,
                            onAuthClick = onAuthClick,
                            onSearchClick = { onTabSelected("search") },
                            clearOverMedia = clearOverMedia,
                            modifier = Modifier.align(Alignment.TopEnd)
                        )
                    }
                }
            }
        }

        NavigationChromeMode.TopTabBarWithSidebarToggle -> {
            Box(modifier = Modifier.fillMaxSize()) {
                content()

                FloatingGlassTopTabBar(
                    selectedTabIndex = selectedTabIndex,
                    onTabSelected = onTabSelected,
                    language = language,
                    showSidebarToggle = true,
                    onToggleSidebar = onToggleSidebar,
                    onSettingsClick = onSettingsClick,
                    onAuthClick = onAuthClick,
                    isAuthenticated = isAuthenticated,
                    onLanguageToggle = onLanguageToggle,
                    modifier = Modifier.align(Alignment.TopCenter)
                )

                AnimatedVisibility(
                    visible = foldableDrawerOpen,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onCloseFoldableDrawer
                            )
                    )
                }

                AnimatedVisibility(
                    visible = foldableDrawerOpen,
                    enter = slideInHorizontally { -it },
                    exit = slideOutHorizontally { -it },
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    AppleAdaptiveSidebar(
                        selectedTabIndex = selectedTabIndex,
                        currentCategory = currentCategory,
                        isAuthenticated = isAuthenticated,
                        userProfile = userProfile,
                        language = language,
                        onTabSelected = onTabSelected,
                        onGenreSelected = onGenreSelected,
                        onLanguageToggle = onLanguageToggle,
                        onSettingsClick = onSettingsClick,
                        onAuthClick = onAuthClick,
                        onCollapseSidebar = onCloseFoldableDrawer,
                        isSettingsActive = isSettingsActive
                    )
                }
            }
        }

        NavigationChromeMode.VerticalRail -> {
            Row(modifier = Modifier.fillMaxSize()) {
                KvNavigationRail(
                    selectedTabIndex = selectedTabIndex,
                    onTabSelected = onTabSelected,
                    language = language,
                    onSettingsClick = onSettingsClick
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    content()

                    if (isHomeHeroRoute) {
                        AppleTopOverlayBar(
                            isAuthenticated = isAuthenticated,
                            language = language,
                            showSearchShortcut = false,
                            onLanguageToggle = onLanguageToggle,
                            onSettingsClick = onSettingsClick,
                            onAuthClick = onAuthClick,
                            onSearchClick = { onTabSelected("search") },
                            clearOverMedia = clearOverMedia,
                            modifier = Modifier.align(Alignment.TopEnd)
                        )
                    }
                }
            }
        }

        NavigationChromeMode.FloatingBottomTabBar -> {
            Box(modifier = Modifier.fillMaxSize()) {
                content()

                if (isHomeHeroRoute) {
                    AppleTopOverlayBar(
                        isAuthenticated = isAuthenticated,
                        language = language,
                        showSearchShortcut = false,
                        onLanguageToggle = onLanguageToggle,
                        onSettingsClick = onSettingsClick,
                        onAuthClick = onAuthClick,
                        onSearchClick = { onTabSelected("search") },
                        clearOverMedia = clearOverMedia,
                        modifier = Modifier.align(Alignment.TopEnd)
                    )
                }

                FloatingGlassBottomTabBar(
                    selectedTabIndex = selectedTabIndex,
                    onTabSelected = onTabSelected,
                    language = language,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}
