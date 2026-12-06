package com.kvnetflix.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvnetflix.mobile.data.model.Episode
import com.kvnetflix.mobile.ui.theme.KvTheme
import com.kvnetflix.mobile.ui.theme.tabular

@Composable
fun EpisodeGrid(
    episodes: List<Episode>,
    currentEpisode: Int,
    onEpisodeClick: (Episode) -> Unit,
    servers: List<String> = emptyList(),
    selectedServer: String = "",
    onServerChange: (String) -> Unit = {},
    horizontalPadding: Dp = 16.dp,
    language: String = "vi",
    modifier: Modifier = Modifier
) {
    val colors = KvTheme.colors
    var showAll by remember { mutableStateOf(false) }

    val filteredEpisodes = if (selectedServer.isNotEmpty()) {
        episodes.filter { it.serverName == selectedServer }
    } else {
        episodes
    }

    val displayEpisodes = if (showAll) filteredEpisodes else filteredEpisodes.take(24)

    Column(modifier = modifier.fillMaxWidth()) {
        if (servers.size > 1) {
            val normalizedServerLabels = remember(servers) {
                servers.map { it.replace(Regex("\\s+"), " ").trim() }
            }
            if (servers.size <= 3) {
                val activeIdx = servers.indexOf(selectedServer).coerceAtLeast(0)
                Box(modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 4.dp)) {
                    AppleSegmentedControl(
                        options = normalizedServerLabels,
                        selectedIndex = activeIdx,
                        onSelected = { idx -> onServerChange(servers[idx]) }
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = horizontalPadding, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    servers.forEachIndexed { idx, server ->
                        val isActive = server == selectedServer
                        Box(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(CircleShape)
                                .then(
                                    if (isActive) {
                                        Modifier.background(colors.accent)
                                    } else {
                                        Modifier
                                            .background(colors.bgTertiary)
                                            .border(0.5.dp, colors.borderSubtle, CircleShape)
                                    }
                                )
                                .appleHoverable(CircleShape)
                                .clickable { onServerChange(server) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = normalizedServerLabels[idx],
                                color = if (isActive) colors.onAccent else colors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding)
        ) {
            val cols = ((maxWidth.value + 8f) / 68f).toInt().coerceIn(4, 12)
            val rows = displayEpisodes.chunked(cols)

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rows.forEach { rowEpisodes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowEpisodes.forEach { episode ->
                            val isActive = episode.number == currentEpisode
                            val label = if (
                                episode.title.isNotBlank() &&
                                episode.title != "0" &&
                                !episode.title.startsWith("0") &&
                                !episode.title.startsWith("Tập 0")
                            ) {
                                episode.title
                            } else if (episode.number <= 0) {
                                "Full"
                            } else {
                                "${episode.number}"
                            }

                            val pillShape = RoundedCornerShape(12.dp)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(pillShape)
                                    .then(
                                        if (isActive) {
                                            Modifier.background(colors.accent)
                                        } else {
                                            Modifier
                                                .background(colors.bgSecondary)
                                                .border(0.5.dp, colors.borderSubtle, pillShape)
                                        }
                                    )
                                    .appleHoverable(pillShape)
                                    .clickable { onEpisodeClick(episode) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (isActive) colors.onAccent else colors.textPrimary,
                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                    fontSize = 14.sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                            }
                        }

                        val missing = cols - rowEpisodes.size
                        repeat(missing) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (filteredEpisodes.size > 24) {
            Box(
                modifier = Modifier
                    .padding(horizontal = horizontalPadding, vertical = 6.dp)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .appleHoverable(RoundedCornerShape(12.dp))
                    .clickable { showAll = !showAll }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = if (showAll) {
                        if (language == "vi") "Thu gọn" else "Show Less"
                    } else {
                        if (language == "vi") "Xem tất cả (${filteredEpisodes.size})" else "Show All (${filteredEpisodes.size})"
                    },
                    color = colors.accentText,
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    fontSize = 14.sp
                )
            }
        }
    }
}
