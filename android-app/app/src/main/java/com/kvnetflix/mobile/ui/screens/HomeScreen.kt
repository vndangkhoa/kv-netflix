package com.kvnetflix.mobile.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.kvnetflix.mobile.data.model.Category
import com.kvnetflix.mobile.data.model.Movie
import com.kvnetflix.mobile.data.repository.UserDataRepository
import com.kvnetflix.mobile.ui.adaptive.DeviceFormFactor
import com.kvnetflix.mobile.ui.adaptive.LocalChromePadding
import com.kvnetflix.mobile.ui.adaptive.LocalWindowState
import com.kvnetflix.mobile.ui.adaptive.NavigationChromeMode
import com.kvnetflix.mobile.ui.components.CenteredContent
import com.kvnetflix.mobile.ui.components.HeroCarousel
import com.kvnetflix.mobile.ui.components.MaxGridContentWidthDp
import com.kvnetflix.mobile.ui.components.MovieCard
import com.kvnetflix.mobile.ui.components.MovieRow
import com.kvnetflix.mobile.ui.components.TopUtilityCluster
import com.kvnetflix.mobile.ui.components.appleHoverable
import com.kvnetflix.mobile.ui.components.contentHorizontalPadding
import com.kvnetflix.mobile.ui.components.gridHorizontalSpacing
import com.kvnetflix.mobile.ui.components.gridVerticalSpacing
import com.kvnetflix.mobile.ui.components.rememberPosterGridCells
import com.kvnetflix.mobile.ui.theme.KvTheme
import com.kvnetflix.mobile.ui.theme.findActivity
import com.kvnetflix.mobile.ui.theme.tabular
import com.kvnetflix.mobile.util.Constants
import com.kvnetflix.mobile.viewmodel.HomeUiState
import com.kvnetflix.mobile.viewmodel.HomeViewModel
import com.kvnetflix.mobile.viewmodel.SortOption

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    userRepo: UserDataRepository?,
    category: String?,
    onMovieClick: (String) -> Unit,
    onCategoryClick: (String) -> Unit,
    serverUrl: String? = com.kvnetflix.mobile.data.api.ApiClient.baseUrl,
    language: String = "vi",
    isAuthenticated: Boolean = false,
    onLanguageToggle: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onAuthClick: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val scrollKey = category ?: "home"
    val initialScroll = remember(scrollKey) { viewModel.getScrollPosition(scrollKey) }

    LaunchedEffect(category, serverUrl) {
        if (serverUrl != null) {
            viewModel.loadHome(category = category, userRepo = userRepo)
        }
    }

    HomeScreenContent(
        uiState = uiState,
        category = category,
        language = language,
        isAuthenticated = isAuthenticated,
        onMovieClick = onMovieClick,
        onCategoryClick = onCategoryClick,
        onToggleMyList = { movie -> viewModel.toggleMyList(movie) },
        onSortChange = { option -> viewModel.setSortOption(option) },
        onRetry = { viewModel.loadHome(category = category, userRepo = userRepo, forceRefresh = true) },
        onLanguageToggle = onLanguageToggle,
        onSettingsClick = onSettingsClick,
        onAuthClick = onAuthClick,
        initialScrollIndex = initialScroll.first,
        initialScrollOffset = initialScroll.second,
        onSaveScroll = { idx, off -> viewModel.saveScrollPosition(scrollKey, idx, off) }
    )
}

