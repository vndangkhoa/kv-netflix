package com.kvnetflix.mobile.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPicture
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kvnetflix.mobile.data.model.Category
import com.kvnetflix.mobile.data.model.Device
import com.kvnetflix.mobile.data.model.Episode
import com.kvnetflix.mobile.data.model.Movie
import com.kvnetflix.mobile.data.model.MovieDetail
import com.kvnetflix.mobile.data.model.UserProfile
import com.kvnetflix.mobile.data.model.VideoSource
import com.kvnetflix.mobile.ui.adaptive.ChromePadding
import com.kvnetflix.mobile.ui.adaptive.LocalChromePadding
import com.kvnetflix.mobile.ui.adaptive.LocalWidthClass
import com.kvnetflix.mobile.ui.adaptive.LocalWindowState
import com.kvnetflix.mobile.ui.adaptive.NavigationChromeMode
import com.kvnetflix.mobile.ui.adaptive.computeWindowState
import com.kvnetflix.mobile.ui.components.AppleAdaptiveSidebar
import com.kvnetflix.mobile.ui.components.AppleGlassIconButton
import com.kvnetflix.mobile.ui.components.AppleTopOverlayBar
import com.kvnetflix.mobile.ui.components.FloatingBottomBarClearanceDp
import com.kvnetflix.mobile.ui.components.FloatingGlassBottomTabBar
import com.kvnetflix.mobile.ui.components.FloatingGlassTopTabBar
import com.kvnetflix.mobile.ui.components.FloatingTopBarClearanceDp
import com.kvnetflix.mobile.ui.components.LocalSidebarExpanded
import com.kvnetflix.mobile.ui.screens.CategoryPageContent
import com.kvnetflix.mobile.ui.screens.HomePageContent
import com.kvnetflix.mobile.ui.screens.HomeScreenContent
import com.kvnetflix.mobile.ui.screens.KvTabletopVideoControlsBody
import com.kvnetflix.mobile.ui.screens.LoginScreenContent
import com.kvnetflix.mobile.ui.screens.MyListScreenContent
import com.kvnetflix.mobile.ui.screens.RegisterScreenContent
import com.kvnetflix.mobile.ui.screens.SearchScreenContent
import com.kvnetflix.mobile.ui.screens.SettingsScreenContent
import com.kvnetflix.mobile.ui.screens.WatchEpisodesSection
import com.kvnetflix.mobile.ui.screens.WatchGenresSection
import com.kvnetflix.mobile.ui.screens.WatchLayoutContainer
import com.kvnetflix.mobile.ui.screens.WatchMovieInfoCard
import com.kvnetflix.mobile.ui.theme.KvTheme
import com.kvnetflix.mobile.viewmodel.AccountUiState
import com.kvnetflix.mobile.viewmodel.HomeUiState
import com.kvnetflix.mobile.viewmodel.MyListUiState
import com.kvnetflix.mobile.viewmodel.PlayerUiState
import com.kvnetflix.mobile.viewmodel.SearchUiState
import com.kvnetflix.mobile.viewmodel.UpdateUiState

private val sampleMovies = listOf(
    Movie(
        id = "1",
        title = "Dune: Part Two",
        originalTitle = "Dune: Part Two",
        slug = "dune-part-two",
        year = 2024,
        quality = "4K HDR",
        category = "Sci-Fi",
        description = "Paul Atreides unites with Chani and the Fremen while seeking revenge against the conspirators who destroyed his family."
    ),
    Movie(
        id = "2",
        title = "Oppenheimer",
        slug = "oppenheimer",
        year = 2023,
        quality = "FHD",
        category = "Drama"
    ),
    Movie(
        id = "3",
        title = "Spider-Man: Across the Spider-Verse",
        slug = "spider-man-across-the-spider-verse",
        year = 2023,
        quality = "4K",
        category = "Animation"
    ),
    Movie(
        id = "4",
        title = "Past Lives",
        slug = "past-lives",
        year = 2023,
        quality = "HD",
        category = "Romance"
    ),
    Movie(
        id = "5",
        title = "The Bear",
        slug = "the-bear",
        year = 2024,
        quality = "FHD",
        category = "Series",
        currentEpisode = 4,
        progress = 0.62f
    ),
    Movie(
        id = "6",
        title = "Shogun",
        slug = "shogun",
        year = 2024,
        quality = "4K",
        category = "Series",
        currentEpisode = 7,
        progress = 0.35f
    )
)

