package com.kvnetflix.mobile.ui.adaptive

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import kotlinx.coroutines.CancellationException

/**
 * Material window width classes (Compact < 600dp, Medium 600-839dp, Expanded >= 840dp).
 * Layouts key off the *window* width, not the device type, so foldables
 * (fold/unfold), split-screen, tablets, and desktop windows all re-lay out live.
 */
enum class WidthClass {
    Compact, Medium, Expanded;

    val isCompact get() = this == Compact
    val isWide get() = this != Compact

    companion object {
        fun forWidthDp(dp: Int): WidthClass = when {
            dp < 600 -> Compact
            dp < 840 -> Medium
            else -> Expanded
        }
    }
}

enum class FoldPosture { Flat, Tabletop, Book }

enum class DeviceFormFactor {
    CompactPhone,
    CompactLandscape,
    FoldablePortrait,
    FoldableBook,
    Tabletop,
    Tablet,
    Desktop
}

enum class NavigationChromeMode {
    FloatingBottomTabBar,
    VerticalRail,
    TopTabBarWithSidebarToggle,
    CollapsibleSidebar
}

data class ChromePadding(
    val top: Dp = 0.dp,
    val bottom: Dp = 0.dp
)

val LocalChromePadding = compositionLocalOf { ChromePadding() }

data class WindowState(
    val widthClass: WidthClass = WidthClass.Compact,
    val widthDp: Int = 360,
    val heightDp: Int = 640,
    val foldPosture: FoldPosture = FoldPosture.Flat,
    val hingeTopDp: Float = 0f,
    val hingeHeightDp: Float = 0f,
    val hingeStartDp: Float = 0f,
    val hingeWidthDp: Float = 0f,
    val formFactor: DeviceFormFactor = DeviceFormFactor.CompactPhone,
    val navigationChromeMode: NavigationChromeMode = NavigationChromeMode.FloatingBottomTabBar
) {
    val isCompact get() = widthClass.isCompact
    val isWide get() = widthClass.isWide
    val isLandscape get() = widthDp > heightDp
    val isTabletop get() = foldPosture == FoldPosture.Tabletop
    val isBook get() = foldPosture == FoldPosture.Book
    val isDesktop get() = widthDp >= 1200
    val isTablet get() = widthDp in 840..1199
    val isShortLandscape get() = isLandscape && heightDp < 500
    val useNavigationRail get() =
        navigationChromeMode == NavigationChromeMode.VerticalRail ||
            navigationChromeMode == NavigationChromeMode.CollapsibleSidebar
    val isFoldablePortraitWatch get() = isWide && !isLandscape && !isBook
    val isLandscapeTwoPaneWatch get() = (isWide && isLandscape) || isBook
}

/** Current window width class. Provided once in MainActivity via [ProvideWidthClass]. */
val LocalWidthClass = compositionLocalOf { WidthClass.Compact }

/** Full responsive window & fold posture state. Provided via [ProvideWidthClass]. */
val LocalWindowState = compositionLocalOf { WindowState() }

/** Max readable content width on very large windows (centre content beyond this). */
const val MaxContentWidthDp = 1280

