package com.kvnetflix.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kvnetflix.mobile.data.api.ApiClient
import com.kvnetflix.mobile.data.model.Movie
import com.kvnetflix.mobile.ui.theme.KvTheme
import com.kvnetflix.mobile.ui.theme.tabular

private fun isUsableImageUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val lower = url.lowercase()
    return !lower.contains("danviet.vn") && !lower.contains("i.ex-cdn.com")
}

@Composable
fun MovieCard(
    movie: Movie,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Int? = 156,
    rank: Int? = null,
    progress: Float? = null
) {
    val colors = KvTheme.colors
    val context = LocalContext.current

    val rawThumb = movie.thumbnail.trim()
    val rawBackdrop = movie.backdrop.orEmpty().trim()
    val initialRawUrl = if (isUsableImageUrl(rawThumb)) rawThumb
    else if (isUsableImageUrl(rawBackdrop)) rawBackdrop
    else ""
    val primaryProxyUrl = remember(movie.slug, initialRawUrl) {
        if (initialRawUrl.isNotBlank()) ApiClient.imageProxyUrl(initialRawUrl, 360) else ""
    }

    var currentUrl by remember(movie.slug, primaryProxyUrl) { mutableStateOf(primaryProxyUrl) }
    var fallbackStage by remember(movie.slug, primaryProxyUrl) { mutableIntStateOf(0) }
    var isFailed by remember(movie.slug, primaryProxyUrl) { mutableStateOf(initialRawUrl.isBlank()) }

    val widthModifier = if (width != null) Modifier.width(width.dp) else Modifier.fillMaxWidth()
    val cardShape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .then(widthModifier)
            .appleHoverable(RoundedCornerShape(16.dp))
            .clickable {
                com.kvnetflix.mobile.data.repository.MovieCache.seedPreview(movie)
                onClick()
            }
            .padding(2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(cardShape)
                .background(colors.bgTertiary)
                .border(0.5.dp, colors.borderSubtle, cardShape)
        ) {
            if (!isFailed && currentUrl.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(currentUrl)
                        .crossfade(true)
                        .listener(
                            onError = { _, _ ->
                                when (fallbackStage) {
                                    0 -> {
                                        fallbackStage = 1
                                        if (isUsableImageUrl(rawThumb) && currentUrl != rawThumb) {
                                            currentUrl = rawThumb
                                        } else if (isUsableImageUrl(rawBackdrop)) {
                                            fallbackStage = 2
                                            currentUrl = ApiClient.imageProxyUrl(rawBackdrop, 360)
                                        } else {
                                            isFailed = true
                                        }
                                    }
                                    1 -> {
                                        fallbackStage = 2
                                        if (isUsableImageUrl(rawBackdrop)) {
                                            currentUrl = ApiClient.imageProxyUrl(rawBackdrop, 360)
                                        } else {
                                            isFailed = true
                                        }
                                    }
                                    2 -> {
                                        fallbackStage = 3
                                        if (isUsableImageUrl(rawBackdrop) && currentUrl != rawBackdrop) {
                                            currentUrl = rawBackdrop
                                        } else {
                                            isFailed = true
                                        }
                                    }
                                    else -> isFailed = true
                                }
                            }
                        )
                        .build(),
                    contentDescription = movie.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                PosterFallbackArtwork(title = movie.title)
            }

            // Subtle frosted rank pill (top-start)
            if (rank != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "#$rank",
                        color = colors.accent,
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Subtle frosted quality pill (top-end)
            if (!movie.quality.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.68f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = movie.quality,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            // Resume progress bar
            if (progress != null && progress > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = colors.accent,
                        trackColor = Color.White.copy(alpha = 0.28f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        Text(
            text = movie.title,
            color = colors.textPrimary,
            style = MaterialTheme.typography.titleSmall,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )

        val formattedCategory = formatMovieCategoryLabel(
            raw = movie.category,
            omitGenericMovies = movie.year != null && movie.year > 0
        )
        val subtitle = buildString {
            movie.year?.takeIf { it > 0 }?.let { append(it) }
            if (formattedCategory.isNotBlank()) {
                if (isNotEmpty()) append(" • ")
                append(formattedCategory)
            }
        }
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = colors.textMuted,
                style = MaterialTheme.typography.labelMedium.tabular(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}

@Composable
fun HorizontalMovieCard(
    movie: Movie,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Int? = 250,
    progress: Float? = null
) {
    val colors = KvTheme.colors
    val context = LocalContext.current

    val rawBackdrop = movie.backdrop.orEmpty().trim()
    val rawThumb = movie.thumbnail.trim()
    val initialRawUrl = if (isUsableImageUrl(rawBackdrop)) rawBackdrop
    else if (isUsableImageUrl(rawThumb)) rawThumb
    else ""
    val primaryProxyUrl = remember(movie.slug, initialRawUrl) {
        if (initialRawUrl.isNotBlank()) ApiClient.imageProxyUrl(initialRawUrl, 540) else ""
    }

    var currentUrl by remember(movie.slug, primaryProxyUrl) { mutableStateOf(primaryProxyUrl) }
    var fallbackStage by remember(movie.slug, primaryProxyUrl) { mutableIntStateOf(0) }
    var isFailed by remember(movie.slug, primaryProxyUrl) { mutableStateOf(initialRawUrl.isBlank()) }

    val widthModifier = if (width != null) Modifier.width(width.dp) else Modifier.fillMaxWidth()
    val cardShape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .then(widthModifier)
            .appleHoverable(RoundedCornerShape(16.dp))
            .clickable {
                com.kvnetflix.mobile.data.repository.MovieCache.seedPreview(movie)
                onClick()
            }
            .padding(2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(cardShape)
                .background(colors.bgTertiary)
                .border(0.5.dp, colors.borderSubtle, cardShape)
        ) {
            if (!isFailed && currentUrl.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(currentUrl)
                        .crossfade(true)
                        .listener(
                            onError = { _, _ ->
                                when (fallbackStage) {
                                    0 -> {
                                        fallbackStage = 1
                                        if (isUsableImageUrl(rawBackdrop) && currentUrl != rawBackdrop) {
                                            currentUrl = rawBackdrop
                                        } else if (isUsableImageUrl(rawThumb)) {
                                            fallbackStage = 2
                                            currentUrl = ApiClient.imageProxyUrl(rawThumb, 400)
                                        } else {
                                            isFailed = true
                                        }
                                    }
                                    1 -> {
                                        fallbackStage = 2
                                        if (isUsableImageUrl(rawThumb)) {
                                            currentUrl = ApiClient.imageProxyUrl(rawThumb, 400)
                                        } else {
                                            isFailed = true
                                        }
                                    }
                                    2 -> {
                                        fallbackStage = 3
                                        if (isUsableImageUrl(rawThumb) && currentUrl != rawThumb) {
                                            currentUrl = rawThumb
                                        } else {
                                            isFailed = true
                                        }
                                    }
                                    else -> isFailed = true
                                }
                            }
                        )
                        .build(),
                    contentDescription = movie.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                PosterFallbackArtwork(title = movie.title)
            }

            if (!movie.quality.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.68f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = movie.quality,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            if (progress != null && progress > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = colors.accent,
                        trackColor = Color.White.copy(alpha = 0.28f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        Text(
            text = movie.title,
            color = colors.textPrimary,
            style = MaterialTheme.typography.titleSmall,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )

        val formattedCategory = formatMovieCategoryLabel(
            raw = movie.category,
            omitGenericMovies = movie.year != null && movie.year > 0
        )
        val meta = buildString {
            movie.currentEpisode?.takeIf { it > 0 }?.let { append("Ep $it") }
            movie.year?.takeIf { it > 0 }?.let { yr ->
                if (isNotEmpty()) append(" • ")
                append(yr)
            }
            if (isEmpty() && formattedCategory.isNotBlank()) {
                append(formattedCategory)
            }
        }
        if (meta.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = meta,
                color = colors.textMuted,
                style = MaterialTheme.typography.labelMedium.tabular(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}

@Composable
private fun PosterFallbackArtwork(title: String) {
    val colors = KvTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    if (colors.isDark) listOf(Color(0xFF262629), Color(0xFF161618))
                    else listOf(Color(0xFFE5E5EA), Color(0xFFD1D1D6))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(30.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                color = colors.textSecondary,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

internal fun formatMovieCategoryLabel(
    raw: String,
    omitGenericMovies: Boolean = false
): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return when (trimmed.lowercase()) {
        "movies", "movie", "phim-le", "phim lẻ" -> if (omitGenericMovies) "" else "Movie"
        "series", "tv", "phim-bo", "phim bộ" -> "Series"
        "hoat-hinh", "hoạt hình", "animation" -> "Animation"
        "tv-shows" -> "TV Shows"
        else -> trimmed.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase() else ch.toString()
        }
    }
}
