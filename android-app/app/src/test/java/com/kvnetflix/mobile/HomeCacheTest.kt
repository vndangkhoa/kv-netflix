package com.kvnetflix.mobile

import com.kvnetflix.mobile.data.api.ApiClient
import com.kvnetflix.mobile.data.model.Movie
import com.kvnetflix.mobile.viewmodel.HomeUiState
import com.kvnetflix.mobile.viewmodel.HomeViewModel
import com.kvnetflix.mobile.viewmodel.SortOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCacheTest {

    @Test
    fun apiClientSkipsRebuildWhenBaseUrlIsUnchanged() {
        val prevUrl = ApiClient.baseUrl
        try {
            ApiClient.baseUrl = "https://example.test:8000"
            val firstInstance = ApiClient.api
            ApiClient.baseUrl = "https://example.test:8000/"
            val secondInstance = ApiClient.api
            assertSame(firstInstance, secondInstance)
        } finally {
            ApiClient.baseUrl = prevUrl
        }
    }

    @Test
    fun scrollPositionsPersistIndependentlyPerTabKey() {
        val vm = HomeViewModel(autoLoadGenres = false)
        vm.saveScrollPosition("home", 2, 180)
        vm.saveScrollPosition("phim-le", 14, 420)
        vm.saveScrollPosition("phim-bo", 6, 90)

        assertEquals(2 to 180, vm.getScrollPosition("home"))
        assertEquals(14 to 420, vm.getScrollPosition("phim-le"))
        assertEquals(6 to 90, vm.getScrollPosition("phim-bo"))
        assertEquals(0 to 0, vm.getScrollPosition("hoat-hinh"))

        vm.onServerUrlChanged("https://another-server.example.org")
        assertEquals(0 to 0, vm.getScrollPosition("home"))
        assertEquals(0 to 0, vm.getScrollPosition("phim-le"))
    }

    @Test
    fun sortOptionUpdatesStateDeterministically() {
        val vm = HomeViewModel(autoLoadGenres = false)
        val sample = listOf(
            Movie(slug = "old", title = "Old Movie", year = 2020),
            Movie(slug = "new", title = "New Movie", year = 2026),
            Movie(slug = "mid", title = "Mid Movie", year = 2023)
        )
        val sorted = vm.sortMovies(sample, SortOption.LATEST)
        assertEquals(listOf("new", "mid", "old"), sorted.map { it.slug })

        vm.setSortOption(SortOption.MOST_VIEW)
        assertEquals(SortOption.MOST_VIEW, vm.uiState.value.sortOption)
    }

    @Test
    fun homeStartsLoadingAndIdleServerChangeResetsWithoutHangingSkeleton() {
        assertTrue(HomeUiState().isLoading)

        val vm = HomeViewModel(autoLoadGenres = false)
        vm.saveScrollPosition("home", 3, 240)
        vm.onServerUrlChanged("https://switched-server.example.org")

        assertEquals(0 to 0, vm.getScrollPosition("home"))
        assertFalse(vm.uiState.value.isLoading)
        assertTrue(vm.uiState.value.heroMovies.isEmpty())
    }
}
