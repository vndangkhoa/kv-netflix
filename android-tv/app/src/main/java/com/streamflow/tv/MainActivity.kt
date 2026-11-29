package com.streamflow.tv

import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.streamflow.tv.data.api.ApiClient
import com.streamflow.tv.data.repository.UserDataRepository
import com.streamflow.tv.ui.components.SideNavRail
import com.streamflow.tv.ui.screens.*
import com.streamflow.tv.ui.theme.StreamFlowTheme
import com.streamflow.tv.ui.theme.StreamFlowTvTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    var onPlayerKeyAction: ((KeyEvent) -> Boolean)? = null
    private var navController: NavController? = null

    fun registerNavController(controller: NavController) {
        navController = controller
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Log.d("MainActivity", "onCreate started - FLAG_KEEP_SCREEN_ON set")
        setContent {
            StreamFlowTvApp(mainActivity = this)
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        navController?.handleDeepLink(intent)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val currentRoute = navController?.currentDestination?.route
        if (currentRoute?.startsWith("player") == true) {
            val handled = onPlayerKeyAction?.invoke(event) ?: false
            if (handled) return true
        }
        return super.dispatchKeyEvent(event)
    }
}

@Composable
fun StreamFlowTvApp(mainActivity: MainActivity? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val userRepo = remember { UserDataRepository(context) }
    val navController = rememberNavController()

    LaunchedEffect(navController) {
        mainActivity?.registerNavController(navController)
    }

    var currentTheme by remember { mutableStateOf("netflix") }
    var selectedNavId by remember { mutableStateOf("home") }
    val focusManager = LocalFocusManager.current
    var isMainPanelFocused by remember { mutableStateOf(true) }

    // Load persisted settings on app launch
    LaunchedEffect(Unit) {
        try {
            val savedTheme = userRepo.theme.first()
            currentTheme = if (savedTheme.isNotBlank() && savedTheme != "default") savedTheme else "netflix"
            val serverUrl = userRepo.serverUrl.first()
            if (serverUrl.isNotBlank()) {
                ApiClient.baseUrl = serverUrl
            }
            val token = userRepo.authToken.first()
            if (!token.isNullOrBlank()) {
                ApiClient.authToken = token
                userRepo.syncWithRemote()
            }
            Log.d("StreamFlowTvApp", "Settings loaded: theme=$currentTheme, url=$serverUrl, hasToken=${!token.isNullOrBlank()}")
        } catch (e: Exception) {
            Log.e("StreamFlowTvApp", "Error loading settings", e)
        }
    }

    StreamFlowTvTheme(themeName = currentTheme) {
        val colors = StreamFlowTheme.colors

        CompositionLocalProvider(com.streamflow.tv.ui.navigation.LocalNavController provides navController) {
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route
            val currentCategory = navBackStackEntry?.arguments?.getString("category")
            val showSideNav = currentRoute != null && !currentRoute.startsWith("player")

            LaunchedEffect(currentRoute, currentCategory) {
                selectedNavId = when (currentRoute) {
                    "home/{category}" -> when (currentCategory) {
                        "phim-le" -> "movies"
                        "phim-bo" -> "series"
                        else -> "home"
                    }
                    "search" -> "search"
                    "mylist" -> "mylist"
                    "settings" -> "settings"
                    else -> "home"
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background)
            ) {
                // Main content stays at fixed offset so sidebar overlay never triggers focus reflow
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = if (showSideNav) 68.dp else 0.dp)
                        .onFocusChanged { focusState ->
                            if (focusState.hasFocus) {
                                isMainPanelFocused = true
                            }
                        }
                ) {
                    NavHost(
                            navController = navController,
                            startDestination = "home"
                        ) {
                            composable("home") {
                                HomeScreen(
                                    onMovieClick = { slug ->
                                        navController.navigate("detail/$slug")
                                    },
                                    userDataRepository = userRepo
                                )
                            }

                            composable(
                                "home/{category}",
                                arguments = listOf(navArgument("category") { type = NavType.StringType })
                            ) { entry ->
                                HomeScreen(
                                    onMovieClick = { slug -> navController.navigate("detail/$slug") },
                                    category = entry.arguments?.getString("category"),
                                    userDataRepository = userRepo
                                )
                            }

                            composable(
                                "detail/{slug}",
                                arguments = listOf(navArgument("slug") { type = NavType.StringType }),
                                deepLinks = listOf(androidx.navigation.navDeepLink { uriPattern = "streamflow://detail/{slug}" })
                            ) { entry ->
                                val slug = entry.arguments?.getString("slug") ?: return@composable
                                DetailScreen(
                                    slug = slug,
                                    onPlayClick = { s, ep, srv ->
                                        val encodedSrv = java.net.URLEncoder.encode(srv, "UTF-8")
                                        navController.navigate("player/$s/$ep?server=$encodedSrv")
                                    },
                                    onBack = { navController.popBackStack() },
                                    userDataRepository = userRepo
                                )
                            }

                            composable(
                                "player/{slug}/{episode}?server={server}",
                                arguments = listOf(
                                    navArgument("slug") { type = NavType.StringType },
                                    navArgument("episode") { type = NavType.IntType; defaultValue = 1 },
                                    navArgument("server") { type = NavType.StringType; nullable = true; defaultValue = null }
                                ),
                                deepLinks = listOf(androidx.navigation.navDeepLink { uriPattern = "streamflow://player/{slug}/{episode}" })
                            ) { entry ->
                                val slug = entry.arguments?.getString("slug")
                                val episode = entry.arguments?.getInt("episode") ?: 1
                                val server = entry.arguments?.getString("server")
                                Log.d("StreamFlowNav", "Navigating to player: slug=$slug, episode=$episode, server=$server")
                                if (slug == null) {
                                    return@composable
                                }
                                PlayerScreen(
                                    slug = slug,
                                    episode = episode,
                                    server = server,
                                    userDataRepository = userRepo,
                                    mainActivity = mainActivity
                                )
                            }

                            composable("search") {
                                SearchScreen(
                                    onMovieClick = { slug -> navController.navigate("detail/$slug") }
                                )
                            }

                            composable("mylist") {
                                MyListScreen(
                                    onMovieClick = { slug -> navController.navigate("detail/$slug") }
                                )
                            }

                            composable("settings") {
                                SettingsScreen(
                                    currentTheme = currentTheme,
                                    onThemeChange = { theme ->
                                        currentTheme = theme
                                        scope.launch { userRepo.setTheme(theme) }
                                    }
                                )
                            }

                            composable("pairing") {
                                PairingScreen(
                                    onSuccess = { navController.popBackStack() },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                    }
                }

                if (showSideNav) {
                    SideNavRail(
                        selectedId = selectedNavId,
                        forceCollapsed = isMainPanelFocused,
                        onRailFocusChange = { focused ->
                            if (focused) {
                                isMainPanelFocused = false
                            }
                        },
                        onNavigate = { item ->
                            selectedNavId = item.id
                            isMainPanelFocused = true
                            navController.navigate(item.route) {
                                popUpTo("home") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                            scope.launch {
                                delay(120)
                                try {
                                    focusManager.moveFocus(FocusDirection.Right)
                                } catch (_: Exception) {
                                }
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .zIndex(10f)
                    )
                }
            }
        }
    }
}
