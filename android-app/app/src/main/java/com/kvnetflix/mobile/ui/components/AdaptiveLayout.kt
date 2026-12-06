package com.kvnetflix.mobile.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kvnetflix.mobile.ui.adaptive.DeviceFormFactor
import com.kvnetflix.mobile.ui.adaptive.LocalWidthClass
import com.kvnetflix.mobile.ui.adaptive.LocalWindowState
import com.kvnetflix.mobile.ui.adaptive.NavigationChromeMode
import com.kvnetflix.mobile.ui.adaptive.WindowState

/** Narrower cap for text-heavy screens (settings, account). */
const val MaxReadableWidthDp = 680

/** Floating sidebar widths for Tablet and Desktop. */
const val SidebarWidthTabletDp = 252
const val SidebarWidthDesktopDp = 264
const val SidebarOuterMarginDp = 12

/** Compact landscape rail width. */
const val VerticalRailWidthDp = 76
const val NavRailWidthDp = VerticalRailWidthDp

/** Clearance reserved for floating Liquid Glass navigation bars. */
const val FloatingBottomBarClearanceDp = 104
const val FloatingTopBarClearanceDp = 76

/** Horizontal content padding + grid gutter used by dense wide grids. */
const val WideGridPaddingDp = 24
const val WideGridSpacingDp = 14

/** Grid content may grow wider than the default centred cap so cards fill their columns. */
const val MaxGridContentWidthDp = 2400

/** Tracks whether the collapsible sidebar is currently expanded in Tablet/Desktop mode. */
val LocalSidebarExpanded = compositionLocalOf { false }

/** Width available to content (minus sidebar/rail when shown) and horizontal padding. */
private fun availableGridWidthDp(windowWidthDp: Int, chromeWidthDp: Int, hPadDp: Int): Int =
    (windowWidthDp - chromeWidthDp - 2 * hPadDp).coerceAtLeast(320)

/**
 * Column count for poster grids across all form factors:
 * - Compact phone (< 600dp): 2 columns
 * - Compact landscape (short phone / folded outer landscape): 4 columns
 * - Foldable Book (vertical hinge): always EVEN (2 or 4) so cards never straddle the fold
 * - Foldable Portrait (600-839dp): 3-4 columns
 * - Tablet (840-1199dp): 3-5 columns depending on sidebar state
 * - Desktop (>= 1200dp): 5-6 columns
 */
fun posterGridColumnCount(
    windowState: WindowState,
    sidebarVisible: Boolean = windowState.navigationChromeMode == NavigationChromeMode.CollapsibleSidebar
): Int = when (windowState.formFactor) {
    DeviceFormFactor.CompactPhone -> 2
    DeviceFormFactor.CompactLandscape -> 4
    DeviceFormFactor.FoldableBook -> if (windowState.widthDp >= 720) 4 else 2
    DeviceFormFactor.FoldablePortrait,
    DeviceFormFactor.Tabletop -> if (windowState.widthDp < 700) 3 else 4
    DeviceFormFactor.Tablet -> {
        val chrome = if (sidebarVisible) SidebarWidthTabletDp + SidebarOuterMarginDp * 2 else 0
        val avail = availableGridWidthDp(windowState.widthDp, chrome, 28)
        (avail / 168f).toInt().coerceIn(3, 5)
    }
    DeviceFormFactor.Desktop -> {
        val chrome = if (sidebarVisible) SidebarWidthDesktopDp + SidebarOuterMarginDp * 2 else 0
        val avail = availableGridWidthDp(windowState.widthDp, chrome, 32)
        (avail / 190f).toInt().coerceIn(5, 6)
    }
}

/** [GridCells] for poster grids, tuned to the current window state and sidebar visibility. */
@Composable
fun rememberPosterGridCells(): GridCells {
    val windowState = LocalWindowState.current
    val sidebarExpanded = LocalSidebarExpanded.current
    val sidebarVisible = windowState.navigationChromeMode == NavigationChromeMode.CollapsibleSidebar && sidebarExpanded
    return remember(windowState.formFactor, windowState.widthDp, sidebarVisible) {
        GridCells.Fixed(posterGridColumnCount(windowState, sidebarVisible))
    }
}

/** Adaptive horizontal padding per form factor. */
fun contentHorizontalPadding(windowState: WindowState): Dp = when (windowState.formFactor) {
    DeviceFormFactor.CompactPhone,
    DeviceFormFactor.CompactLandscape -> 16.dp
    DeviceFormFactor.FoldablePortrait,
    DeviceFormFactor.FoldableBook,
    DeviceFormFactor.Tabletop -> 24.dp
    DeviceFormFactor.Tablet -> 28.dp
    DeviceFormFactor.Desktop -> 32.dp
}

/** Horizontal gap between grid cells. */
@Composable
fun gridHorizontalSpacing(compact: Dp = 12.dp): Dp =
    if (LocalWidthClass.current.isWide) WideGridSpacingDp.dp else compact

/** Vertical gap between grid rows. */
@Composable
fun gridVerticalSpacing(compact: Dp = 16.dp): Dp =
    if (LocalWidthClass.current.isWide) 18.dp else compact

/**
 * Fills the available space but caps the content at [maxWidth] and centres it
 * horizontally (TopCenter) so grids/lists don't stretch endlessly on huge windows.
 */
@Composable
fun CenteredContent(
    modifier: Modifier = Modifier,
    maxWidth: Dp = MaxGridContentWidthDp.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .fillMaxSize(),
            content = content
        )
    }
}
