package com.kvnetflix.mobile.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.kvnetflix.mobile.data.api.ApiClient
import com.kvnetflix.mobile.data.model.UserProfile
import com.kvnetflix.mobile.data.repository.UserDataRepository
import com.kvnetflix.mobile.ui.screens.DeviceLoginScreen
import com.kvnetflix.mobile.ui.screens.DevicePairScreen
import com.kvnetflix.mobile.ui.screens.HomeScreen
import com.kvnetflix.mobile.ui.screens.LoginScreen
import com.kvnetflix.mobile.ui.screens.MyListScreen
import com.kvnetflix.mobile.ui.screens.RegisterScreen
import com.kvnetflix.mobile.ui.screens.ResetPasswordScreen
import com.kvnetflix.mobile.ui.screens.SearchScreen
import com.kvnetflix.mobile.ui.screens.SettingsScreen
import com.kvnetflix.mobile.ui.screens.WatchScreen
import com.kvnetflix.mobile.viewmodel.AccountViewModel
import com.kvnetflix.mobile.viewmodel.DetailViewModel
import com.kvnetflix.mobile.viewmodel.HomeViewModel
import com.kvnetflix.mobile.viewmodel.MyListViewModel
import com.kvnetflix.mobile.viewmodel.PairingViewModel
import com.kvnetflix.mobile.viewmodel.PlayerViewModel
import com.kvnetflix.mobile.viewmodel.SearchViewModel
import com.kvnetflix.mobile.viewmodel.UpdateViewModel

object Routes {
    const val HOME = "home"
    const val MY_LIST = "my-list"
    const val SEARCH = "search"
    const val WATCH = "watch/{slug}/{episode}"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val SETTINGS = "settings"
    const val DEVICE_PAIR = "device-pair"
    const val DEVICE_LOGIN = "device-login"
    const val RESET_PASSWORD = "reset-password"

    fun watchRoute(slug: String, episode: Int = 1): String =
        "watch/$slug/$episode"

    fun homeRoute(category: String? = null): String =
        if (category != null) "home?category=$category" else "home"
}

