package com.streamflow.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.streamflow.tv.ui.components.HeroBanner
import com.streamflow.tv.ui.components.MovieRow
import com.streamflow.tv.ui.theme.StreamFlowTheme
import com.streamflow.tv.viewmodel.HomeViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun HomeScreen(
    onMovieClick: (String) -> Unit,
    category: String? = null,
    userDataRepository: com.streamflow.tv.data.repository.UserDataRepository? = null,
    viewModel: HomeViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val colors = StreamFlowTheme.colors
    val initialFocusRequester = remember { FocusRequester() }
    var hasRequestedInitialFocus by remember(category) { mutableStateOf(false) }

    LaunchedEffect(category) {
        viewModel.loadHome(category, userDataRepository)
    }

    LaunchedEffect(uiState.isLoading, uiState.error, uiState.heroMovies.isEmpty(), category) {
        if (!uiState.isLoading && uiState.error == null && !hasRequestedInitialFocus) {
            hasRequestedInitialFocus = true
            delay(100)
            try {
                initialFocusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Loading catalog...",
                    style = StreamFlowTheme.typography.headlineMedium.copy(color = colors.primary)
                )
            }
        } else if (uiState.error != null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = uiState.error ?: "Unknown error",
                    style = StreamFlowTheme.typography.bodyLarge.copy(color = Color.Red)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                // Hero Banner
                if (uiState.heroMovies.isNotEmpty()) {
                    item {
                        HeroBanner(
                            movies = uiState.heroMovies,
                            onPlayClick = { movie -> onMovieClick(movie.slug) },
                            onInfoClick = { movie -> onMovieClick(movie.slug) },
                            playFocusRequester = initialFocusRequester
                        )
                    }
                }

                // Top 10 Movies Today (Horizontal 16:9 Thumbnails)
                if (uiState.top10Movies.isNotEmpty()) {
                    item {
                        MovieRow(
                            title = "🔥 TOP 10 MOVIES TODAY",
                            movies = uiState.top10Movies,
                            onMovieClick = { movie -> onMovieClick(movie.slug) },
                            isHorizontal = true,
                            modifier = if (uiState.heroMovies.isEmpty()) Modifier.focusRequester(initialFocusRequester) else Modifier
                        )
                    }
                }

                // Continue Watching (Vertical 2:3 Thumbnails)
                if (uiState.watchedMovies.isNotEmpty()) {
                    item {
                        MovieRow(
                            title = "Continue Watching",
                            movies = uiState.watchedMovies,
                            onMovieClick = { movie -> onMovieClick(movie.slug) },
                            isHorizontal = false
                        )
                    }
                }

                // My List (Horizontal 16:9 Thumbnails)
                if (uiState.myListMovies.isNotEmpty()) {
                    item {
                        MovieRow(
                            title = "My List",
                            movies = uiState.myListMovies,
                            onMovieClick = { movie -> onMovieClick(movie.slug) },
                            isHorizontal = true
                        )
                    }
                }

                // Recommended for You (Vertical 2:3 Thumbnails)
                if (uiState.recommendedMovies.isNotEmpty()) {
                    item {
                        MovieRow(
                            title = "Recommended for You",
                            movies = uiState.recommendedMovies,
                            onMovieClick = { movie -> onMovieClick(movie.slug) },
                            isHorizontal = false
                        )
                    }
                }

                // 🔊 Phim Lồng Tiếng (Positioned directly AFTER Recommended for You, Horizontal 16:9)
                if (uiState.dubbedMovies.isNotEmpty()) {
                    item {
                        MovieRow(
                            title = "🔊 Phim Lồng Tiếng",
                            movies = uiState.dubbedMovies,
                            onMovieClick = { movie -> onMovieClick(movie.slug) },
                            isHorizontal = true
                        )
                    }
                }

                // 🇰🇷 K-drama (Korean Drama, Vertical 2:3)
                if (uiState.kdramaMovies.isNotEmpty()) {
                    item {
                        MovieRow(
                            title = "🇰🇷 K-drama",
                            movies = uiState.kdramaMovies,
                            onMovieClick = { movie -> onMovieClick(movie.slug) },
                            isHorizontal = false
                        )
                    }
                }

                // 🇨🇳 C-drama (Chinese Drama, Horizontal 16:9)
                if (uiState.cdramaMovies.isNotEmpty()) {
                    item {
                        MovieRow(
                            title = "🇨🇳 C-drama",
                            movies = uiState.cdramaMovies,
                            onMovieClick = { movie -> onMovieClick(movie.slug) },
                            isHorizontal = true
                        )
                    }
                }

                // 🇻🇳 Phim Việt Nam (Vietnamese Movies, Vertical 2:3)
                if (uiState.vietnamMovies.isNotEmpty()) {
                    item {
                        MovieRow(
                            title = "🇻🇳 Phim Việt Nam",
                            movies = uiState.vietnamMovies,
                            onMovieClick = { movie -> onMovieClick(movie.slug) },
                            isHorizontal = false
                        )
                    }
                }

                // Remaining Category rows (alternating Horizontal and Vertical thumbnails)
                uiState.categoryMovies.entries.forEachIndexed { index, entry ->
                    val (title, movies) = entry
                    if (movies.isNotEmpty()) {
                        item {
                            MovieRow(
                                title = title,
                                movies = movies,
                                onMovieClick = { movie -> onMovieClick(movie.slug) },
                                isHorizontal = (index % 2 == 0)
                            )
                        }
                    }
                }
            }
        }
    }
}
