package com.kvnetflix.mobile.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvnetflix.mobile.data.model.UserProfile
import com.kvnetflix.mobile.ui.adaptive.LocalWindowState
import com.kvnetflix.mobile.ui.theme.KvTheme

data class KvNavItem(
    val index: Int,
    val tabKey: String,
    val labelEn: String,
    val labelVi: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    fun label(language: String): String = if (language == "vi") labelVi else labelEn
}

val kvNavItems = listOf(
    KvNavItem(
        index = 0,
        tabKey = "home",
        labelEn = "Home",
        labelVi = "Trang chủ",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home
    ),
    KvNavItem(
        index = 1,
        tabKey = "phim-le",
        labelEn = "Movies",
        labelVi = "Phim lẻ",
        selectedIcon = Icons.Rounded.Movie,
        unselectedIcon = Icons.Outlined.Movie
    ),
    KvNavItem(
        index = 2,
        tabKey = "phim-bo",
        labelEn = "Series",
        labelVi = "Phim bộ",
        selectedIcon = Icons.Rounded.Tv,
        unselectedIcon = Icons.Outlined.Tv
    ),
    KvNavItem(
        index = 3,
        tabKey = "my-list",
        labelEn = "Library",
        labelVi = "Thư viện",
        selectedIcon = Icons.Rounded.Bookmarks,
        unselectedIcon = Icons.Outlined.Bookmarks
    ),
    KvNavItem(
        index = 4,
        tabKey = "search",
        labelEn = "Search",
        labelVi = "Tìm kiếm",
        selectedIcon = Icons.Rounded.Search,
        unselectedIcon = Icons.Outlined.Search
    )
)

private val sidebarGenres = listOf(
    Triple("hanh-dong", "Action", "Hành Động"),
    Triple("tinh-cam", "Romance", "Tình Cảm"),
    Triple("vien-tuong", "Sci-Fi", "Viễn Tưởng"),
    Triple("hoat-hinh", "Animation", "Hoạt Hình"),
    Triple("han-quoc", "K-Drama", "K-Drama"),
    Triple("trung-quoc", "C-Drama", "C-Drama")
)

/**
 * Compact Phone Floating Liquid Glass Bottom Tab Bar (Apple TV iOS style):
 * Capsule holding [Home | Movies | Series | Library] + detached Search Orb on the trailing side.
 */
