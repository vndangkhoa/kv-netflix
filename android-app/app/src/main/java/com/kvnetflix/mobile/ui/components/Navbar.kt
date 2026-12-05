package com.kvnetflix.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvnetflix.mobile.ui.adaptive.LocalWindowState
import com.kvnetflix.mobile.ui.theme.KvTheme

/**
 * Floating top chrome overlay for Home (Compact Phone / Compact Landscape) and Desktop/Tablet
 * when the sidebar is open. Non-Home screens on compact phone render their own Large Title
 * header with trailing utility controls so there is no double-header chrome.
 */
@Composable
fun AppleTopOverlayBar(
    isAuthenticated: Boolean,
    language: String,
    showSearchShortcut: Boolean,
    onLanguageToggle: () -> Unit,
    onSettingsClick: () -> Unit,
    onAuthClick: () -> Unit,
    onSearchClick: () -> Unit,
    clearOverMedia: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = KvTheme.colors
    val windowState = LocalWindowState.current
    val horizontalPad = contentHorizontalPadding(windowState)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (clearOverMedia) {
                    Modifier.background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.55f),
                                Color.Transparent
                            )
                        )
                    )
                } else {
                    Modifier
                }
            )
            .statusBarsPadding()
            .padding(horizontal = horizontalPad, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showSearchShortcut) {
                LiquidGlassSurface(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .appleHoverable(RoundedCornerShape(22.dp))
                        .clickable(role = Role.Button, onClick = onSearchClick),
                    shape = RoundedCornerShape(22.dp),
                    clearVariant = clearOverMedia,
                    elevation = 10.dp
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = if (clearOverMedia) Color.White else colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (language == "vi") "Tìm kiếm phim..." else "Search movies...",
                            color = if (clearOverMedia) Color.White.copy(alpha = 0.85f) else colors.textSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 14.sp
                        )
                        if (windowState.isDesktop) {
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "⌘K",
                                color = if (clearOverMedia) Color.White.copy(alpha = 0.6f) else colors.textMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            TopUtilityCluster(
                isAuthenticated = isAuthenticated,
                language = language,
                clearOverMedia = clearOverMedia,
                onLanguageToggle = onLanguageToggle,
                onSettingsClick = onSettingsClick,
                onAuthClick = onAuthClick
            )
        }
    }
}

@Composable
fun TopUtilityCluster(
    isAuthenticated: Boolean,
    language: String,
    clearOverMedia: Boolean = false,
    onLanguageToggle: () -> Unit,
    onSettingsClick: () -> Unit,
    onAuthClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KvTheme.colors
    val labelTint = if (clearOverMedia) Color.White else colors.textPrimary

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .heightIn(min = 44.dp)
                .appleHoverable(RoundedCornerShape(22.dp))
                .clickable(
                    role = Role.Button,
                    onClickLabel = if (language == "vi") "Đổi ngôn ngữ" else "Switch language",
                    onClick = onLanguageToggle
                ),
            shape = RoundedCornerShape(22.dp),
            clearVariant = clearOverMedia,
            elevation = if (clearOverMedia) 6.dp else 10.dp
        ) {
            Box(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (language == "vi") "VI" else "EN",
                    color = labelTint,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        AppleGlassIconButton(
            onClick = onSettingsClick,
            icon = Icons.Rounded.Settings,
            contentDescription = if (language == "vi") "Cài đặt" else "Settings",
            tint = labelTint,
            clearVariant = clearOverMedia
        )

        if (isAuthenticated) {
            AppleGlassIconButton(
                onClick = onAuthClick,
                icon = Icons.Rounded.Person,
                contentDescription = if (language == "vi") "Tài khoản" else "Account",
                tint = if (clearOverMedia) colors.accent else colors.accentText,
                clearVariant = clearOverMedia
            )
        } else {
            LiquidGlassSurface(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .appleHoverable(RoundedCornerShape(22.dp))
                    .clickable(role = Role.Button, onClick = onAuthClick),
                shape = RoundedCornerShape(22.dp),
                clearVariant = clearOverMedia,
                elevation = if (clearOverMedia) 6.dp else 10.dp
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .padding(horizontal = 15.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (language == "vi") "Đăng nhập" else "Sign In",
                        color = labelTint,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