private val sampleGenres = listOf(
    Category("Hành Động", "hanh-dong"),
    Category("Tình Cảm", "tinh-cam"),
    Category("Viễn Tưởng", "vien-tuong"),
    Category("Hoạt Hình", "hoat-hinh"),
    Category("Tâm Lý", "tam-ly"),
    Category("Kinh Dị", "kinh-di")
)

private val sampleUser = UserProfile(id = 1, name = "Khoa Vo", email = "khoa@streamflow.local")

private val sampleHomeUiState = HomeUiState(
    heroMovies = sampleMovies.take(3),
    watchedMovies = sampleMovies.filter { it.progress != null },
    myListMovies = sampleMovies.take(4),
    categoryMovies = mapOf(
        "Phim Lẻ" to sampleMovies,
        "Phim Bộ" to sampleMovies.reversed()
    ),
    allCategoryMovies = sampleMovies + sampleMovies.mapIndexed { i, m -> m.copy(slug = "${m.slug}-$i") },
    isLoading = false,
    genres = sampleGenres
)

@Composable
private fun PreviewAdaptiveShell(
    widthDp: Int,
    heightDp: Int,
    darkTheme: Boolean = true,
    selectedTabIndex: Int = 0,
    isHomeHero: Boolean = false,
    isSearchRoute: Boolean = false,
    isSettingsActive: Boolean = false,
    isHalfOpened: Boolean = false,
    isHorizontalHinge: Boolean = false,
    hingeTopDp: Float = 0f,
    hingeStartDp: Float = 0f,
    showChrome: Boolean = true,
    content: @Composable () -> Unit
) {
    val state = computeWindowState(
        widthDp = widthDp,
        heightDp = heightDp,
        isHalfOpened = isHalfOpened,
        isHorizontalHinge = isHorizontalHinge,
        hingeTopDp = hingeTopDp,
        hingeHeightDp = if (isHorizontalHinge) 12f else 0f,
        hingeStartDp = hingeStartDp,
        hingeWidthDp = if (!isHorizontalHinge && isHalfOpened) 8f else 0f
    )
    val sidebarExpanded = state.navigationChromeMode == NavigationChromeMode.CollapsibleSidebar
    val chromePadding = when {
        !showChrome -> ChromePadding()
        state.navigationChromeMode == NavigationChromeMode.FloatingBottomTabBar ->
            ChromePadding(top = 12.dp, bottom = FloatingBottomBarClearanceDp.dp)
        state.navigationChromeMode == NavigationChromeMode.TopTabBarWithSidebarToggle ->
            ChromePadding(top = FloatingTopBarClearanceDp.dp, bottom = 16.dp)
        state.navigationChromeMode == NavigationChromeMode.CollapsibleSidebar ->
            ChromePadding(top = 68.dp, bottom = 16.dp)
        else -> ChromePadding(top = 12.dp, bottom = 16.dp)
    }

    KvTheme(darkTheme = darkTheme) {
        CompositionLocalProvider(
            LocalWindowState provides state,
            LocalWidthClass provides state.widthClass,
            LocalChromePadding provides chromePadding,
            LocalSidebarExpanded provides sidebarExpanded
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(KvTheme.colors.bgPrimary)
            ) {
                if (!showChrome) {
                    content()
                } else if (state.navigationChromeMode == NavigationChromeMode.CollapsibleSidebar) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        AppleAdaptiveSidebar(
                            selectedTabIndex = selectedTabIndex,
                            currentCategory = null,
                            isAuthenticated = true,
                            userProfile = sampleUser,
                            language = "en",
                            onTabSelected = {},
                            onGenreSelected = {},
                            onLanguageToggle = {},
                            onSettingsClick = {},
                            onAuthClick = {},
                            onCollapseSidebar = {},
                            isSettingsActive = isSettingsActive
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            content()
                            AppleTopOverlayBar(
                                isAuthenticated = true,
                                language = "en",
                                showSearchShortcut = !isSearchRoute,
                                onLanguageToggle = {},
                                onSettingsClick = {},
                                onAuthClick = {},
                                onSearchClick = {},
                                clearOverMedia = isHomeHero,
                                modifier = Modifier.align(Alignment.TopEnd)
                            )
                        }
                    }
                } else if (state.navigationChromeMode == NavigationChromeMode.TopTabBarWithSidebarToggle) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        content()
                        FloatingGlassTopTabBar(
                            selectedTabIndex = selectedTabIndex,
                            onTabSelected = {},
                            language = "en",
                            showSidebarToggle = true,
                            onToggleSidebar = {},
                            onSettingsClick = {},
                            onAuthClick = {},
                            isAuthenticated = true,
                            onLanguageToggle = {},
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        content()
                        if (isHomeHero) {
                            AppleTopOverlayBar(
                                isAuthenticated = true,
                                language = "en",
                                showSearchShortcut = false,
                                onLanguageToggle = {},
                                onSettingsClick = {},
                                onAuthClick = {},
                                onSearchClick = {},
                                clearOverMedia = true,
                                modifier = Modifier.align(Alignment.TopEnd)
                            )
                        }
                        FloatingGlassBottomTabBar(
                            selectedTabIndex = selectedTabIndex,
                            onTabSelected = {},
                            language = "en",
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "Home Mobile Dark", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun HomeMobilePreview() {
    PreviewAdaptiveShell(widthDp = 390, heightDp = 844, darkTheme = true, selectedTabIndex = 0, isHomeHero = true) {
        HomePageContent(
            uiState = sampleHomeUiState,
            language = "en",
            onMovieClick = {},
            onCategoryClick = {},
            onToggleMyList = {}
        )
    }
}

@Preview(name = "Home Mobile Light", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun HomeMobileLightPreview() {
    PreviewAdaptiveShell(widthDp = 390, heightDp = 844, darkTheme = false, selectedTabIndex = 0, isHomeHero = true) {
        HomePageContent(
            uiState = sampleHomeUiState,
            language = "en",
            onMovieClick = {},
            onCategoryClick = {},
            onToggleMyList = {}
        )
    }
}

@Preview(name = "Home Skeleton Light", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun HomeSkeletonLightPreview() {
    PreviewAdaptiveShell(widthDp = 390, heightDp = 844, darkTheme = false, selectedTabIndex = 0, isHomeHero = false) {
        HomeScreenContent(
            uiState = HomeUiState(isLoading = true),
            category = null,
            language = "en",
            isAuthenticated = false,
            onMovieClick = {},
            onCategoryClick = {},
            onToggleMyList = {},
            onSortChange = {},
            onRetry = {}
        )
    }
}

@Preview(name = "Home Skeleton Dark", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun HomeSkeletonDarkPreview() {
    PreviewAdaptiveShell(widthDp = 390, heightDp = 844, darkTheme = true, selectedTabIndex = 0, isHomeHero = false) {
        HomeScreenContent(
            uiState = HomeUiState(isLoading = true),
            category = null,
            language = "en",
            isAuthenticated = false,
            onMovieClick = {},
            onCategoryClick = {},
            onToggleMyList = {},
            onSortChange = {},
            onRetry = {}
        )
    }
}

@Preview(name = "Category Skeleton Light", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun CategorySkeletonLightPreview() {
    PreviewAdaptiveShell(widthDp = 390, heightDp = 844, darkTheme = false, selectedTabIndex = 1, isHomeHero = false) {
        HomeScreenContent(
            uiState = HomeUiState(isLoading = true),
            category = "phim-le",
            language = "en",
            isAuthenticated = false,
            onMovieClick = {},
            onCategoryClick = {},
            onToggleMyList = {},
            onSortChange = {},
            onRetry = {}
        )
    }
}

@Preview(name = "Home Foldable Portrait", widthDp = 736, heightDp = 883, showBackground = true)
@Composable
fun HomeFoldablePortraitPreview() {
    PreviewAdaptiveShell(widthDp = 736, heightDp = 883, darkTheme = true, selectedTabIndex = 0, isHomeHero = true) {
        HomePageContent(
            uiState = sampleHomeUiState,
            language = "en",
            onMovieClick = {},
            onCategoryClick = {},
            onToggleMyList = {}
        )
    }
}

@Preview(name = "Home Tablet", widthDp = 1138, heightDp = 711, showBackground = true)
@Composable
fun HomeTabletPreview() {
    PreviewAdaptiveShell(widthDp = 1138, heightDp = 711, darkTheme = true, selectedTabIndex = 0, isHomeHero = true) {
        HomePageContent(
            uiState = sampleHomeUiState,
            language = "en",
            onMovieClick = {},
            onCategoryClick = {},
            onToggleMyList = {}
        )
    }
}

@Preview(name = "Home Desktop", widthDp = 1440, heightDp = 900, showBackground = true)
@Composable
fun HomeDesktopPreview() {
    PreviewAdaptiveShell(widthDp = 1440, heightDp = 900, darkTheme = true, selectedTabIndex = 0, isHomeHero = true) {
        HomePageContent(
            uiState = sampleHomeUiState,
            language = "en",
            onMovieClick = {},
            onCategoryClick = {},
            onToggleMyList = {}
        )
    }
}

@Preview(name = "Movies Tab Mobile", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun MoviesTabMobilePreview() {
    PreviewAdaptiveShell(widthDp = 390, heightDp = 844, darkTheme = true, selectedTabIndex = 1) {
        CategoryPageContent(
            uiState = sampleHomeUiState,
            category = "phim-le",
            language = "en",
            isAuthenticated = true,
            onMovieClick = {},
            onSortChange = {}
        )
    }
}

@Preview(name = "Movies Tab Narrow VI", widthDp = 340, heightDp = 800, showBackground = true)
@Composable
fun MoviesTabNarrowViPreview() {
    PreviewAdaptiveShell(widthDp = 340, heightDp = 800, darkTheme = true, selectedTabIndex = 1) {
        CategoryPageContent(
            uiState = sampleHomeUiState,
            category = "phim-le",
            language = "vi",
            isAuthenticated = true,
            onMovieClick = {},
            onSortChange = {}
        )
    }
}

@Preview(name = "Series Tab Tablet", widthDp = 1138, heightDp = 711, showBackground = true)
@Composable
fun SeriesTabTabletPreview() {
    PreviewAdaptiveShell(widthDp = 1138, heightDp = 711, darkTheme = true, selectedTabIndex = 2) {
        CategoryPageContent(
            uiState = sampleHomeUiState,
            category = "phim-bo",
            language = "en",
            isAuthenticated = true,
            onMovieClick = {},
            onSortChange = {}
        )
    }
}

@Preview(name = "Search Mobile", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun SearchMobilePreview() {
    PreviewAdaptiveShell(widthDp = 390, heightDp = 844, darkTheme = true, selectedTabIndex = 4, isSearchRoute = true) {
        SearchScreenContent(
            uiState = SearchUiState(),
            genres = sampleGenres,
            language = "en",
            isAuthenticated = true,
            onQueryChanged = {},
            onSearch = {},
            onClear = {},
            onMovieClick = {},
            onGenreClick = {}
        )
    }
}

@Preview(name = "Search Desktop", widthDp = 1440, heightDp = 900, showBackground = true)
@Composable
fun SearchDesktopPreview() {
    PreviewAdaptiveShell(widthDp = 1440, heightDp = 900, darkTheme = true, selectedTabIndex = 4, isSearchRoute = true) {
        SearchScreenContent(
            uiState = SearchUiState(query = "Dune", results = sampleMovies, hasSearched = true),
            genres = sampleGenres,
            language = "en",
            isAuthenticated = true,
            onQueryChanged = {},
            onSearch = {},
            onClear = {},
            onMovieClick = {},
            onGenreClick = {}
        )
    }
}

@Preview(name = "Library Mobile", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun LibraryMobilePreview() {
    PreviewAdaptiveShell(widthDp = 390, heightDp = 844, darkTheme = true, selectedTabIndex = 3) {
        MyListScreenContent(
            uiState = MyListUiState(
                savedMovies = sampleMovies,
                watchHistory = sampleMovies.filter { it.progress != null },
                exploreMovies = sampleMovies
            ),
            accountState = AccountUiState(
                devices = listOf(Device(1, "Pixel 9 Pro XL", true, "2026-11-20"))
            ),
            isAuthenticated = true,
            userProfile = sampleUser,
            language = "en",
            onMovieClick = {},
            onLoginClick = {},
            onBrowseMoviesClick = {},
            onLogout = {},
            onChangePassword = { _, _ -> },
            onGenerateRecoveryKey = {},
            onClearRecoveryKey = {},
            onGenerateLinkCode = {},
            onClearLinkCode = {},
            onRemoveDevice = {},
            initialTab = 0
        )
    }
}

@Preview(name = "Library Account Tablet", widthDp = 1138, heightDp = 711, showBackground = true)
@Composable
fun LibraryAccountTabletPreview() {
    PreviewAdaptiveShell(widthDp = 1138, heightDp = 711, darkTheme = true, selectedTabIndex = 3) {
        MyListScreenContent(
            uiState = MyListUiState(savedMovies = sampleMovies),
            accountState = AccountUiState(
                devices = listOf(
                    Device(1, "Living Room TV", true, "2026-10-14"),
                    Device(2, "Galaxy Z Fold6", true, "2026-11-28")
                )
            ),
            isAuthenticated = true,
            userProfile = sampleUser,
            language = "en",
            onMovieClick = {},
            onLoginClick = {},
            onBrowseMoviesClick = {},
            onLogout = {},
            onChangePassword = { _, _ -> },
            onGenerateRecoveryKey = {},
            onClearRecoveryKey = {},
            onGenerateLinkCode = {},
            onClearLinkCode = {},
            onRemoveDevice = {},
            initialTab = 3
        )
    }
}

@Preview(name = "Settings Mobile", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun SettingsMobilePreview() {
    PreviewAdaptiveShell(widthDp = 390, heightDp = 844, darkTheme = true, selectedTabIndex = -1, isSettingsActive = true) {
        SettingsScreenContent(
            serverUrl = "https://nf.khoavo.myds.me",
            onServerUrlChange = {},
            onSaveServerUrl = {},
            serverSavedFeedback = false,
            updateState = UpdateUiState.UpToDate,
            onCheckUpdate = {},
            onDownloadUpdate = {},
            isAuthenticated = true,
            userProfile = sampleUser,
            language = "en",
            onLanguageChange = {},
            onBack = {},
            onLogin = {},
            onLogout = {},
            onDevicePair = {},
            onClearCache = {},
            cacheClearedFeedback = false
        )
    }
}

@Preview(name = "Settings Desktop Light", widthDp = 1440, heightDp = 900, showBackground = true)
@Composable
fun SettingsDesktopPreview() {
    PreviewAdaptiveShell(widthDp = 1440, heightDp = 900, darkTheme = false, selectedTabIndex = -1, isSettingsActive = true) {
        SettingsScreenContent(
            serverUrl = "https://nf.khoavo.myds.me",
            onServerUrlChange = {},
            onSaveServerUrl = {},
            serverSavedFeedback = true,
            updateState = UpdateUiState.Idle,
            onCheckUpdate = {},
            onDownloadUpdate = {},
            isAuthenticated = true,
            userProfile = sampleUser,
            language = "vi",
            onLanguageChange = {},
            onBack = {},
            onLogin = {},
            onLogout = {},
            onDevicePair = {},
            onClearCache = {},
            cacheClearedFeedback = false
        )
    }
}

@Composable
private fun PreviewWatchSurface(modifier: Modifier, hideControls: Boolean) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(listOf(Color(0xFF1F2937), Color(0xFF09090B)))
        )
    ) {
        Text(
            text = "16:9 Cinema Stage",
            color = Color.White.copy(alpha = 0.45f),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.align(Alignment.Center)
        )
        if (!hideControls) {
            AppleGlassIconButton(
                onClick = {},
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                clearVariant = true,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            ) {
                AppleGlassIconButton(
                    onClick = {},
                    icon = Icons.Rounded.PictureInPicture,
                    contentDescription = "PiP",
                    clearVariant = true
                )
                AppleGlassIconButton(
                    onClick = {},
                    icon = Icons.Rounded.Fullscreen,
                    contentDescription = "Fullscreen",
                    clearVariant = true,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            AppleGlassIconButton(
                onClick = {},
                icon = Icons.Rounded.Pause,
                contentDescription = "Pause",
                clearVariant = true,
                size = 56.dp,
                iconSize = 28.dp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

private val sampleMovieDetail = MovieDetail(
    id = "1",
    title = "Dune: Part Two",
    originalTitle = "Dune: Part Two",
    slug = "dune-part-two",
    year = 2024,
    quality = "4K HDR",
    country = "USA",
    description = "Paul Atreides unites with Chani and the Fremen while seeking revenge against the conspirators who destroyed his family.",
    episodes = (1..12).map { Episode(number = it, title = "$it", serverName = "Vietsub") } +
        (1..12).map { Episode(number = it, title = "$it", serverName = "Lồng Tiếng") }
)

private val samplePlayerUiState = PlayerUiState(
    movie = sampleMovieDetail,
    source = VideoSource(streamUrl = "https://example.com/stream.m3u8"),
    currentEpisode = 3,
    selectedServer = "Vietsub",
    servers = listOf("Vietsub", "Lồng Tiếng"),
    isLoading = false,
    isSaved = true,
    recommendations = sampleMovies,
    genres = sampleGenres
)

@Preview(name = "Watch Phone", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun WatchPhonePreview() {
    PreviewAdaptiveShell(widthDp = 390, heightDp = 844, darkTheme = true, showChrome = false) {
        WatchLayoutContainer(
            movie = sampleMovieDetail,
            uiState = samplePlayerUiState,
            language = "en",
            isFullscreen = false,
            isInPip = false,
            theaterMode = false,
            dismissedTabletop = false,
            shouldUseEmbed = false,
            onShowTabletopControls = {},
            onMovieClick = {},
            playerContent = { mod, hide -> PreviewWatchSurface(mod, hide) },
            tabletopControlsContent = {},
            movieInfoBlock = { mod ->
                WatchMovieInfoCard(movie = sampleMovieDetail, isSaved = true, language = "en", onToggleSave = {}, modifier = mod)
            },
            episodesBlock = { hPad ->
                WatchEpisodesSection(movie = sampleMovieDetail, uiState = samplePlayerUiState, language = "en", onEpisodeClick = {}, onServerChange = {}, horizontalPadding = hPad)
            },
            genresBlock = { hPad ->
                WatchGenresSection(genres = sampleGenres, language = "en", onCategoryClick = {}, horizontalPadding = hPad)
            }
        )
    }
}

@Preview(name = "Watch Tabletop", widthDp = 883, heightDp = 736, showBackground = true)
@Composable
fun WatchTabletopPreview() {
    PreviewAdaptiveShell(
        widthDp = 883,
        heightDp = 736,
        darkTheme = true,
        isHalfOpened = true,
        isHorizontalHinge = true,
        hingeTopDp = 362f,
        showChrome = false
    ) {
        WatchLayoutContainer(
            movie = sampleMovieDetail,
            uiState = samplePlayerUiState,
            language = "en",
            isFullscreen = false,
            isInPip = false,
            theaterMode = false,
            dismissedTabletop = false,
            shouldUseEmbed = false,
            onShowTabletopControls = {},
            onMovieClick = {},
            playerContent = { mod, hide -> PreviewWatchSurface(mod, hide) },
            tabletopControlsContent = { mod ->
                KvTabletopVideoControlsBody(
                    title = sampleMovieDetail.title,
                    subtitle = "Episode 3 • 2024",
                    isPlaying = true,
                    isEnded = false,
                    isMuted = false,
                    hasPrevious = true,
                    hasNext = true,
                    playbackSpeed = 1.25f,
                    sliderFraction = 0.34f,
                    positionLabel = "24:10 / 1:12:45",
                    onCycleSpeed = {},
                    onPrevious = {},
                    onReplay10 = {},
                    onPlayPause = {},
                    onForward10 = {},
                    onNext = {},
                    onScrub = {},
                    onScrubFinished = {},
                    onToggleMute = {},
                    onFullscreen = {},
                    onClose = {},
                    modifier = mod
                )
            },
            movieInfoBlock = {},
            episodesBlock = {},
            genresBlock = {}
        )
    }
}

@Preview(name = "Watch Desktop", widthDp = 1440, heightDp = 900, showBackground = true)
@Composable
fun WatchDesktopPreview() {
    PreviewAdaptiveShell(widthDp = 1440, heightDp = 900, darkTheme = true, showChrome = false) {
        WatchLayoutContainer(
            movie = sampleMovieDetail,
            uiState = samplePlayerUiState,
            language = "en",
            isFullscreen = false,
            isInPip = false,
            theaterMode = false,
            dismissedTabletop = false,
            shouldUseEmbed = false,
            onShowTabletopControls = {},
            onMovieClick = {},
            playerContent = { mod, hide -> PreviewWatchSurface(mod, hide) },
            tabletopControlsContent = {},
            movieInfoBlock = { mod ->
                WatchMovieInfoCard(movie = sampleMovieDetail, isSaved = true, language = "en", onToggleSave = {}, modifier = mod)
            },
            episodesBlock = { hPad ->
                WatchEpisodesSection(movie = sampleMovieDetail, uiState = samplePlayerUiState, language = "en", onEpisodeClick = {}, onServerChange = {}, horizontalPadding = hPad)
            },
            genresBlock = { hPad ->
                WatchGenresSection(genres = sampleGenres, language = "en", onCategoryClick = {}, horizontalPadding = hPad)
            }
        )
    }
}

@Preview(name = "Login Mobile", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun LoginMobilePreview() {
    PreviewAdaptiveShell(widthDp = 390, heightDp = 844, darkTheme = true, showChrome = false) {
        LoginScreenContent(
            language = "en",
            useCode = false,
            email = "khoa@streamflow.local",
            password = "••••••••",
            code = "",
            isLoading = false,
            error = null,
            onUseCodeChange = {},
            onEmailChange = {},
            onPasswordChange = {},
            onCodeChange = {},
            onSubmit = {},
            onDismiss = {},
            onRegister = {},
            onForgotPassword = {},
            onDeviceLogin = {}
        )
    }
}

@Preview(name = "Register Tablet", widthDp = 1138, heightDp = 711, showBackground = true)
@Composable
fun RegisterTabletPreview() {
    PreviewAdaptiveShell(widthDp = 1138, heightDp = 711, darkTheme = true, showChrome = false) {
        RegisterScreenContent(
            language = "en",
            name = "Khoa Vo",
            email = "khoa@streamflow.local",
            password = "••••••••",
            isLoading = false,
            error = null,
            onNameChange = {},
            onEmailChange = {},
            onPasswordChange = {},
            onSubmit = {},
            onDismiss = {},
            onLogin = {}
        )
    }
}