/** Pure calculation so unit tests can verify breakpoints, form factors, and fold postures without Android runtime. */
fun computeWindowState(
    widthDp: Int,
    heightDp: Int,
    isHalfOpened: Boolean = false,
    isHorizontalHinge: Boolean = false,
    hingeTopDp: Float = 0f,
    hingeHeightDp: Float = 0f,
    hingeStartDp: Float = 0f,
    hingeWidthDp: Float = 0f
): WindowState {
    val posture = when {
        !isHalfOpened -> FoldPosture.Flat
        isHorizontalHinge -> FoldPosture.Tabletop
        else -> FoldPosture.Book
    }
    val isLandscape = widthDp > heightDp
    val formFactor = when {
        posture == FoldPosture.Tabletop -> DeviceFormFactor.Tabletop
        posture == FoldPosture.Book -> DeviceFormFactor.FoldableBook
        isLandscape && heightDp < 500 -> DeviceFormFactor.CompactLandscape
        widthDp >= 1200 -> DeviceFormFactor.Desktop
        widthDp >= 840 -> DeviceFormFactor.Tablet
        widthDp >= 600 -> DeviceFormFactor.FoldablePortrait
        else -> DeviceFormFactor.CompactPhone
    }
    val chromeMode = when (formFactor) {
        DeviceFormFactor.CompactPhone -> NavigationChromeMode.FloatingBottomTabBar
        DeviceFormFactor.CompactLandscape -> NavigationChromeMode.VerticalRail
        DeviceFormFactor.FoldablePortrait,
        DeviceFormFactor.FoldableBook,
        DeviceFormFactor.Tabletop -> NavigationChromeMode.TopTabBarWithSidebarToggle
        DeviceFormFactor.Tablet,
        DeviceFormFactor.Desktop -> NavigationChromeMode.CollapsibleSidebar
    }
    return WindowState(
        widthClass = WidthClass.forWidthDp(widthDp),
        widthDp = widthDp,
        heightDp = heightDp,
        foldPosture = posture,
        hingeTopDp = if (posture == FoldPosture.Tabletop) hingeTopDp else 0f,
        hingeHeightDp = if (posture == FoldPosture.Tabletop) hingeHeightDp else 0f,
        hingeStartDp = if (posture == FoldPosture.Book) hingeStartDp else 0f,
        hingeWidthDp = if (posture == FoldPosture.Book) hingeWidthDp else 0f,
        formFactor = formFactor,
        navigationChromeMode = chromeMode
    )
}

private data class RawFoldInfo(
    val isHalfOpened: Boolean = false,
    val isHorizontalHinge: Boolean = false,
    val leftPx: Int = 0,
    val topPx: Int = 0,
    val widthPx: Int = 0,
    val heightPx: Int = 0
)

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun ProvideWidthClass(content: @Composable () -> Unit) {
    val config = LocalConfiguration.current
    val widthDp = config.screenWidthDp
    val heightDp = config.screenHeightDp
    val density = LocalDensity.current.density.coerceAtLeast(1f)
    val activity = LocalContext.current.findActivity()
    var rawFold by remember(activity) { mutableStateOf(RawFoldInfo()) }

    LaunchedEffect(activity) {
        if (activity == null) return@LaunchedEffect
        try {
            WindowInfoTracker.getOrCreate(activity)
                .windowLayoutInfo(activity)
                .collect { layoutInfo ->
                    val feature = layoutInfo.displayFeatures
                        .filterIsInstance<FoldingFeature>()
                        .firstOrNull()
                    rawFold = if (feature != null) {
                        RawFoldInfo(
                            isHalfOpened = feature.state == FoldingFeature.State.HALF_OPENED,
                            isHorizontalHinge = feature.orientation == FoldingFeature.Orientation.HORIZONTAL,
                            leftPx = feature.bounds.left,
                            topPx = feature.bounds.top,
                            widthPx = feature.bounds.width(),
                            heightPx = feature.bounds.height()
                        )
                    } else {
                        RawFoldInfo()
                    }
                }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            rawFold = RawFoldInfo()
        }
    }

    val state = remember(widthDp, heightDp, rawFold, density) {
        computeWindowState(
            widthDp = widthDp,
            heightDp = heightDp,
            isHalfOpened = rawFold.isHalfOpened,
            isHorizontalHinge = rawFold.isHorizontalHinge,
            hingeTopDp = rawFold.topPx / density,
            hingeHeightDp = rawFold.heightPx / density,
            hingeStartDp = rawFold.leftPx / density,
            hingeWidthDp = rawFold.widthPx / density
        )
    }

    CompositionLocalProvider(
        LocalWidthClass provides state.widthClass,
        LocalWindowState provides state
    ) {
        content()
    }
}
