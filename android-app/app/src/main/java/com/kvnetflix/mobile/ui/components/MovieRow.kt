package com.kvnetflix.mobile.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kvnetflix.mobile.data.model.Movie
import com.kvnetflix.mobile.ui.adaptive.DeviceFormFactor
import com.kvnetflix.mobile.ui.adaptive.LocalWindowState

@Composable
fun MovieRow(
    title: String,
    movies: List<Movie>,
    onClick: (Movie) -> Unit,
    modifier: Modifier = Modifier,
    isHorizontal: Boolean = false,
    showProgress: Boolean = false,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val windowState = LocalWindowState.current
    if (movies.isEmpty()) return

    val horizontalPad = contentHorizontalPadding(windowState)
    val itemSpacing = if (windowState.isWide) 14.dp else 12.dp
    val horizontalCardWidth = when (windowState.formFactor) {
        DeviceFormFactor.CompactPhone -> 220
        DeviceFormFactor.CompactLandscape -> 236
        DeviceFormFactor.FoldablePortrait,
        DeviceFormFactor.FoldableBook,
        DeviceFormFactor.Tabletop -> 252
        DeviceFormFactor.Tablet -> 276
        DeviceFormFactor.Desktop -> 300
    }
    val posterCardWidth = when (windowState.formFactor) {
        DeviceFormFactor.CompactPhone -> 136
        DeviceFormFactor.CompactLandscape -> 140
        DeviceFormFactor.FoldablePortrait,
        DeviceFormFactor.FoldableBook,
        DeviceFormFactor.Tabletop -> 156
        DeviceFormFactor.Tablet -> 168
        DeviceFormFactor.Desktop -> 182
    }

    Column(modifier = modifier.fillMaxWidth()) {
        AppleSectionHeader(
            title = title,
            actionLabel = actionLabel,
            onActionClick = onActionClick,
            horizontalPadding = horizontalPad
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPad),
            horizontalArrangement = Arrangement.spacedBy(itemSpacing)
        ) {
            items(movies, key = { it.slug }) { movie ->
                if (isHorizontal) {
                    HorizontalMovieCard(
                        movie = movie,
                        onClick = { onClick(movie) },
                        width = horizontalCardWidth,
                        progress = if (showProgress) movie.progress else null
                    )
                } else {
                    MovieCard(
                        movie = movie,
                        onClick = { onClick(movie) },
                        width = posterCardWidth,
                        progress = if (showProgress) movie.progress else null
                    )
                }
            }
        }
    }
}
