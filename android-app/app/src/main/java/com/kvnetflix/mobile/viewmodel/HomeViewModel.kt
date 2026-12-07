package com.kvnetflix.mobile.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvnetflix.mobile.data.api.ApiClient
import com.kvnetflix.mobile.data.model.Category
import com.kvnetflix.mobile.data.model.Movie
import com.kvnetflix.mobile.data.repository.MovieRepository
import com.kvnetflix.mobile.data.repository.UserDataRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class SortOption(val labelEn: String, val labelVi: String) {
    LATEST("Latest", "Mới nhất"),
    MOST_VIEW("Most View", "Xem nhiều"),
    HOT("Hot of the Week", "Hot tuần")
}

data class HomeUiState(
    val heroMovies: List<Movie> = emptyList(),
    val watchedMovies: List<Movie> = emptyList(),
    val myListMovies: List<Movie> = emptyList(),
    val recommendedMovies: List<Movie> = emptyList(),
    val categoryMovies: Map<String, List<Movie>> = emptyMap(),
    val latestMovies: List<Movie> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val currentCategory: String? = null,
    val genres: List<Category> = emptyList(),
    val sortOption: SortOption = SortOption.LATEST,
    val allCategoryMovies: List<Movie> = emptyList(),
    val isLoadingAll: Boolean = false,
    val cachedCategories: Map<String, List<Movie>> = emptyMap(),
    val loadingCategories: Set<String> = emptySet(),
    val categoryErrors: Map<String, String> = emptyMap()
)

