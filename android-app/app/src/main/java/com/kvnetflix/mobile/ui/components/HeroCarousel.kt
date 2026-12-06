package com.kvnetflix.mobile.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kvnetflix.mobile.data.api.ApiClient
import com.kvnetflix.mobile.data.model.Movie
import com.kvnetflix.mobile.ui.adaptive.DeviceFormFactor
import com.kvnetflix.mobile.ui.adaptive.LocalWindowState
import com.kvnetflix.mobile.ui.theme.KvTheme
import com.kvnetflix.mobile.ui.theme.tabular
import com.kvnetflix.mobile.util.stripHtml
import kotlinx.coroutines.delay

@Composable
fun HeroCarousel(
    movies: List<Movie>,
    onPlay: (Movie) -> Unit,
    onMyList: (Movie) -> Unit,
    savedSlugs: Set<String> = emptySet(),
    language: String = "vi",
    modifier: Modifier = Modifier
) {
    val colors = KvTheme.colors
    val windowState = LocalWindowState.current
    if (movies.isEmpty()) return

    var currentIndex by remember { mutableIntStateOf(0) }
    val safeIndex = currentIndex.coerceIn(0, movies.lastIndex)

    LaunchedEffect(safeIndex, movies.size) {
        if (movies.size > 1) {
            delay(8000)
            currentIndex = (safeIndex + 1) % movies.size
        }
    }

    val currentMovie = movies[safeIndex]
    val heroHeight = when (windowState.formFactor) {
        DeviceFormFactor.CompactPhone -> 470.dp
        DeviceFormFactor.CompactLandscape -> (windowState.heightDp * 0.72f).dp.coerceIn(280.dp, 360.dp)
        DeviceFormFactor.FoldablePortrait,
        DeviceFormFactor.FoldableBook,
        DeviceFormFactor.Tabletop -> 440.dp
        DeviceFormFactor.Tablet -> 480.dp
        DeviceFormFactor.Desktop -> 540.dp
    }
    val horizontalPad = contentHorizontalPadding(windowState)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heroHeight)
            .background(Color.Black)
    ) {
        AnimatedContent(
            targetState = currentMovie,
            transitionSpec = {
                fadeIn(animationSpec = tween(700)) togetherWith
                    fadeOut(animationSpec = tween(700))
            },
            label = "HeroContent",
            modifier = Modifier.fillMaxSize()
        ) { movie ->
            val isSaved = savedSlugs.contains(movie.slug)

            Box(modifier = Modifier.fillMaxSize()) {
                val imgRaw = movie.backdrop ?: movie.thumbnail
                if (imgRaw.isNotBlank()) {
                    AsyncImage(
                        model = ApiClient.imageProxyUrl(imgRaw, 1280),
                        contentDescription = movie.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Top scrim for status bar & floating top controls readability
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(128.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.72f),
                                    Color.Black.copy(alpha = 0.24f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Editorial leading scrim for text legibility on wide displays
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(if (windowState.isWide) 0.62f else 0.88f)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.78f),
                                    Color.Black.copy(alpha = 0.35f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Smooth cinema bottom blend into primary surface
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.65f),
                                    colors.bgPrimary
                                )
                            )
                        )
                )

                // Foreground editorial info & primary actions
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = horizontalPad)
                        .padding(
                            top = 56.dp,
                            bottom = if (windowState.isWide) 32.dp else 40.dp
                        ),
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = movie.title,
                        color = Color.White,
                        style = if (windowState.isDesktop) MaterialTheme.typography.displayLarge
                        else if (windowState.isWide) MaterialTheme.typography.displayMedium
                        else MaterialTheme.typography.displaySmall,
                        fontSize = when {
                            windowState.isDesktop -> 40.sp
                            windowState.isWide -> 34.sp
                            else -> 28.sp
                        },
                        lineHeight = when {
                            windowState.isDesktop -> 46.sp
                            windowState.isWide -> 40.sp
                            else -> 34.sp
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = if (windowState.isWide) 580.dp else 380.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Real metadata row (Year • Quality • Category)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        movie.year?.takeIf { it > 0 }?.let { year ->
                            Text(
                                text = "$year",
                                color = Color.White.copy(alpha = 0.88f),
                                style = MaterialTheme.typography.bodyMedium.tabular(),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (!movie.quality.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.White.copy(alpha = 0.18f))
                                    .border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = movie.quality,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        val formattedCategory = formatMovieCategoryLabel(
                            raw = movie.category,
                            omitGenericMovies = false
                        )
                        if (formattedCategory.isNotBlank()) {
                            Text(
                                text = formattedCategory,
                                color = Color.White.copy(alpha = 0.72f),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!movie.originalTitle.isNullOrBlank() && movie.originalTitle != movie.title) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = movie.originalTitle,
                            color = Color.White.copy(alpha = 0.62f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = if (windowState.isWide) 540.dp else 360.dp)
                        )
                    }

                    if (windowState.isWide) {
                        val desc = movie.description?.stripHtml().orEmpty()
                        if (desc.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = desc,
                                color = Color.White.copy(alpha = 0.80f),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 520.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Single prominent primary action
                        Button(
                            onClick = {
                                com.kvnetflix.mobile.data.repository.MovieCache.seedPreview(movie)
                                onPlay(movie)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF111113)
                            ),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 22.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .appleHoverable(CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (language == "vi") "Xem ngay" else "Watch Now",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }

                        // Secondary Clear Liquid Glass action
                        LiquidGlassSurface(
                            modifier = Modifier
                                .height(48.dp)
                                .appleHoverable(CircleShape)
                                .clickable(
                                    role = Role.Button,
                                    onClick = { onMyList(movie) }
                                ),
                            shape = CircleShape,
                            clearVariant = true,
                            elevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(horizontal = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSaved) Icons.Rounded.Check else Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = if (isSaved) colors.accent else Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = when {
                                        isSaved && language == "vi" -> "Đã lưu"
                                        isSaved -> "In Library"
                                        language == "vi" -> "Lưu phim"
                                        else -> "My List"
                                    },
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Subtle carousel prev/next buttons on Tablet & Desktop
        if (movies.size > 1 && (windowState.isTablet || windowState.isDesktop)) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = horizontalPad, bottom = 74.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppleGlassIconButton(
                    onClick = {
                        currentIndex = if (safeIndex == 0) movies.lastIndex else safeIndex - 1
                    },
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = if (language == "vi") "Phim trước" else "Previous slide",
                    clearVariant = true
                )
                AppleGlassIconButton(
                    onClick = { currentIndex = (safeIndex + 1) % movies.size },
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = if (language == "vi") "Phim tiếp" else "Next slide",
                    clearVariant = true
                )
            }
        }

        // Accessible >= 44dp touch-target indicator pills
        if (movies.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = horizontalPad, bottom = if (windowState.isWide) 18.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                movies.forEachIndexed { index, _ ->
                    val isSelected = index == safeIndex
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .widthIn(min = 24.dp)
                            .semantics {
                                contentDescription = "Slide ${index + 1} of ${movies.size}"
                            }
                            .clickable(
                                role = Role.Tab,
                                onClick = { currentIndex = index }
                            )
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .height(5.dp)
                                .width(if (isSelected) 22.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) Color.White
                                    else Color.White.copy(alpha = 0.38f)
                                )
                        )
                    }
                }
            }
        }
    }
}
