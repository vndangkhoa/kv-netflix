package com.kvnetflix.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kvnetflix.mobile.data.api.ApiClient
import com.kvnetflix.mobile.data.model.Movie
import com.kvnetflix.mobile.ui.theme.KvTheme
import com.kvnetflix.mobile.ui.theme.tabular

private fun isUsableCompactImageUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val lower = url.lowercase()
    return !lower.contains("danviet.vn") && !lower.contains("i.ex-cdn.com")
}

@Composable
fun CompactMovieRow(
    movie: Movie,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    thumbnailWidth: Dp? = null
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val thumbWidth = thumbnailWidth ?: (maxWidth * 0.42f).coerceIn(112.dp, 144.dp)
        CompactMovieRowContent(
            movie = movie,
            onClick = onClick,
            thumbnailWidth = thumbWidth
        )
    }
}

@Composable
private fun CompactMovieRowContent(
    movie: Movie,
    onClick: () -> Unit,
    thumbnailWidth: Dp
) {
    val colors = KvTheme.colors
    val context = LocalContext.current

    val rawBackdrop = movie.backdrop.orEmpty().trim()
    val rawThumb = movie.thumbnail.trim()
    val initialRawUrl = if (isUsableCompactImageUrl(rawBackdrop)) rawBackdrop
    else if (isUsableCompactImageUrl(rawThumb)) rawThumb
    else ""
    val primaryProxyUrl = remember(movie.slug, initialRawUrl) {
        if (initialRawUrl.isNotBlank()) ApiClient.imageProxyUrl(initialRawUrl, 400) else ""
    }

    var currentUrl by remember(movie.slug, primaryProxyUrl) { mutableStateOf(primaryProxyUrl) }
    var fallbackStage by remember(movie.slug, primaryProxyUrl) { mutableIntStateOf(0) }
    var isFailed by remember(movie.slug, primaryProxyUrl) { mutableStateOf(initialRawUrl.isBlank()) }

    val thumbShape = RoundedCornerShape(10.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .appleHoverable(RoundedCornerShape(12.dp))
            .clickable {
                com.kvnetflix.mobile.data.repository.MovieCache.seedPreview(movie)
                onClick()
            }
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(thumbnailWidth)
                .aspectRatio(16f / 9f)
                .clip(thumbShape)
                .background(colors.bgTertiary)
                .border(0.5.dp, colors.borderSubtle, thumbShape)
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
                                        if (isUsableCompactImageUrl(rawBackdrop) && currentUrl != rawBackdrop) {
                                            currentUrl = rawBackdrop
                                        } else if (isUsableCompactImageUrl(rawThumb)) {
                                            fallbackStage = 2
                                            currentUrl = ApiClient.imageProxyUrl(rawThumb, 300)
                                        } else {
                                            isFailed = true
                                        }
                                    }
                                    1 -> {
                                        fallbackStage = 2
                                        if (isUsableCompactImageUrl(rawThumb)) {
                                            currentUrl = ApiClient.imageProxyUrl(rawThumb, 300)
                                        } else {
                                            isFailed = true
                                        }
                                    }
                                    2 -> {
                                        fallbackStage = 3
                                        if (isUsableCompactImageUrl(rawThumb) && currentUrl != rawThumb) {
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
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            if (!movie.quality.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.68f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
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
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = movie.title,
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleSmall,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            val orig = movie.originalTitle?.takeIf { it.isNotBlank() && it != movie.title }
            if (orig != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = orig,
                    color = colors.textMuted,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val formattedCategory = formatMovieCategoryLabel(
                raw = movie.category,
                omitGenericMovies = movie.year != null && movie.year > 0
            )
            val meta = buildString {
                movie.year?.takeIf { it > 0 }?.let { append(it) }
                if (formattedCategory.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(formattedCategory)
                }
            }
            if (meta.isNotBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = meta,
                    color = colors.textMuted,
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