class HomeViewModel @JvmOverloads constructor(
    private val autoLoadGenres: Boolean = true
) : ViewModel() {

    companion object {
        private const val CACHE_TTL_MS = 5 * 60 * 1000L
        private const val MAX_CATEGORY_PAGES = 6
    }

    private val repository = MovieRepository()
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState

    private var userRepo: UserDataRepository? = null
    private var cachedServerUrl: String = ApiClient.baseUrl

    private var homeFetchedAtMs: Long = 0L
    private val categoryFetchedAtMs = mutableMapOf<String, Long>()
    private val categoryFullyLoaded = mutableSetOf<String>()
    private val rawCategoryMovies = mutableMapOf<String, List<Movie>>()
    private val scrollPositions = mutableMapOf<String, Pair<Int, Int>>()

    private var homeLoadJob: Job? = null
    private val categoryLoadJobs = mutableMapOf<String, Job>()
    private var hasRequestedLoad: Boolean = false

    private val mainCategories = listOf(
        "phim-le" to "Phim Lẻ",
        "phim-bo" to "Phim Bộ",
        "phim-long-tieng" to "Phim Lồng Tiếng",
        "hoat-hinh" to "Hoạt Hình",
        "tv-shows" to "TV Shows",
        "han-quoc" to "K-drama",
        "trung-quoc" to "C-drama",
        "viet-nam" to "Phim Việt Nam"
    )

    init {
        if (autoLoadGenres) {
            loadGenres()
        }
    }

    fun saveScrollPosition(key: String, index: Int, offset: Int) {
        scrollPositions[key] = index to offset
    }

    fun getScrollPosition(key: String): Pair<Int, Int> {
        return scrollPositions[key] ?: (0 to 0)
    }

    fun onServerUrlChanged(url: String) {
        val normalized = if (url.endsWith("/")) url else "$url/"
        if (normalized == cachedServerUrl) return

        val activeCategory = _uiState.value.currentCategory
        val shouldReload = hasRequestedLoad || homeLoadJob != null || categoryLoadJobs.isNotEmpty()

        cachedServerUrl = normalized
        homeLoadJob?.cancel()
        homeLoadJob = null
        categoryLoadJobs.values.forEach { it.cancel() }
        categoryLoadJobs.clear()

        homeFetchedAtMs = 0L
        categoryFetchedAtMs.clear()
        categoryFullyLoaded.clear()
        rawCategoryMovies.clear()
        scrollPositions.clear()

        _uiState.value = _uiState.value.copy(
            heroMovies = emptyList(),
            recommendedMovies = emptyList(),
            categoryMovies = emptyMap(),
            latestMovies = emptyList(),
            isLoading = shouldReload && activeCategory == null,
            error = null,
            allCategoryMovies = emptyList(),
            isLoadingAll = shouldReload && activeCategory != null,
            cachedCategories = emptyMap(),
            loadingCategories = emptySet(),
            categoryErrors = emptyMap()
        )
        if (autoLoadGenres) {
            loadGenres()
        }
        if (shouldReload) {
            loadHome(category = activeCategory, userRepo = userRepo, forceRefresh = true)
        }
    }

    private fun observeUserData(userRepo: UserDataRepository) {
        viewModelScope.launch {
            userRepo.watchHistory.collect { history ->
                _uiState.value = _uiState.value.copy(watchedMovies = history)
            }
        }
        viewModelScope.launch {
            userRepo.myList.collect { list ->
                _uiState.value = _uiState.value.copy(myListMovies = list)
            }
        }
    }

    internal fun sortMovies(movies: List<Movie>, option: SortOption): List<Movie> {
        return when (option) {
            SortOption.LATEST -> movies.sortedByDescending { it.year ?: 0 }
            SortOption.MOST_VIEW -> movies.shuffled()
            SortOption.HOT -> movies.shuffled()
        }
    }

    private fun buildSortedCategoryMap(option: SortOption): Map<String, List<Movie>> {
        return rawCategoryMovies.mapValues { (_, list) -> sortMovies(list, option) }
    }

    fun setSortOption(option: SortOption) {
        val sortedAllCached = buildSortedCategoryMap(option)
        val activeCategory = _uiState.value.currentCategory
        val sortedActive = if (activeCategory != null) {
            sortedAllCached[activeCategory] ?: sortMovies(_uiState.value.allCategoryMovies, option)
        } else {
            emptyList()
        }
        _uiState.value = _uiState.value.copy(
            sortOption = option,
            allCategoryMovies = sortedActive,
            cachedCategories = sortedAllCached
        )
    }

    fun toggleMyList(movie: Movie) {
        val repo = userRepo ?: return
        viewModelScope.launch {
            val isSaved = _uiState.value.myListMovies.any { it.slug == movie.slug }
            if (isSaved) {
                repo.removeFromMyList(movie.slug)
            } else {
                repo.addToMyList(movie)
            }
        }
    }

    fun loadGenres() {
        viewModelScope.launch {
            try {
                val genres = repository.getGenres()
                _uiState.value = _uiState.value.copy(genres = genres)
            } catch (_: Exception) {}
        }
    }

    fun loadHome(
        category: String? = null,
        userRepo: UserDataRepository? = null,
        forceRefresh: Boolean = false
    ) {
        hasRequestedLoad = true
        if (userRepo != null && this.userRepo == null) {
            this.userRepo = userRepo
            observeUserData(userRepo)
        }

        if (ApiClient.baseUrl != cachedServerUrl) {
            onServerUrlChanged(ApiClient.baseUrl)
        }

        val now = System.currentTimeMillis()

        if (category == null) {
            val current = _uiState.value
            if (!forceRefresh &&
                current.categoryMovies.isNotEmpty() &&
                now - homeFetchedAtMs < CACHE_TTL_MS
            ) {
                _uiState.value = current.copy(
                    currentCategory = null,
                    isLoading = false,
                    error = null
                )
                return
            }

            if (homeLoadJob?.isActive == true && !forceRefresh) {
                _uiState.value = current.copy(
                    currentCategory = null,
                    isLoading = current.heroMovies.isEmpty() && current.categoryMovies.isEmpty(),
                    error = null
                )
                return
            }

            if (forceRefresh) {
                homeLoadJob?.cancel()
            }

            val showInitialSkeleton = current.heroMovies.isEmpty() && current.categoryMovies.isEmpty()
            _uiState.value = current.copy(
                currentCategory = null,
                isLoading = showInitialSkeleton,
                error = null
            )

            homeLoadJob = viewModelScope.launch {
                val resultsMutex = Mutex()
                val rawResultsByName = mutableMapOf<String, List<Movie>>()

                try {
                    suspend fun fetchCategory(slug: String, name: String) {
                        val items = try {
                            repository.getHomeVideos(slug).items
                        } catch (e: Exception) {
                            Log.e("HomeViewModel", "Failed to load category $slug", e)
                            emptyList()
                        }

                        if (items.isNotEmpty()) {
                            com.kvnetflix.mobile.data.repository.MovieCache.seedPreviews(items)
                            resultsMutex.withLock {
                                rawResultsByName[name] = items
                                if (slug !in categoryFullyLoaded && rawCategoryMovies[slug].isNullOrEmpty()) {
                                    rawCategoryMovies[slug] = items.distinctBy { it.slug }
                                    categoryFetchedAtMs[slug] = System.currentTimeMillis()
                                }

                                val ordered = linkedMapOf<String, List<Movie>>()
                                for ((_, catName) in mainCategories) {
                                    val list = rawResultsByName[catName]
                                    if (!list.isNullOrEmpty()) ordered[catName] = list
                                }
                                val allFlattened = ordered.values.flatten()
                                val latest = allFlattened.distinctBy { it.slug }
                                val heroSource = ordered[mainCategories.first().second]?.take(5)
                                    ?: latest.take(5)
                                val prev = _uiState.value
                                val sortOpt = prev.sortOption

                                _uiState.value = prev.copy(
                                    heroMovies = if (heroSource.isNotEmpty()) heroSource else prev.heroMovies,
                                    recommendedMovies = latest.take(15),
                                    latestMovies = latest.take(20),
                                    categoryMovies = ordered,
                                    cachedCategories = buildSortedCategoryMap(sortOpt),
                                    isLoading = false,
                                    error = null
                                )
                            }
                        }
                    }

                    // Wave 1: prioritize above-the-fold hero + top 3 rows for fastest first paint
                    coroutineScope {
                        mainCategories.take(3).map { (slug, name) ->
                            async { fetchCategory(slug, name) }
                        }.awaitAll()
                    }

                    // Background prefetch details for top 3 hero titles once Wave 1 is displayed
                    _uiState.value.heroMovies.take(3).forEach { hero ->
                        com.kvnetflix.mobile.data.repository.MovieCache.seedPreview(hero)
                        repository.prefetchMovieDetail(hero.slug)
                    }

                    // Wave 2: load remaining 5 rows in background without competing with Wave 1
                    coroutineScope {
                        mainCategories.drop(3).map { (slug, name) ->
                            async { fetchCategory(slug, name) }
                        }.awaitAll()
                    }

                    if (rawResultsByName.isEmpty()) {
                        val fallbackItems = try {
                            repository.getHomeVideos(null).items
                        } catch (e: Exception) {
                            Log.e("HomeViewModel", "General load failed", e)
                            emptyList()
                        }

                        if (fallbackItems.isEmpty()) {
                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                error = "No content found from server"
                            )
                        } else {
                            homeFetchedAtMs = System.currentTimeMillis()
                            _uiState.value = _uiState.value.copy(
                                heroMovies = fallbackItems.take(5),
                                recommendedMovies = fallbackItems.take(15),
                                latestMovies = fallbackItems.take(20),
                                isLoading = false,
                                error = null
                            )
                        }
                    } else {
                        homeFetchedAtMs = System.currentTimeMillis()
                    }
                } catch (e: Exception) {
                    Log.e("HomeViewModel", "Error loading home", e)
                    if (_uiState.value.categoryMovies.isEmpty()) {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            error = e.message ?: "Failed to load content"
                        )
                    } else {
                        _uiState.value = _uiState.value.copy(isLoading = false)
                    }
                }
            }
            return
        }

        // Category path (Movies, Series, Genres)
        val cachedRaw = rawCategoryMovies[category]
        val hasCached = !cachedRaw.isNullOrEmpty()
        val isFresh = category in categoryFullyLoaded &&
            now - (categoryFetchedAtMs[category] ?: 0L) < CACHE_TTL_MS

        if (!forceRefresh && hasCached) {
            val sorted = sortMovies(cachedRaw!!, _uiState.value.sortOption)
            val prev = _uiState.value
            _uiState.value = prev.copy(
                currentCategory = category,
                allCategoryMovies = sorted,
                cachedCategories = prev.cachedCategories + (category to sorted),
                categoryErrors = prev.categoryErrors - category,
                isLoading = false,
                isLoadingAll = false,
                error = null
            )
            if (isFresh) return
            // Stale or only seeded with page 1 from Home: upgrade in background without flicker
            launchCategoryFetch(category, showSkeleton = false)
            return
        }

        if (forceRefresh) {
            categoryLoadJobs[category]?.cancel()
        } else if (categoryLoadJobs[category]?.isActive == true) {
            val prev = _uiState.value
            _uiState.value = prev.copy(
                currentCategory = category,
                isLoading = !hasCached,
                isLoadingAll = !hasCached,
                error = null
            )
            return
        }

        val prev = _uiState.value
        _uiState.value = prev.copy(
            currentCategory = category,
            allCategoryMovies = if (hasCached) sortMovies(cachedRaw!!, prev.sortOption) else emptyList(),
            loadingCategories = if (hasCached) prev.loadingCategories else prev.loadingCategories + category,
            categoryErrors = prev.categoryErrors - category,
            isLoading = !hasCached,
            isLoadingAll = !hasCached,
            error = null
        )

        launchCategoryFetch(category, showSkeleton = !hasCached)
    }

    private fun launchCategoryFetch(category: String, showSkeleton: Boolean) {
        categoryLoadJobs[category]?.cancel()
        categoryLoadJobs[category] = viewModelScope.launch {
            try {
                // Step 1: Fetch page 1 first and publish immediately so cold loads feel instant.
                val page1Items = try {
                    repository.getHomeVideos(category, 1).items
                } catch (e: Exception) {
                    if (showSkeleton) {
                        val prev = _uiState.value
                        val errMsg = e.message ?: "Failed to load category"
                        _uiState.value = prev.copy(
                            loadingCategories = prev.loadingCategories - category,
                            categoryErrors = prev.categoryErrors + (category to errMsg),
                            isLoading = false,
                            isLoadingAll = false,
                            error = if (prev.currentCategory == category) errMsg else prev.error
                        )
                    }
                    return@launch
                }

                if (page1Items.isNotEmpty()) {
                    val existing = rawCategoryMovies[category].orEmpty()
                    val firstMerged = (page1Items + existing).distinctBy { it.slug }
                    rawCategoryMovies[category] = firstMerged
                    categoryFetchedAtMs[category] = System.currentTimeMillis()
                    publishCategorySnapshot(category, firstMerged, clearLoading = true)
                } else {
                    val prev = _uiState.value
                    _uiState.value = prev.copy(
                        loadingCategories = prev.loadingCategories - category,
                        isLoading = false,
                        isLoadingAll = false
                    )
                    return@launch
                }

                // Step 2: Fetch remaining pages concurrently in background to enrich full catalog.
                val extraItems = coroutineScope {
                    (2..MAX_CATEGORY_PAGES).map { page ->
                        async {
                            try {
                                repository.getHomeVideos(category, page).items
                            } catch (_: Exception) {
                                emptyList()
                            }
                        }
                    }.awaitAll().flatten()
                }

                val combined = (page1Items + extraItems).distinctBy { it.slug }
                rawCategoryMovies[category] = combined
                categoryFullyLoaded.add(category)
                categoryFetchedAtMs[category] = System.currentTimeMillis()
                publishCategorySnapshot(category, combined, clearLoading = true)
            } catch (e: Exception) {
                Log.e("HomeViewModel", "Error loading category $category", e)
                val prev = _uiState.value
                _uiState.value = prev.copy(
                    loadingCategories = prev.loadingCategories - category,
                    isLoading = false,
                    isLoadingAll = false
                )
            }
        }
    }

    private fun publishCategorySnapshot(
        category: String,
        rawMovies: List<Movie>,
        clearLoading: Boolean
    ) {
        val prev = _uiState.value
        val sorted = sortMovies(rawMovies, prev.sortOption)
        val isCurrent = prev.currentCategory == category
        _uiState.value = prev.copy(
            heroMovies = if (isCurrent && prev.heroMovies.isEmpty()) rawMovies.take(5) else prev.heroMovies,
            recommendedMovies = if (isCurrent && prev.recommendedMovies.isEmpty()) rawMovies.take(10) else prev.recommendedMovies,
            latestMovies = if (isCurrent && prev.latestMovies.isEmpty()) rawMovies else prev.latestMovies,
            allCategoryMovies = if (isCurrent) sorted else prev.allCategoryMovies,
            cachedCategories = prev.cachedCategories + (category to sorted),
            loadingCategories = if (clearLoading) prev.loadingCategories - category else prev.loadingCategories,
            categoryErrors = prev.categoryErrors - category,
            isLoading = if (clearLoading && isCurrent) false else prev.isLoading,
            isLoadingAll = if (clearLoading && isCurrent) false else prev.isLoadingAll,
            error = if (isCurrent) null else prev.error
        )
    }
}