@Composable
fun HomeScreenContent(
    uiState: HomeUiState,
    category: String?,
    language: String,
    isAuthenticated: Boolean,
    onMovieClick: (String) -> Unit,
    onCategoryClick: (String) -> Unit,
    onToggleMyList: (Movie) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onRetry: () -> Unit,
    onLanguageToggle: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onAuthClick: () -> Unit = {},
    initialScrollIndex: Int = 0,
    initialScrollOffset: Int = 0,
    onSaveScroll: (Int, Int) -> Unit = { _, _ -> }
) {
    val colors = KvTheme.colors
    val moviesForCategory = if (category != null) {
        uiState.cachedCategories[category]
            ?: if (uiState.currentCategory == category || uiState.currentCategory == null) {
                uiState.allCategoryMovies
            } else {
                emptyList()
            }
    } else {
        emptyList()
    }
    val isHomeLoading = category == null &&
        uiState.isLoading &&
        uiState.heroMovies.isEmpty() &&
        uiState.categoryMovies.isEmpty()
    val isCategoryLoading = category != null &&
        moviesForCategory.isEmpty() &&
        (category in uiState.loadingCategories || (uiState.isLoading && uiState.currentCategory == category))
    val activeError = if (category != null) {
        if (moviesForCategory.isEmpty()) uiState.categoryErrors[category] ?: uiState.error else null
    } else {
        if (uiState.heroMovies.isEmpty() && uiState.categoryMovies.isEmpty()) uiState.error else null
    }

    when {
        isHomeLoading || isCategoryLoading -> {
            HomeSkeletonLoading(isCategory = category != null)
        }
        activeError != null -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.bgPrimary),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = colors.semanticRed,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = activeError,
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.onAccent
                        ),
                        shape = CircleShape,
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text(
                            text = if (language == "vi") "Thử lại" else "Retry",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        category != null -> {
            CategoryPageContent(
                uiState = uiState,
                category = category,
                language = language,
                isAuthenticated = isAuthenticated,
                onMovieClick = onMovieClick,
                onSortChange = onSortChange,
                onLanguageToggle = onLanguageToggle,
                onSettingsClick = onSettingsClick,
                onAuthClick = onAuthClick,
                initialScrollIndex = initialScrollIndex,
                initialScrollOffset = initialScrollOffset,
                onSaveScroll = onSaveScroll
            )
        }
        else -> {
            HomePageContent(
                uiState = uiState,
                language = language,
                onMovieClick = onMovieClick,
                onCategoryClick = onCategoryClick,
                onToggleMyList = onToggleMyList,
                initialScrollIndex = initialScrollIndex,
                initialScrollOffset = initialScrollOffset,
                onSaveScroll = onSaveScroll
            )
        }
    }
}

