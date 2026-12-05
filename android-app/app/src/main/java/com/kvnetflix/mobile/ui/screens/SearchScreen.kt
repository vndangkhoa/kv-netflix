package com.kvnetflix.mobile.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvnetflix.mobile.data.model.Category
import com.kvnetflix.mobile.ui.adaptive.DeviceFormFactor
import com.kvnetflix.mobile.ui.adaptive.LocalChromePadding
import com.kvnetflix.mobile.ui.adaptive.LocalWindowState
import com.kvnetflix.mobile.ui.adaptive.NavigationChromeMode
import com.kvnetflix.mobile.ui.components.CenteredContent
import com.kvnetflix.mobile.ui.components.MaxGridContentWidthDp
import com.kvnetflix.mobile.ui.components.MovieCard
import com.kvnetflix.mobile.ui.components.TopUtilityCluster
import com.kvnetflix.mobile.ui.components.appleHoverable
import com.kvnetflix.mobile.ui.components.contentHorizontalPadding
import com.kvnetflix.mobile.ui.components.gridHorizontalSpacing
import com.kvnetflix.mobile.ui.components.gridVerticalSpacing
import com.kvnetflix.mobile.ui.components.rememberPosterGridCells
import com.kvnetflix.mobile.ui.theme.KvTheme
import com.kvnetflix.mobile.util.Constants
import com.kvnetflix.mobile.viewmodel.HomeViewModel
import com.kvnetflix.mobile.viewmodel.SearchUiState
import com.kvnetflix.mobile.viewmodel.SearchViewModel

private val genreTileGradients = listOf(
    listOf(Color(0xFF1D4ED8), Color(0xFF0F172A)),
    listOf(Color(0xFFBE185D), Color(0xFF3B0764)),
    listOf(Color(0xFF047857), Color(0xFF064E3B)),
    listOf(Color(0xFFB45309), Color(0xFF451A03)),
    listOf(Color(0xFF6D28D9), Color(0xFF1E1B4B)),
    listOf(Color(0xFF0E7490), Color(0xFF083344))
)

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    homeViewModel: HomeViewModel,
    language: String = "vi",
    isAuthenticated: Boolean = false,
    onMovieClick: (String) -> Unit,
    onGenreClick: (String) -> Unit,
    onLanguageToggle: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onAuthClick: () -> Unit = {}
) {
    val searchState by viewModel.uiState.collectAsState()
    val homeState by homeViewModel.uiState.collectAsState()

    SearchScreenContent(
        uiState = searchState,
        genres = homeState.genres,
        language = language,
        isAuthenticated = isAuthenticated,
        onQueryChanged = { viewModel.onQueryChanged(it) },
        onSearch = { viewModel.search() },
        onClear = { viewModel.clearSearch() },
        onMovieClick = onMovieClick,
        onGenreClick = onGenreClick,
        onLanguageToggle = onLanguageToggle,
        onSettingsClick = onSettingsClick,
        onAuthClick = onAuthClick
    )
}