@Composable
fun AppNavHost(
    navController: NavHostController,
    userRepo: UserDataRepository?,
    homeViewModel: HomeViewModel,
    detailViewModel: DetailViewModel,
    playerViewModel: PlayerViewModel,
    searchViewModel: SearchViewModel,
    myListViewModel: MyListViewModel,
    pairingViewModel: PairingViewModel,
    accountViewModel: AccountViewModel,
    updateViewModel: UpdateViewModel?,
    serverUrl: String? = ApiClient.baseUrl,
    language: String = "vi",
    isAuthenticated: Boolean = false,
    userProfile: UserProfile? = null,
    isInPip: Boolean = false,
    onLanguageChange: (String) -> Unit = {},
    onLogout: () -> Unit = {},
    onEnterPip: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val navigateToMovie: (String) -> Unit = { slug ->
        navController.navigate(Routes.watchRoute(slug))
    }
    val navigateToCategory: (String) -> Unit = { cat ->
        navController.navigate(Routes.homeRoute(cat))
    }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = modifier
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                viewModel = homeViewModel,
                userRepo = userRepo,
                category = null,
                onMovieClick = navigateToMovie,
                onCategoryClick = navigateToCategory,
                serverUrl = serverUrl,
                language = language,
                isAuthenticated = isAuthenticated,
                onLanguageToggle = {
                    onLanguageChange(if (language == "vi") "en" else "vi")
                },
                onSettingsClick = { navController.navigate(Routes.SETTINGS) },
                onAuthClick = {
                    if (isAuthenticated) navController.navigate(Routes.MY_LIST)
                    else navController.navigate(Routes.LOGIN)
                }
            )
        }

        composable(
            route = "home?category={category}",
            arguments = listOf(
                navArgument("category") {
                    type = NavType.StringType
                    nullable = true
                }
            )
        ) { backStackEntry ->
            val category = backStackEntry.arguments?.getString("category")
            HomeScreen(
                viewModel = homeViewModel,
                userRepo = userRepo,
                category = category,
                onMovieClick = navigateToMovie,
                onCategoryClick = navigateToCategory,
                serverUrl = serverUrl,
                language = language,
                isAuthenticated = isAuthenticated,
                onLanguageToggle = {
                    onLanguageChange(if (language == "vi") "en" else "vi")
                },
                onSettingsClick = { navController.navigate(Routes.SETTINGS) },
                onAuthClick = {
                    if (isAuthenticated) navController.navigate(Routes.MY_LIST)
                    else navController.navigate(Routes.LOGIN)
                }
            )
        }

        composable(Routes.SEARCH) {
            SearchScreen(
                viewModel = searchViewModel,
                homeViewModel = homeViewModel,
                language = language,
                isAuthenticated = isAuthenticated,
                onMovieClick = navigateToMovie,
                onGenreClick = navigateToCategory,
                onLanguageToggle = {
                    onLanguageChange(if (language == "vi") "en" else "vi")
                },
                onSettingsClick = { navController.navigate(Routes.SETTINGS) },
                onAuthClick = {
                    if (isAuthenticated) navController.navigate(Routes.MY_LIST)
                    else navController.navigate(Routes.LOGIN)
                }
            )
        }

        composable(
            route = Routes.WATCH,
            arguments = listOf(
                navArgument("slug") { type = NavType.StringType },
                navArgument("episode") {
                    type = NavType.IntType
                    defaultValue = 1
                }
            ),
            deepLinks = listOf(
                navDeepLink { uriPattern = "streamflow://watch/{slug}/{episode}" },
                navDeepLink { uriPattern = "kvnetflix://watch/{slug}/{episode}" }
            )
        ) { backStackEntry ->
            val slug = backStackEntry.arguments?.getString("slug") ?: ""
            val episode = backStackEntry.arguments?.getInt("episode") ?: 1
            WatchScreen(
                viewModel = playerViewModel,
                slug = slug,
                episode = episode,
                userRepo = userRepo,
                language = language,
                isInPip = isInPip,
                onBack = { navController.popBackStack() },
                onMovieClick = navigateToMovie,
                onCategoryClick = navigateToCategory,
                onEnterPip = onEnterPip
            )
        }

        composable(Routes.MY_LIST) {
            MyListScreen(
                viewModel = myListViewModel,
                onMovieClick = navigateToMovie,
                onLoginClick = { navController.navigate(Routes.LOGIN) },
                onBrowseMoviesClick = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = true }
                    }
                },
                isAuthenticated = isAuthenticated,
                userProfile = userProfile,
                language = language,
                onLanguageToggle = {
                    onLanguageChange(if (language == "vi") "en" else "vi")
                },
                onSettingsClick = { navController.navigate(Routes.SETTINGS) },
                onAuthClick = {
                    if (!isAuthenticated) navController.navigate(Routes.LOGIN)
                },
                onLogout = {
                    onLogout()
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = true }
                    }
                },
                accountViewModel = accountViewModel
            )
        }

        composable(Routes.LOGIN) {
            LoginScreen(
                userRepo = userRepo,
                language = language,
                onDismiss = { navController.popBackStack() },
                onRegister = {
                    navController.navigate(Routes.REGISTER) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                },
                onForgotPassword = { navController.navigate(Routes.RESET_PASSWORD) },
                onDeviceLogin = { navController.navigate(Routes.DEVICE_LOGIN) },
                onLoginSuccess = {
                    navController.popBackStack(Routes.HOME, false)
                    navController.navigate(Routes.MY_LIST)
                }
            )
        }

        composable(Routes.REGISTER) {
            RegisterScreen(
                userRepo = userRepo,
                language = language,
                onDismiss = { navController.popBackStack() },
                onLogin = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.REGISTER) { inclusive = true }
                    }
                },
                onRegisterSuccess = { navController.popBackStack(Routes.HOME, false) }
            )
        }

        composable(Routes.DEVICE_PAIR) {
            DevicePairScreen(
                accountViewModel = accountViewModel,
                isAuthenticated = isAuthenticated,
                language = language,
                onBack = { navController.popBackStack() },
                onLogin = { navController.navigate(Routes.LOGIN) }
            )
        }

        composable(Routes.DEVICE_LOGIN) {
            DeviceLoginScreen(
                pairingViewModel = pairingViewModel,
                language = language,
                onBack = { navController.popBackStack() },
                onSuccess = {
                    navController.popBackStack(Routes.HOME, false)
                    navController.navigate(Routes.MY_LIST)
                }
            )
        }

        composable(Routes.RESET_PASSWORD) {
            ResetPasswordScreen(
                language = language,
                onBack = { navController.popBackStack() },
                onResetSuccess = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                userRepo = userRepo,
                updateViewModel = updateViewModel,
                searchViewModel = searchViewModel,
                isAuthenticated = isAuthenticated,
                userProfile = userProfile,
                language = language,
                onLanguageChange = onLanguageChange,
                onBack = { navController.popBackStack() },
                onLogin = { navController.navigate(Routes.LOGIN) },
                onLogout = onLogout,
                onDevicePair = { navController.navigate(Routes.DEVICE_PAIR) }
            )
        }
    }
}
