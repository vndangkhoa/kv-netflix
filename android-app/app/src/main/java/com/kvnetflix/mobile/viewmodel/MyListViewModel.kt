package com.kvnetflix.mobile.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kvnetflix.mobile.data.api.ApiClient
import com.kvnetflix.mobile.data.model.Movie
import com.kvnetflix.mobile.data.repository.MovieRepository
import com.kvnetflix.mobile.data.repository.UserDataRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

data class MyListUiState(
    val savedMovies: List<Movie> = emptyList(),
    val watchHistory: List<Movie> = emptyList(),
    val exploreMovies: List<Movie> = emptyList(),
    val isLoadingExplore: Boolean = false
)

class MyListViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val EXPLORE_CACHE_TTL_MS = 5 * 60 * 1000L
    }

    private val userRepo = UserDataRepository(application)
    private val movieRepo = MovieRepository()
    private val _uiState = MutableStateFlow(MyListUiState())
    val uiState: StateFlow<MyListUiState> = _uiState

    private var cachedServerUrl: String = ApiClient.baseUrl
    private var exploreLoadedAtMs: Long = 0L

    init {
        viewModelScope.launch {
            userRepo.myList.collectLatest { list ->
                _uiState.value = _uiState.value.copy(savedMovies = list)
            }
        }
        viewModelScope.launch {
            userRepo.watchHistory.collectLatest { history ->
                _uiState.value = _uiState.value.copy(watchHistory = history)
            }
        }
        loadExplore()
    }

    fun onServerUrlChanged(url: String) {
        val normalized = if (url.endsWith("/")) url else "$url/"
        if (normalized == cachedServerUrl) return
        cachedServerUrl = normalized
        exploreLoadedAtMs = 0L
        _uiState.value = _uiState.value.copy(exploreMovies = emptyList(), isLoadingExplore = false)
        loadExplore(forceRefresh = true)
    }

    fun loadExplore(forceRefresh: Boolean = false) {
        val now = System.currentTimeMillis()
        val current = _uiState.value
        if (!forceRefresh &&
            ApiClient.baseUrl == cachedServerUrl &&
            current.exploreMovies.isNotEmpty() &&
            now - exploreLoadedAtMs < EXPLORE_CACHE_TTL_MS
        ) {
            return
        }

        viewModelScope.launch {
            val showSpinner = current.exploreMovies.isEmpty()
            if (showSpinner) {
                _uiState.value = _uiState.value.copy(isLoadingExplore = true)
            }
            try {
                val movies = movieRepo.exploreMovies()
                cachedServerUrl = ApiClient.baseUrl
                exploreLoadedAtMs = System.currentTimeMillis()
                _uiState.value = _uiState.value.copy(
                    exploreMovies = movies,
                    isLoadingExplore = false
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoadingExplore = false)
            }
        }
    }

    fun removeFromMyList(slug: String) {
        viewModelScope.launch { userRepo.removeFromMyList(slug) }
    }

    fun removeFromHistory(slug: String) {
        viewModelScope.launch {
            userRepo.addToHistory(Movie(slug = slug, title = "", thumbnail = "", category = ""))
        }
    }
}
