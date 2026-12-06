package com.kvnetflix.mobile.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.kvnetflix.mobile.ui.theme.KvTheme
import com.kvnetflix.mobile.ui.theme.tabular
import com.kvnetflix.mobile.viewmodel.UpdateUiState
import com.kvnetflix.mobile.viewmodel.UpdateViewModel

@Composable
fun UpdateDialog(
    updateViewModel: UpdateViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by updateViewModel.uiState.collectAsState()
    val colors = KvTheme.colors

    when (val state = uiState) {
        is UpdateUiState.UpdateAvailable -> {
            val release = state.release

            Dialog(onDismissRequest = { updateViewModel.dismissUpdate() }) {
                Surface(
                    modifier = modifier
                        .widthIn(max = 440.dp)
                        .fillMaxWidth(0.94f),
                    shape = RoundedCornerShape(22.dp),
                    color = colors.bgElevated,
                    border = BorderStroke(0.5.dp, colors.borderSubtle),
                    tonalElevation = 0.dp
                ) {
                    Column(
                        horizontalAlignment = Alignment.Start,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text(
                            text = "Update Available (${release.tagName})",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )

                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = if (release.body.isNotBlank()) release.body
                            else "A new version of KV Cinema is ready to install.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .heightIn(max = 160.dp)
                                .verticalScroll(rememberScrollState())
                        )

                        Spacer(Modifier.height(20.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { updateViewModel.dismissUpdate() },
                                shape = CircleShape,
                                border = BorderStroke(0.5.dp, colors.borderPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            ) {
                                Text("Later", color = colors.textPrimary)
                            }

                            Button(
                                onClick = { updateViewModel.startDownload(release) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accent,
                                    contentColor = colors.onAccent
                                ),
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            ) {
                                Text(
                                    "Update",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
        is UpdateUiState.Downloading -> {
            Dialog(onDismissRequest = {}) {
                Surface(
                    modifier = modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth(0.9f),
                    shape = RoundedCornerShape(22.dp),
                    color = colors.bgElevated,
                    border = BorderStroke(0.5.dp, colors.borderSubtle),
                    tonalElevation = 0.dp
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text(
                            text = "Downloading Update...",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )

                        Spacer(Modifier.height(16.dp))

                        LinearProgressIndicator(
                            progress = { state.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = colors.accent,
                            trackColor = colors.bgTertiary
                        )

                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = "${(state.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = colors.accentText
                        )
                    }
                }
            }
        }
        else -> {}
    }
}
