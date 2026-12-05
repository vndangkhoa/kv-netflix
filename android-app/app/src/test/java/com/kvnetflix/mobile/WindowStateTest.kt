package com.kvnetflix.mobile

import com.kvnetflix.mobile.ui.adaptive.DeviceFormFactor
import com.kvnetflix.mobile.ui.adaptive.FoldPosture
import com.kvnetflix.mobile.ui.adaptive.NavigationChromeMode
import com.kvnetflix.mobile.ui.adaptive.WidthClass
import com.kvnetflix.mobile.ui.adaptive.computeWindowState
import com.kvnetflix.mobile.ui.components.posterGridColumnCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowStateTest {

    @Test
    fun compactPhoneUsesFloatingBottomBarAndTwoPosterColumns() {
        val state = computeWindowState(widthDp = 390, heightDp = 844)
        assertTrue(state.isCompact)
        assertEquals(WidthClass.Compact, state.widthClass)
        assertEquals(DeviceFormFactor.CompactPhone, state.formFactor)
        assertEquals(NavigationChromeMode.FloatingBottomTabBar, state.navigationChromeMode)
        assertFalse(state.useNavigationRail)
        assertFalse(state.isFoldablePortraitWatch)
        assertFalse(state.isLandscapeTwoPaneWatch)
        assertEquals(2, posterGridColumnCount(state))
    }

    @Test
    fun compactLandscapeUsesVerticalRailAndFourPosterColumns() {
        val state = computeWindowState(widthDp = 844, heightDp = 390)
        assertEquals(DeviceFormFactor.CompactLandscape, state.formFactor)
        assertEquals(NavigationChromeMode.VerticalRail, state.navigationChromeMode)
        assertTrue(state.isShortLandscape)
        assertTrue(state.useNavigationRail)
        assertEquals(4, posterGridColumnCount(state))
    }

    @Test
    fun foldablePortraitUsesTopTabBarWithSidebarToggleAndFourColumns() {
        val state = computeWindowState(widthDp = 736, heightDp = 883)
        assertEquals(WidthClass.Medium, state.widthClass)
        assertEquals(DeviceFormFactor.FoldablePortrait, state.formFactor)
        assertEquals(NavigationChromeMode.TopTabBarWithSidebarToggle, state.navigationChromeMode)
        assertFalse(state.isLandscape)
        assertFalse(state.useNavigationRail)
        assertTrue(state.isFoldablePortraitWatch)
        assertFalse(state.isLandscapeTwoPaneWatch)
        assertEquals(4, posterGridColumnCount(state))
    }

    @Test
    fun foldableLandscapeTabletSizeEnablesCollapsibleSidebar() {
        val state = computeWindowState(widthDp = 883, heightDp = 736)
        assertEquals(WidthClass.Expanded, state.widthClass)
        assertEquals(DeviceFormFactor.Tablet, state.formFactor)
        assertEquals(NavigationChromeMode.CollapsibleSidebar, state.navigationChromeMode)
        assertTrue(state.isLandscape)
        assertTrue(state.isTablet)
        assertTrue(state.useNavigationRail)
        assertTrue(state.isLandscapeTwoPaneWatch)
        assertEquals(3, posterGridColumnCount(state, sidebarVisible = true))
        assertEquals(4, posterGridColumnCount(state, sidebarVisible = false))
    }

    @Test
    fun largeTabletLandscapeEnablesSidebarAndAdaptsPosterColumns() {
        val state = computeWindowState(widthDp = 1138, heightDp = 711)
        assertEquals(WidthClass.Expanded, state.widthClass)
        assertEquals(DeviceFormFactor.Tablet, state.formFactor)
        assertEquals(NavigationChromeMode.CollapsibleSidebar, state.navigationChromeMode)
        assertTrue(state.isTablet)
        assertTrue(state.useNavigationRail)
        assertTrue(state.isLandscapeTwoPaneWatch)
        assertEquals(4, posterGridColumnCount(state, sidebarVisible = true))
        assertEquals(5, posterGridColumnCount(state, sidebarVisible = false))
    }

    @Test
    fun desktopWindowEnablesDesktopFormFactorAndFiveToSixColumns() {
        val state = computeWindowState(widthDp = 1440, heightDp = 900)
        assertEquals(DeviceFormFactor.Desktop, state.formFactor)
        assertEquals(NavigationChromeMode.CollapsibleSidebar, state.navigationChromeMode)
        assertTrue(state.isDesktop)
        assertTrue(state.useNavigationRail)
        assertEquals(5, posterGridColumnCount(state, sidebarVisible = true))
        assertEquals(6, posterGridColumnCount(state, sidebarVisible = false))
    }

    @Test
    fun tabletopPostureCapturesHorizontalHingeMetrics() {
        val state = computeWindowState(
            widthDp = 883,
            heightDp = 736,
            isHalfOpened = true,
            isHorizontalHinge = true,
            hingeTopDp = 360f,
            hingeHeightDp = 12f
        )
        assertTrue(state.isTabletop)
        assertEquals(DeviceFormFactor.Tabletop, state.formFactor)
        assertEquals(FoldPosture.Tabletop, state.foldPosture)
        assertEquals(360f, state.hingeTopDp, 0.01f)
        assertEquals(12f, state.hingeHeightDp, 0.01f)
    }

    @Test
    fun bookPostureUsesEvenColumnsAndTwoPaneWatch() {
        val state = computeWindowState(
            widthDp = 736,
            heightDp = 883,
            isHalfOpened = true,
            isHorizontalHinge = false,
            hingeStartDp = 368f,
            hingeWidthDp = 8f
        )
        assertTrue(state.isBook)
        assertEquals(DeviceFormFactor.FoldableBook, state.formFactor)
        assertEquals(FoldPosture.Book, state.foldPosture)
        assertTrue(state.isLandscapeTwoPaneWatch)
        assertFalse(state.isFoldablePortraitWatch)
        assertEquals(368f, state.hingeStartDp, 0.01f)
        assertEquals(8f, state.hingeWidthDp, 0.01f)
        assertEquals(0, posterGridColumnCount(state) % 2)
    }
}