@Composable
fun FloatingGlassBottomTabBar(
    selectedTabIndex: Int,
    onTabSelected: (String) -> Unit,
    language: String = "vi",
    modifier: Modifier = Modifier
) {
    val colors = KvTheme.colors
    val primaryTabs = remember { kvNavItems.take(4) }
    val searchItem = kvNavItems[4]
    val searchSelected = selectedTabIndex == searchItem.index

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        colors.bgPrimary.copy(alpha = 0.55f),
                        colors.bgPrimary.copy(alpha = 0.90f)
                    )
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidGlassSurface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(32.dp),
                elevation = 16.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    primaryTabs.forEach { item ->
                        val isSelected = selectedTabIndex == item.index
                        val pillColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                if (colors.isDark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.08f)
                            } else {
                                Color.Transparent
                            },
                            animationSpec = tween(160),
                            label = "BottomTabPill"
                        )
                        val tintColor = if (isSelected) colors.accentText else colors.textSecondary
                        val label = item.label(language)

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .clip(RoundedCornerShape(26.dp))
                                .background(pillColor)
                                .semantics { this.selected = isSelected }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = { onTabSelected(item.tabKey) }
                                )
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = label,
                                tint = tintColor,
                                modifier = Modifier.size(21.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = label,
                                color = tintColor,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Detached circular Search Orb per iOS Liquid Glass Tab Bar pattern
            LiquidGlassSurface(
                modifier = Modifier
                    .size(60.dp)
                    .appleHoverable(CircleShape)
                    .then(
                        if (searchSelected) {
                            Modifier.border(1.5.dp, colors.accent, CircleShape)
                        } else {
                            Modifier
                        }
                    )
                    .semantics { this.selected = searchSelected }
                    .clickable(
                        role = Role.Tab,
                        onClickLabel = searchItem.label(language),
                        onClick = { onTabSelected(searchItem.tabKey) }
                    ),
                shape = CircleShape,
                elevation = 16.dp
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .background(if (searchSelected) colors.accentBg else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (searchSelected) searchItem.selectedIcon else searchItem.unselectedIcon,
                        contentDescription = searchItem.label(language),
                        tint = if (searchSelected) colors.accentText else colors.textPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

/**
 * Foldable / Tablet Top Floating Liquid Glass Tab Bar (iPadOS style) with optional Sidebar toggle.
 */
@Composable
fun FloatingGlassTopTabBar(
    selectedTabIndex: Int,
    onTabSelected: (String) -> Unit,
    language: String,
    showSidebarToggle: Boolean,
    onToggleSidebar: () -> Unit,
    onSettingsClick: () -> Unit,
    onAuthClick: () -> Unit,
    isAuthenticated: Boolean,
    onLanguageToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KvTheme.colors
    val windowState = LocalWindowState.current
    val compactTopTabs = windowState.widthDp < 740

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showSidebarToggle) {
            AppleGlassIconButton(
                onClick = onToggleSidebar,
                icon = Icons.AutoMirrored.Rounded.ViewSidebar,
                contentDescription = if (language == "vi") "Mở thanh bên" else "Toggle sidebar"
            )
        } else {
            Spacer(modifier = Modifier.width(44.dp))
        }

        LiquidGlassSurface(
            modifier = Modifier.padding(horizontal = 8.dp),
            shape = RoundedCornerShape(28.dp),
            elevation = 14.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                kvNavItems.forEach { item ->
                    val isSelected = selectedTabIndex == item.index
                    val pillColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = tween(160),
                        label = "TopTabPill"
                    )
                    val tint = if (isSelected) colors.accentText else colors.textSecondary
                    val label = item.label(language)

                    Row(
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(pillColor)
                            .appleHoverable(RoundedCornerShape(22.dp))
                            .semantics { this.selected = isSelected }
                            .clickable(role = Role.Tab) { onTabSelected(item.tabKey) }
                            .padding(horizontal = if (compactTopTabs) 10.dp else 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = label,
                            tint = tint,
                            modifier = Modifier.size(18.dp)
                        )
                        if (!compactTopTabs || isSelected) {
                            Text(
                                text = label,
                                color = tint,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!compactTopTabs) {
                LiquidGlassSurface(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .appleHoverable(RoundedCornerShape(22.dp))
                        .clickable(role = Role.Button, onClick = onLanguageToggle),
                    shape = RoundedCornerShape(22.dp),
                    elevation = 10.dp
                ) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (language == "vi") "VI" else "EN",
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            AppleGlassIconButton(
                onClick = onSettingsClick,
                icon = Icons.Rounded.Settings,
                contentDescription = if (language == "vi") "Cài đặt" else "Settings"
            )
            if (isAuthenticated || !compactTopTabs) {
                AppleGlassIconButton(
                    onClick = onAuthClick,
                    icon = Icons.Rounded.Person,
                    contentDescription = if (language == "vi") "Tài khoản" else "Account",
                    tint = if (isAuthenticated) colors.accentText else colors.textPrimary
                )
            }
        }
    }
}

/**
 * Compact Landscape / Folded Outer Display Vertical Leading Rail
 * per Apple HIG (designing-for-iphone-duo.md › Vertical controls).
 */
@Composable
fun KvNavigationRail(
    selectedTabIndex: Int,
    onTabSelected: (String) -> Unit,
    language: String = "vi",
    onSettingsClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = KvTheme.colors

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxHeight()
            .windowInsetsPadding(
                WindowInsets.systemBars.only(
                    WindowInsetsSides.Start + WindowInsetsSides.Top + WindowInsetsSides.Bottom
                )
            )
            .padding(start = 8.dp, top = 8.dp, bottom = 8.dp)
            .width(VerticalRailWidthDp.dp),
        shape = RoundedCornerShape(22.dp),
        elevation = 12.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            kvNavItems.forEach { item ->
                val isSelected = selectedTabIndex == item.index
                val tint = if (isSelected) colors.accentText else colors.textSecondary
                val pillBg = if (isSelected) colors.accentBg else Color.Transparent
                val label = item.label(language)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(pillBg)
                        .appleHoverable(RoundedCornerShape(14.dp))
                        .semantics { this.selected = isSelected }
                        .clickable(role = Role.Tab) { onTabSelected(item.tabKey) }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = label,
                        color = tint,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            AppleGlassIconButton(
                onClick = onSettingsClick,
                icon = Icons.Rounded.Settings,
                contentDescription = if (language == "vi") "Cài đặt" else "Settings",
                size = 44.dp
            )
        }
    }
}

/**
 * Floating Inset Translucent Sidebar for Tablet (>= 840dp) and Desktop (>= 1200dp),
 * and slide-over drawer for Foldable Portrait.
 * Follows sidebars.md: max 2 hierarchy levels, collapsible, no critical actions pinned to bottom edge.
 */
@Composable
fun AppleAdaptiveSidebar(
    selectedTabIndex: Int,
    currentCategory: String?,
    isAuthenticated: Boolean,
    userProfile: UserProfile?,
    language: String,
    onTabSelected: (String) -> Unit,
    onGenreSelected: (String) -> Unit,
    onLanguageToggle: () -> Unit,
    onSettingsClick: () -> Unit,
    onAuthClick: () -> Unit,
    onCollapseSidebar: () -> Unit,
    isSettingsActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = KvTheme.colors
    val windowState = LocalWindowState.current
    val sidebarWidth = if (windowState.isDesktop) SidebarWidthDesktopDp.dp else SidebarWidthTabletDp.dp
    var genresExpanded by rememberSaveable { mutableStateOf(true) }

    LiquidGlassSurface(
        modifier = modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = SidebarOuterMarginDp.dp, top = SidebarOuterMarginDp.dp, bottom = SidebarOuterMarginDp.dp)
            .width(sidebarWidth)
            .fillMaxHeight(),
        shape = RoundedCornerShape(22.dp),
        elevation = 16.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(12.dp)
        ) {
            // Top bar: refined wordmark + collapse sidebar toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 2.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "KV Cinema",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "StreamFlow",
                        color = colors.accentText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .appleHoverable(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = if (language == "vi") "Thu gọn thanh bên" else "Hide sidebar",
                            onClick = onCollapseSidebar
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ViewSidebar,
                        contentDescription = if (language == "vi") "Thu gọn thanh bên" else "Hide sidebar",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
            Spacer(modifier = Modifier.height(10.dp))

            // Scrollable navigation body (keeps preferences inside flow, never clipped at bottom edge)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                kvNavItems.forEach { item ->
                    val isSelected = !isSettingsActive && selectedTabIndex == item.index &&
                        (item.tabKey != "home" || currentCategory == null)
                    SidebarNavRow(
                        label = item.label(language),
                        icon = if (isSelected) item.selectedIcon else item.unselectedIcon,
                        selected = isSelected,
                        onClick = { onTabSelected(item.tabKey) }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Level 1 group: Genres with disclosure control (Level 2 items inside)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .appleHoverable(RoundedCornerShape(10.dp))
                        .clickable { genresExpanded = !genresExpanded }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = (if (language == "vi") "Thể loại" else "Genres").uppercase(),
                        color = colors.textMuted,
                        style = MaterialTheme.typography.labelMedium,
                        letterSpacing = 0.6.sp
                    )
                    Icon(
                        imageVector = if (genresExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                AnimatedVisibility(
                    visible = genresExpanded,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        sidebarGenres.forEach { (slug, en, vi) ->
                            val isSelected = !isSettingsActive && currentCategory == slug
                            SidebarNavRow(
                                label = if (language == "vi") vi else en,
                                icon = null,
                                selected = isSelected,
                                indented = true,
                                onClick = { onGenreSelected(slug) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = (if (language == "vi") "Tùy chọn" else "Preferences").uppercase(),
                    color = colors.textMuted,
                    style = MaterialTheme.typography.labelMedium,
                    letterSpacing = 0.6.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )

                SidebarNavRow(
                    label = if (language == "vi") "Ngôn ngữ: Tiếng Việt" else "Language: English",
                    icon = Icons.Rounded.Language,
                    selected = false,
                    onClick = onLanguageToggle
                )
                SidebarNavRow(
                    label = if (language == "vi") "Cài đặt" else "Settings",
                    icon = Icons.Rounded.Settings,
                    selected = isSettingsActive,
                    onClick = onSettingsClick
                )
                SidebarNavRow(
                    label = if (isAuthenticated && userProfile != null) {
                        userProfile.name
                    } else if (language == "vi") {
                        "Đăng nhập"
                    } else {
                        "Sign In"
                    },
                    icon = Icons.Rounded.Person,
                    selected = false,
                    accentBadge = isAuthenticated,
                    onClick = onAuthClick
                )
            }
        }
    }
}

@Composable
private fun SidebarNavRow(
    label: String,
    icon: ImageVector?,
    selected: Boolean,
    indented: Boolean = false,
    accentBadge: Boolean = false,
    onClick: () -> Unit
) {
    val colors = KvTheme.colors
    val bgColor = if (selected) {
        if (colors.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)
    } else {
        Color.Transparent
    }
    val textColor = when {
        selected -> colors.textPrimary
        else -> colors.textSecondary
    }
    val iconColor = when {
        selected || accentBadge -> colors.accentText
        else -> colors.textSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .appleHoverable(RoundedCornerShape(12.dp))
            .semantics { this.selected = selected }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(
                start = if (indented) 18.dp else 10.dp,
                end = 10.dp,
                top = 8.dp,
                bottom = 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
        }
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected && indented) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.accentText,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Legacy-compatible alias so any remaining references compile cleanly while using the new design.
 */
@Composable
fun BottomTabBar(
    selectedTabIndex: Int,
    onTabSelected: (String) -> Unit,
    language: String = "vi",
    modifier: Modifier = Modifier
) {
    FloatingGlassBottomTabBar(
        selectedTabIndex = selectedTabIndex,
        onTabSelected = onTabSelected,
        language = language,
        modifier = modifier
    )
}