@Composable
fun SearchScreenContent(
    uiState: SearchUiState,
    genres: List<Category>,
    language: String,
    isAuthenticated: Boolean,
    onQueryChanged: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    onMovieClick: (String) -> Unit,
    onGenreClick: (String) -> Unit,
    onLanguageToggle: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onAuthClick: () -> Unit = {}
) {
    val colors = KvTheme.colors
    val windowState = LocalWindowState.current
    val chromePadding = LocalChromePadding.current
    val horizontalPad = contentHorizontalPadding(windowState)

    val showInlineUtilities = windowState.navigationChromeMode == NavigationChromeMode.FloatingBottomTabBar ||
        windowState.navigationChromeMode == NavigationChromeMode.VerticalRail

    val activeMovies = if (uiState.hasSearched) uiState.results else uiState.suggestions
    val displayGenres = if (genres.isNotEmpty()) {
        genres
    } else {
        Constants.GENRES.take(12).map { Category(Name = if (language == "vi") it.vi else it.en, Slug = it.id) }
    }

    CenteredContent(maxWidth = MaxGridContentWidthDp.dp) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bgPrimary)
                .padding(top = chromePadding.top)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (language == "vi") "Tìm kiếm" else "Search",
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.displayMedium,
                    fontSize = if (windowState.isWide) 32.sp else 28.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                )
                if (showInlineUtilities) {
                    TopUtilityCluster(
                        isAuthenticated = isAuthenticated,
                        language = language,
                        clearOverMedia = false,
                        onLanguageToggle = onLanguageToggle,
                        onSettingsClick = onSettingsClick,
                        onAuthClick = onAuthClick
                    )
                }
            }

            // Apple-style rounded search field (>= 48dp touch height)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.bgTertiary)
                    .border(0.5.dp, colors.borderSubtle, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                BasicTextField(
                    value = uiState.query,
                    onValueChange = onQueryChanged,
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    decorationBox = { innerTextField ->
                        if (uiState.query.isEmpty()) {
                            Text(
                                text = if (language == "vi") "Phim, bộ, diễn viên..." else "Movies, series, genres...",
                                color = colors.textMuted,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        innerTextField()
                    }
                )
                if (uiState.query.isNotEmpty()) {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = if (language == "vi") "Xóa tìm kiếm" else "Clear search",
                            tint = colors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colors.accent)
                    }
                }
                uiState.query.isBlank() -> {
                    val genreCols = when (windowState.formFactor) {
                        DeviceFormFactor.CompactPhone -> 2
                        DeviceFormFactor.CompactLandscape -> 3
                        DeviceFormFactor.FoldableBook -> 2
                        DeviceFormFactor.FoldablePortrait,
                        DeviceFormFactor.Tabletop -> 3
                        DeviceFormFactor.Tablet,
                        DeviceFormFactor.Desktop -> 4
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(genreCols),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = horizontalPad,
                            top = 4.dp,
                            end = horizontalPad,
                            bottom = chromePadding.bottom + 24.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                text = if (language == "vi") "Khám phá theo thể loại" else "Browse by Genre",
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                        itemsIndexed(displayGenres, key = { _, g -> g.Slug }) { idx, genre ->
                            val label = Constants.GENRES.find { it.id == genre.Slug }?.let {
                                if (language == "vi") it.vi else it.en
                            } ?: when (genre.Slug) {
                                "hoat-hinh" -> if (language == "vi") "Hoạt Hình" else "Animation"
                                "tv-shows" -> "TV Shows"
                                else -> genre.Name
                            }
                            val grad = genreTileGradients[idx % genreTileGradients.size]

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Brush.linearGradient(grad))
                                    .border(0.5.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                                    .appleHoverable(RoundedCornerShape(16.dp))
                                    .clickable { onGenreClick(genre.Slug) }
                                    .padding(16.dp),
                                contentAlignment = Alignment.BottomStart
                            ) {
                                Text(
                                    text = label,
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                activeMovies.isEmpty() && (uiState.hasSearched || uiState.query.length >= 2) -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.SearchOff,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier.size(52.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = if (language == "vi") {
                                    "Không tìm thấy phim cho \"${uiState.query}\""
                                } else {
                                    "No results for \"${uiState.query}\""
                                },
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (language == "vi") {
                                    "Hãy thử từ khóa khác hoặc chọn thể loại bên dưới."
                                } else {
                                    "Try a different title or browse a genre."
                                },
                                color = colors.textMuted,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Button(
                                onClick = onClear,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.bgSecondary,
                                    contentColor = colors.textPrimary
                                ),
                                shape = CircleShape,
                                modifier = Modifier.height(44.dp)
                            ) {
                                Text(if (language == "vi") "Xóa tìm kiếm" else "Clear Search")
                            }
                        }
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = rememberPosterGridCells(),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = horizontalPad,
                            top = 4.dp,
                            end = horizontalPad,
                            bottom = chromePadding.bottom + 24.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(gridHorizontalSpacing()),
                        verticalArrangement = Arrangement.spacedBy(gridVerticalSpacing())
                    ) {
                        items(activeMovies, key = { it.slug }) { movie ->
                            MovieCard(
                                movie = movie,
                                onClick = { onMovieClick(movie.slug) },
                                width = null
                            )
                        }
                    }
                }
            }
        }
    }
}