@Composable
fun HomePageContent(
    uiState: HomeUiState,
    language: String,
    onMovieClick: (String) -> Unit,
    onCategoryClick: (String) -> Unit,
    onToggleMyList: (Movie) -> Unit,
    initialScrollIndex: Int = 0,
    initialScrollOffset: Int = 0,
    onSaveScroll: (Int, Int) -> Unit = { _, _ -> }
) {
    val windowState = LocalWindowState.current
    val chromePadding = LocalChromePadding.current
    val horizontalPad = contentHorizontalPadding(windowState)
    val savedSlugs = remember(uiState.myListMovies) {
        uiState.myListMovies.map { it.slug }.toSet()
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialScrollIndex,
        initialFirstVisibleItemScrollOffset = initialScrollOffset
    )
    DisposableEffect(listState) {
        onDispose {
            onSaveScroll(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
    }
    val hasHero = uiState.heroMovies.isNotEmpty()
    val isHeroUnderStatusBar by remember(hasHero) {
        derivedStateOf {
            hasHero &&
                listState.firstVisibleItemIndex == 0 &&
                listState.firstVisibleItemScrollOffset < 360
        }
    }
    val view = LocalView.current
    val isDarkTheme = KvTheme.colors.isDark
    if (!view.isInEditMode) {
        DisposableEffect(view, isDarkTheme, isHeroUnderStatusBar) {
            val window = view.context.findActivity()?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            if (controller != null) {
                controller.isAppearanceLightStatusBars = !isDarkTheme && !isHeroUnderStatusBar
            }
            onDispose {
                if (controller != null) {
                    controller.isAppearanceLightStatusBars = !isDarkTheme
                }
            }
        }
    }

    CenteredContent(maxWidth = MaxGridContentWidthDp.dp) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = if (hasHero) 0.dp else chromePadding.top + 8.dp,
                bottom = chromePadding.bottom + 20.dp
            )
        ) {
            if (hasHero) {
                item {
                    HeroCarousel(
                        movies = uiState.heroMovies,
                        onPlay = { movie -> onMovieClick(movie.slug) },
                        onMyList = onToggleMyList,
                        savedSlugs = savedSlugs,
                        language = language
                    )
                }
            }

            if (uiState.genres.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(if (hasHero) 14.dp else 4.dp))
                    GenreChips(
                        genres = uiState.genres,
                        onGenreClick = onCategoryClick,
                        language = language,
                        horizontalPad = horizontalPad
                    )
                }
            }

            if (uiState.watchedMovies.isNotEmpty()) {
                item {
                    Spacer(
                        modifier = Modifier.height(
                            if (hasHero || uiState.genres.isNotEmpty()) 22.dp else 4.dp
                        )
                    )
                }
                item {
                    MovieRow(
                        title = if (language == "vi") "Tiếp tục xem" else "Continue Watching",
                        movies = uiState.watchedMovies,
                        onClick = { onMovieClick(it.slug) },
                        isHorizontal = true,
                        showProgress = true
                    )
                }
            }

            if (uiState.myListMovies.isNotEmpty()) {
                item {
                    Spacer(
                        modifier = Modifier.height(
                            if (hasHero || uiState.genres.isNotEmpty() || uiState.watchedMovies.isNotEmpty()) 22.dp else 4.dp
                        )
                    )
                }
                item {
                    MovieRow(
                        title = if (language == "vi") "Danh sách của tôi" else "My List",
                        movies = uiState.myListMovies,
                        onClick = { onMovieClick(it.slug) },
                        isHorizontal = false
                    )
                }
            }

            uiState.categoryMovies.forEach { (title, movies) ->
                val isHorizontal = title.contains("Lồng Tiếng", ignoreCase = true) ||
                    title.contains("C-drama", ignoreCase = true) ||
                    title.contains("Top 10", ignoreCase = true)
                item { Spacer(modifier = Modifier.height(22.dp)) }
                item {
                    MovieRow(
                        title = localizeSectionTitle(title, language),
                        movies = movies,
                        onClick = { onMovieClick(it.slug) },
                        isHorizontal = isHorizontal
                    )
                }
            }
        }
    }
}

@Composable
fun CategoryPageContent(
    uiState: HomeUiState,
    category: String,
    language: String,
    isAuthenticated: Boolean,
    onMovieClick: (String) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onLanguageToggle: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onAuthClick: () -> Unit = {},
    initialScrollIndex: Int = 0,
    initialScrollOffset: Int = 0,
    onSaveScroll: (Int, Int) -> Unit = { _, _ -> }
) {
    val colors = KvTheme.colors
    val windowState = LocalWindowState.current
    val chromePadding = LocalChromePadding.current
    val horizontalPad = contentHorizontalPadding(windowState)
    var showSortMenu by remember { mutableStateOf(false) }

    val categoryLabel = getCategoryLabel(category, language)
    val showRank = category == "phim-le" || category == "phim-bo"
    val showInlineUtilities = windowState.navigationChromeMode == NavigationChromeMode.FloatingBottomTabBar ||
        windowState.navigationChromeMode == NavigationChromeMode.VerticalRail
    val categoryMoviesList = uiState.cachedCategories[category]
        ?: if (uiState.currentCategory == category || uiState.currentCategory == null) {
            uiState.allCategoryMovies
        } else {
            emptyList()
        }
    val isLoadingGrid = categoryMoviesList.isEmpty() &&
        (uiState.isLoadingAll || category in uiState.loadingCategories)
    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = initialScrollIndex,
        initialFirstVisibleItemScrollOffset = initialScrollOffset
    )
    DisposableEffect(gridState, category) {
        onDispose {
            onSaveScroll(gridState.firstVisibleItemIndex, gridState.firstVisibleItemScrollOffset)
        }
    }

    CenteredContent(maxWidth = MaxGridContentWidthDp.dp) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = chromePadding.top)
        ) {
            val sortPill: @Composable () -> Unit = {
                Box {
                    Row(
                        modifier = Modifier
                            .heightIn(min = if (showInlineUtilities) 38.dp else 44.dp)
                            .clip(CircleShape)
                            .background(colors.bgSecondary)
                            .border(0.5.dp, colors.borderSubtle, CircleShape)
                            .appleHoverable(CircleShape)
                            .clickable { showSortMenu = true }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = null,
                            tint = colors.accentText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = uiState.sortOption.let {
                                if (language == "vi") it.labelVi else it.labelEn
                            },
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.labelLarge,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = null,
                            tint = colors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        containerColor = colors.bgElevated
                    ) {
                        SortOption.entries.forEach { option ->
                            val active = option == uiState.sortOption
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (language == "vi") option.labelVi else option.labelEn,
                                        color = if (active) colors.accentText else colors.textPrimary,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                trailingIcon = if (active) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = colors.accentText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    onSortChange(option)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }

            if (showInlineUtilities) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = categoryLabel,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.displayMedium,
                            fontSize = 28.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp)
                        )
                        TopUtilityCluster(
                            isAuthenticated = isAuthenticated,
                            language = language,
                            clearOverMedia = false,
                            onLanguageToggle = onLanguageToggle,
                            onSettingsClick = onSettingsClick,
                            onAuthClick = onAuthClick
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (categoryMoviesList.isNotEmpty()) {
                                if (language == "vi") {
                                    "${categoryMoviesList.size} tựa phim"
                                } else {
                                    "${categoryMoviesList.size} titles"
                                }
                            } else {
                                ""
                            },
                            color = colors.textMuted,
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            maxLines = 1
                        )
                        sortPill()
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = categoryLabel,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.displayMedium,
                            fontSize = if (windowState.isWide) 32.sp else 28.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (categoryMoviesList.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (language == "vi") {
                                    "${categoryMoviesList.size} tựa phim"
                                } else {
                                    "${categoryMoviesList.size} titles"
                                },
                                color = colors.textMuted,
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                maxLines = 1
                            )
                        }
                    }
                    sortPill()
                }
            }

            if (isLoadingGrid) {
                CategorySkeletonGrid(
                    horizontalPad = horizontalPad,
                    bottomPadding = chromePadding.bottom + 24.dp
                )
            } else {
                LazyVerticalGrid(
                    columns = rememberPosterGridCells(),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = horizontalPad,
                        top = 6.dp,
                        end = horizontalPad,
                        bottom = chromePadding.bottom + 24.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(gridHorizontalSpacing()),
                    verticalArrangement = Arrangement.spacedBy(gridVerticalSpacing())
                ) {
                    itemsIndexed(
                        items = categoryMoviesList,
                        key = { _, movie -> movie.slug }
                    ) { index, movie ->
                        MovieCard(
                            movie = movie,
                            onClick = { onMovieClick(movie.slug) },
                            width = null,
                            rank = if (showRank && index < 10) index + 1 else null
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GenreChips(
    genres: List<Category>,
    onGenreClick: (String) -> Unit,
    language: String,
    horizontalPad: Dp
) {
    val colors = KvTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = horizontalPad),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        genres.forEach { genre ->
            val label = getGenreLabel(genre.Slug, language, genre.Name)
            Box(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(CircleShape)
                    .background(colors.bgSecondary)
                    .border(0.5.dp, colors.borderSubtle, CircleShape)
                    .appleHoverable(CircleShape)
                    .clickable { onGenreClick(genre.Slug) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun rememberSkeletonBrush(): Brush {
    val colors = KvTheme.colors
    val transition = rememberInfiniteTransition(label = "AppleSkeletonShimmer")
    val shimmerX by transition.animateFloat(
        initialValue = -400f,
        targetValue = 1400f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SkeletonShimmerX"
    )
    val base = if (colors.isDark) Color(0xFF1C1C1E) else Color(0xFFE0E0E6)
    val highlight = if (colors.isDark) Color(0xFF2E2E32) else Color(0xFFF3F3F8)
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(shimmerX - 320f, 0f),
        end = Offset(shimmerX, 320f)
    )
}

@Composable
private fun HomeSkeletonLoading(isCategory: Boolean) {
    val colors = KvTheme.colors
    val windowState = LocalWindowState.current
    val horizontalPad = contentHorizontalPadding(windowState)
    val chromePadding = LocalChromePadding.current
    val shimmerBrush = rememberSkeletonBrush()

    CenteredContent(maxWidth = MaxGridContentWidthDp.dp) {
        if (isCategory) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = chromePadding.top + 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .width(140.dp)
                                .height(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(shimmerBrush)
                        )
                        Box(
                            modifier = Modifier
                                .width(76.dp)
                                .height(13.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(shimmerBrush)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(104.dp)
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(shimmerBrush)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                CategorySkeletonGrid(
                    horizontalPad = horizontalPad,
                    bottomPadding = chromePadding.bottom + 20.dp,
                    shimmerBrush = shimmerBrush
                )
            }
        } else {
            val heroHeight = when (windowState.formFactor) {
                DeviceFormFactor.CompactPhone -> 470.dp
                DeviceFormFactor.CompactLandscape -> 300.dp
                DeviceFormFactor.FoldablePortrait, DeviceFormFactor.FoldableBook -> 460.dp
                DeviceFormFactor.Tablet -> 540.dp
                else -> 560.dp
            }
            val heroBackdropTop = if (colors.isDark) Color(0xFF161618) else Color(0xFFE6E6EC)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState(), enabled = false)
                    .padding(bottom = chromePadding.bottom + 20.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroHeight)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(heroBackdropTop, colors.bgPrimary)
                            )
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = horizontalPad, vertical = 22.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(240.dp)
                                .height(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(shimmerBrush)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(48.dp)
                                    .height(16.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(shimmerBrush)
                            )
                            Box(
                                modifier = Modifier
                                    .width(40.dp)
                                    .height(20.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(shimmerBrush)
                            )
                            Box(
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(16.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(shimmerBrush)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .width(160.dp)
                                .height(14.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(shimmerBrush)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(148.dp)
                                    .height(46.dp)
                                    .clip(CircleShape)
                                    .background(shimmerBrush)
                            )
                            Box(
                                modifier = Modifier
                                    .width(124.dp)
                                    .height(46.dp)
                                    .clip(CircleShape)
                                    .background(shimmerBrush)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                val chipWidths = listOf(74.dp, 92.dp, 80.dp, 102.dp, 84.dp, 90.dp)
                LazyRow(
                    userScrollEnabled = false,
                    contentPadding = PaddingValues(horizontal = horizontalPad),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(chipWidths.size) { index ->
                        Box(
                            modifier = Modifier
                                .width(chipWidths[index])
                                .height(38.dp)
                                .clip(CircleShape)
                                .background(shimmerBrush)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))
                Box(
                    modifier = Modifier
                        .padding(horizontal = horizontalPad)
                        .width(168.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(shimmerBrush)
                )
                Spacer(modifier = Modifier.height(12.dp))
                val wideCardWidth = if (windowState.isWide) 270.dp else 236.dp
                LazyRow(
                    userScrollEnabled = false,
                    contentPadding = PaddingValues(horizontal = horizontalPad),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(4) {
                        Column(modifier = Modifier.width(wideCardWidth)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(shimmerBrush)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .width(168.dp)
                                    .height(13.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(shimmerBrush)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(68.dp)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(shimmerBrush)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))
                Box(
                    modifier = Modifier
                        .padding(horizontal = horizontalPad)
                        .width(120.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(shimmerBrush)
                )
                Spacer(modifier = Modifier.height(12.dp))
                val posterWidth = if (windowState.isWide) 164.dp else 136.dp
                LazyRow(
                    userScrollEnabled = false,
                    contentPadding = PaddingValues(horizontal = horizontalPad),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(6) {
                        Column(modifier = Modifier.width(posterWidth)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(2f / 3f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(shimmerBrush)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .width(104.dp)
                                    .height(13.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(shimmerBrush)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(shimmerBrush)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategorySkeletonGrid(
    horizontalPad: Dp,
    bottomPadding: Dp = 24.dp,
    shimmerBrush: Brush = rememberSkeletonBrush()
) {
    LazyVerticalGrid(
        columns = rememberPosterGridCells(),
        userScrollEnabled = false,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = horizontalPad,
            end = horizontalPad,
            top = 8.dp,
            bottom = bottomPadding
        ),
        horizontalArrangement = Arrangement.spacedBy(gridHorizontalSpacing()),
        verticalArrangement = Arrangement.spacedBy(gridVerticalSpacing())
    ) {
        items(12) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(shimmerBrush)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(13.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(shimmerBrush)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.42f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(shimmerBrush)
                )
            }
        }
    }
}

private fun getCategoryLabel(slug: String, lang: String): String {
    Constants.CATEGORIES.find { it.id == slug }?.let { cat ->
        return if (lang == "vi") {
            when (cat.nameKey) {
                "movies" -> "Phim Lẻ"
                "series" -> "Phim Bộ"
                "animation" -> "Hoạt Hình"
                else -> "TV Shows"
            }
        } else {
            when (cat.nameKey) {
                "movies" -> "Movies"
                "series" -> "Series"
                "animation" -> "Animation"
                "tvShows" -> "TV Shows"
                else -> cat.nameKey
            }
        }
    }
    Constants.GENRES.find { it.id == slug }?.let { genre ->
        return if (lang == "vi") genre.vi else genre.en
    }
    return when (slug) {
        "han-quoc" -> if (lang == "vi") "Phim Hàn Quốc" else "K-Drama"
        "trung-quoc" -> if (lang == "vi") "Phim Trung Quốc" else "C-Drama"
        "viet-nam" -> if (lang == "vi") "Phim Việt Nam" else "Vietnamese"
        "phim-long-tieng" -> if (lang == "vi") "Phim Lồng Tiếng" else "Dubbed"
        else -> slug
    }
}

private fun getGenreLabel(slug: String, lang: String, fallback: String): String {
    Constants.GENRES.find { it.id == slug }?.let { genre ->
        return if (lang == "vi") genre.vi else genre.en
    }
    return when (slug) {
        "hoat-hinh" -> if (lang == "vi") "Hoạt Hình" else "Animation"
        "tv-shows" -> "TV Shows"
        "phim-le" -> if (lang == "vi") "Phim Lẻ" else "Movies"
        "phim-bo" -> if (lang == "vi") "Phim Bộ" else "Series"
        else -> fallback
    }
}

private fun localizeSectionTitle(title: String, lang: String): String {
    if (lang == "vi") return title
    return when (title.trim().lowercase()) {
        "phim lẻ", "phim le" -> "Movies"
        "phim bộ", "phim bo" -> "Series"
        "hoạt hình", "hoat hinh" -> "Animation"
        "phim thuyết minh", "thuyết minh" -> "Voiceover"
        "phim lồng tiếng", "lồng tiếng" -> "Dubbed"
        "tv shows" -> "TV Shows"
        else -> title
    }
}
