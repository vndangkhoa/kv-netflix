package com.kvnetflix.mobile.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvnetflix.mobile.data.api.ApiClient
import com.kvnetflix.mobile.data.model.Category
import com.kvnetflix.mobile.data.model.Episode
import com.kvnetflix.mobile.data.model.Movie
import com.kvnetflix.mobile.data.model.MovieDetail
import com.kvnetflix.mobile.data.model.SubtitleTrack
import com.kvnetflix.mobile.data.model.VideoSource
import com.kvnetflix.mobile.data.repository.CachedStreamProbe
import com.kvnetflix.mobile.data.repository.MovieCache
import com.kvnetflix.mobile.data.repository.MovieRepository
import com.kvnetflix.mobile.data.repository.UserDataRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class PlayerUiState(
    val previewMovie: Movie? = null,
    val movie: MovieDetail? = null,
    val source: VideoSource? = null,
    val currentEpisode: Int = 1,
    val selectedServer: String = "",
    val servers: List<String> = emptyList(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val isLoading: Boolean = true,
    val isHydratingDetail: Boolean = false,
    val isResolvingStream: Boolean = false,
    val fallbackEmbedUrl: String? = null,
    val isSaved: Boolean = false,
    val error: String? = null,
    val savedPosition: Long = 0L,
    val retryCount: Int = 0,
    val failedServersForEpisode: Set<String> = emptySet(),
    val recommendations: List<Movie> = emptyList(),
    val genres: List<Category> = emptyList()
)

class PlayerViewModel : ViewModel() {

    private val repository = MovieRepository()
    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState

    private var loadJob: Job? = null
    private var streamJob: Job? = null
    private var subtitlesJob: Job? = null
    private var sideDataJob: Job? = null
    private var nextEpPrefetchJob: Job? = null

    fun loadPlayer(slug: String, episode: Int = 1, userRepo: UserDataRepository? = null) {
        val current = _uiState.value
        val activeSlug = current.movie?.slug ?: current.previewMovie?.slug
        if (activeSlug == slug && current.currentEpisode == episode &&
            (current.source != null || current.isResolvingStream || current.isHydratingDetail)
        ) {
            return
        }

        loadJob?.cancel()
        streamJob?.cancel()
        subtitlesJob?.cancel()
        sideDataJob?.cancel()
        nextEpPrefetchJob?.cancel()

        val preview = MovieCache.getPreview(slug)
        val cachedDetail = MovieCache.getCachedDetail(slug)
        val cachedServers = cachedDetail?.episodes?.map { it.serverName }?.distinct().orEmpty()
        val cachedSelectedServer = cachedServers.firstOrNull().orEmpty()
        val cachedProbe = if (cachedDetail != null) {
            MovieCache.getCachedStreamProbe(slug, cachedSelectedServer, episode)
                ?: MovieCache.getAnyCachedStreamProbeForEpisode(slug, episode)
        } else {
            null
        }

        val initialServers = cachedServers
        val initialServer = cachedProbe?.serverName ?: cachedSelectedServer

        _uiState.value = PlayerUiState(
            previewMovie = preview ?: cachedDetail?.toMovie(),
            movie = cachedDetail,
            source = cachedProbe?.source,
            currentEpisode = episode,
            selectedServer = initialServer,
            servers = initialServers,
            fallbackEmbedUrl = cachedProbe?.embedUrl,
            isLoading = preview == null && cachedDetail == null,
            isHydratingDetail = cachedDetail == null,
            isResolvingStream = cachedProbe == null,
            isSaved = false,
            recommendations = MovieCache.runCatching { emptyList<Movie>() }.getOrDefault(emptyList())
        )

        loadJob = viewModelScope.launch {
            try {
                val savedDeferred = async { runCatching { userRepo?.isInMyList(slug) ?: false }.getOrDefault(false) }

                val movie = cachedDetail ?: repository.getMovieDetail(slug)
                val isSaved = savedDeferred.await()

                val servers = movie.episodes?.map { it.serverName }?.distinct() ?: emptyList()
                val chosenServer = _uiState.value.selectedServer
                    .takeIf { it.isNotEmpty() && servers.contains(it) }
                    ?: servers.firstOrNull().orEmpty()

                val effectiveProbe = cachedProbe
                    ?: MovieCache.getCachedStreamProbe(slug, chosenServer, episode)
                    ?: MovieCache.getAnyCachedStreamProbeForEpisode(slug, episode)

                val matchedEp = findEpisode(movie, episode, chosenServer)
                val defaultEmbed = resolveFallbackEmbedUrl(matchedEp)

                _uiState.value = _uiState.value.copy(
                    previewMovie = movie.toMovie(),
                    movie = movie,
                    isSaved = isSaved,
                    servers = servers,
                    selectedServer = effectiveProbe?.serverName ?: chosenServer,
                    fallbackEmbedUrl = effectiveProbe?.embedUrl ?: defaultEmbed,
                    isLoading = false,
                    isHydratingDetail = false,
                    isResolvingStream = effectiveProbe == null,
                    error = null
                )

                // Fetch recommendations & genres concurrently without blocking video start
                sideDataJob = viewModelScope.launch { loadRecommendations(movie) }

                if (effectiveProbe != null) {
                    matchedEp?.let { launchAsyncSubtitles(movie.slug, episode, it) }
                    scheduleNextEpisodeWarmup(movie, episode, effectiveProbe.serverName)
                } else {
                    launchStreamResolution(movie, episode, chosenServer)
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isHydratingDetail = false,
                    isResolvingStream = false,
                    error = t.message ?: "Failed to load"
                )
            }
        }
    }

    private suspend fun loadRecommendations(movie: MovieDetail) {
        coroutineScope {
            val recsDeferred = async {
                val explore = runCatching { repository.exploreMovies() }.getOrDefault(emptyList())
                if (explore.isNotEmpty()) explore
                else runCatching { repository.getHomeVideos().items.take(10) }.getOrDefault(emptyList())
            }
            val genresDeferred = async {
                runCatching { repository.getGenres() }.getOrDefault(emptyList())
            }
            val recommendations = recsDeferred.await()
            val genres = genresDeferred.await()
            if (_uiState.value.movie?.slug == movie.slug) {
                _uiState.value = _uiState.value.copy(
                    recommendations = recommendations,
                    genres = genres
                )
            }
        }
    }

    fun changeEpisode(episode: Int) {
        val movie = _uiState.value.movie ?: return
        val server = _uiState.value.selectedServer
        streamJob?.cancel()
        subtitlesJob?.cancel()
        nextEpPrefetchJob?.cancel()

        val cached = MovieCache.getCachedStreamProbe(movie.slug, server, episode)
        val ep = findEpisode(movie, episode, server)
        _uiState.value = _uiState.value.copy(
            currentEpisode = episode,
            isLoading = false,
            isResolvingStream = cached == null,
            source = cached?.source,
            fallbackEmbedUrl = cached?.embedUrl ?: resolveFallbackEmbedUrl(ep),
            subtitles = ep?.subtitles ?: emptyList(),
            failedServersForEpisode = emptySet(),
            retryCount = 0,
            error = null
        )

        if (cached != null) {
            ep?.let { launchAsyncSubtitles(movie.slug, episode, it) }
            scheduleNextEpisodeWarmup(movie, episode, server)
        } else {
            launchStreamResolution(movie, episode, server)
        }
    }

    fun changeServer(server: String) {
        val movie = _uiState.value.movie ?: return
        val episode = _uiState.value.currentEpisode
        streamJob?.cancel()
        subtitlesJob?.cancel()
        nextEpPrefetchJob?.cancel()

        val cached = MovieCache.getCachedStreamProbe(movie.slug, server, episode)
        val ep = findEpisode(movie, episode, server)
        _uiState.value = _uiState.value.copy(
            selectedServer = server,
            isLoading = false,
            isResolvingStream = cached == null,
            source = cached?.source,
            fallbackEmbedUrl = cached?.embedUrl ?: resolveFallbackEmbedUrl(ep),
            subtitles = ep?.subtitles ?: emptyList(),
            retryCount = 0,
            error = null
        )

        if (cached != null) {
            ep?.let { launchAsyncSubtitles(movie.slug, episode, it) }
            scheduleNextEpisodeWarmup(movie, episode, server)
        } else {
            launchStreamResolution(movie, episode, server)
        }
    }

    /**
     * Tries the next untested server for the current episode when ExoPlayer hits a stream error.
     * Returns true if a failover server was started; false if all servers were exhausted.
     */
    fun tryFailoverServer(): Boolean {
        val state = _uiState.value
        val movie = state.movie ?: return false
        val failed = state.failedServersForEpisode + state.selectedServer
        val nextServer = state.servers.firstOrNull { it !in failed } ?: return false

        streamJob?.cancel()
        subtitlesJob?.cancel()
        val ep = findEpisode(movie, state.currentEpisode, nextServer)
        _uiState.value = state.copy(
            selectedServer = nextServer,
            failedServersForEpisode = failed,
            isLoading = false,
            isResolvingStream = true,
            source = null,
            fallbackEmbedUrl = resolveFallbackEmbedUrl(ep),
            error = null
        )
        launchStreamResolution(movie, state.currentEpisode, nextServer, alreadyFailedServers = failed)
        return true
    }

    fun retryStream() {
        val movie = _uiState.value.movie ?: return
        val episode = _uiState.value.currentEpisode
        val server = _uiState.value.selectedServer
        val retryCount = _uiState.value.retryCount
        streamJob?.cancel()
        subtitlesJob?.cancel()
        _uiState.value = _uiState.value.copy(
            isLoading = false,
            isResolvingStream = true,
            source = null,
            error = null,
            retryCount = retryCount + 1
        )
        launchStreamResolution(movie, episode, server, forceReprobe = true)
    }

    fun toggleMyList(userDataRepository: UserDataRepository) {
        val movie = _uiState.value.movie
        val preview = _uiState.value.previewMovie
        val targetMovie = movie?.toMovie() ?: preview ?: return
        viewModelScope.launch {
            if (_uiState.value.isSaved) {
                userDataRepository.removeFromMyList(targetMovie.slug)
                _uiState.value = _uiState.value.copy(isSaved = false)
            } else {
                userDataRepository.addToMyList(targetMovie)
                _uiState.value = _uiState.value.copy(isSaved = true)
            }
        }
    }

    fun saveToHistory(userDataRepository: UserDataRepository) {
        val targetMovie = _uiState.value.movie?.toMovie() ?: _uiState.value.previewMovie ?: return
        viewModelScope.launch {
            userDataRepository.addToHistory(targetMovie)
        }
    }

    private fun launchStreamResolution(
        movie: MovieDetail,
        episode: Int,
        serverName: String,
        forceReprobe: Boolean = false,
        alreadyFailedServers: Set<String> = emptySet()
    ) {
        streamJob = viewModelScope.launch {
            loadStream(movie, episode, serverName, forceReprobe, alreadyFailedServers)
        }
    }

    private suspend fun loadStream(
        movie: MovieDetail,
        episode: Int,
        serverName: String = "",
        forceReprobe: Boolean = false,
        alreadyFailedServers: Set<String> = emptySet()
    ) {
        try {
            val primaryEp = findEpisode(movie, episode, serverName)
            if (primaryEp == null || primaryEp.url.isBlank()) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isResolvingStream = false,
                    error = "No stream available for episode $episode"
                )
                return
            }

            // Kick off sidecar subtitle resolution asynchronously so it NEVER delays first frame
            launchAsyncSubtitles(movie.slug, episode, primaryEp)

            if (!forceReprobe) {
                MovieCache.getCachedStreamProbe(movie.slug, primaryEp.serverName, episode)?.let { cached ->
                    if (isCurrentTarget(movie.slug, episode)) {
                        _uiState.value = _uiState.value.copy(
                            source = cached.source,
                            selectedServer = cached.serverName,
                            fallbackEmbedUrl = cached.embedUrl.ifBlank { resolveFallbackEmbedUrl(primaryEp) },
                            isLoading = false,
                            isResolvingStream = false,
                            retryCount = 0,
                            error = null
                        )
                        scheduleNextEpisodeWarmup(movie, episode, cached.serverName)
                    }
                    return
                }
            }

            // 1. Resolve primary selected server first
            val primaryResolved = resolveSingleEpisodeSource(movie.slug, episode, primaryEp)
            if (primaryResolved != null && !primaryResolved.source.isEmbed && primaryResolved.isDirectPlayable) {
                if (isCurrentTarget(movie.slug, episode)) {
                    _uiState.value = _uiState.value.copy(
                        source = primaryResolved.source,
                        selectedServer = primaryResolved.serverName,
                        fallbackEmbedUrl = primaryResolved.embedUrl,
                        isLoading = false,
                        isResolvingStream = false,
                        retryCount = 0,
                        error = null
                    )
                    scheduleNextEpisodeWarmup(movie, episode, primaryResolved.serverName)
                }
                return
            }

            // 2. If primary wasn't directly playable, race remaining untested servers concurrently for a direct stream
            val alternateEps = movie.episodes.orEmpty()
                .filter {
                    it.number == episode &&
                        it.serverName != primaryEp.serverName &&
                        it.serverName !in alreadyFailedServers &&
                        it.url.isNotBlank()
                }
                .distinctBy { it.serverName }

            val directWinner = if (alternateEps.isNotEmpty()) {
                coroutineScope {
                    alternateEps.map { altEp ->
                        async { resolveSingleEpisodeSource(movie.slug, episode, altEp) }
                    }.awaitAll().firstOrNull { it != null && it.isDirectPlayable && !it.source.isEmbed }
                }
            } else {
                null
            }

            val finalChoice = directWinner ?: primaryResolved
            if (finalChoice != null && isCurrentTarget(movie.slug, episode)) {
                _uiState.value = _uiState.value.copy(
                    source = finalChoice.source,
                    selectedServer = finalChoice.serverName,
                    fallbackEmbedUrl = finalChoice.embedUrl.ifBlank { resolveFallbackEmbedUrl(primaryEp) },
                    isLoading = false,
                    isResolvingStream = false,
                    retryCount = 0,
                    error = null
                )
                if (!finalChoice.source.isEmbed) {
                    scheduleNextEpisodeWarmup(movie, episode, finalChoice.serverName)
                }
            } else if (isCurrentTarget(movie.slug, episode)) {
                val embedFallback = resolveFallbackEmbedUrl(primaryEp)
                if (!embedFallback.isNullOrBlank()) {
                    _uiState.value = _uiState.value.copy(
                        source = VideoSource(
                            streamUrl = embedFallback,
                            resolution = "Embed",
                            formatId = "embed",
                            isEmbed = true
                        ),
                        fallbackEmbedUrl = embedFallback,
                        isLoading = false,
                        isResolvingStream = false,
                        retryCount = 0,
                        error = null
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        isResolvingStream = false,
                        error = "No stream available for episode $episode"
                    )
                }
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                isResolvingStream = false,
                error = t.message ?: "Failed to extract stream"
            )
        }
    }

    private suspend fun resolveSingleEpisodeSource(
        slug: String,
        episode: Int,
        ep: Episode
    ): CachedStreamProbe? {
        val embedFallback = resolveFallbackEmbedUrl(ep).orEmpty()
        val realUrl = MovieCache.extractRealStreamUrl(ep.url)

        if (MovieCache.isDirectMediaUrl(realUrl)) {
            val playableUrl = MovieCache.probePlayableStream(realUrl)
            if (playableUrl != null) {
                val probe = CachedStreamProbe(
                    episodeKey = MovieCache.streamCacheKey(slug, ep.serverName, episode),
                    serverName = ep.serverName,
                    episodeNumber = episode,
                    source = VideoSource(
                        streamUrl = playableUrl,
                        resolution = "HD",
                        formatId = if (MovieCache.isHlsUrl(playableUrl)) "hls" else "mp4",
                        isEmbed = false
                    ),
                    embedUrl = embedFallback,
                    isDirectPlayable = true
                )
                MovieCache.putCachedStreamProbe(slug, probe)
                return probe
            }
            return null
        }

        // Non-direct URL -> backend extractor
        val extracted = runCatching { repository.extractVideo(realUrl) }.getOrNull()
        if (extracted != null && extracted.streamUrl.isNotBlank()) {
            val extractedReal = MovieCache.extractRealStreamUrl(extracted.streamUrl)
            val looksDirect = MovieCache.isDirectMediaUrl(extractedReal) &&
                !extractedReal.contains("embed.php", ignoreCase = true) &&
                extracted.formatId != "embed"

            if (looksDirect) {
                val playable = MovieCache.probePlayableStream(extractedReal)
                    ?: MovieCache.buildProxiedStreamUrl(extractedReal, ApiClient.baseUrl)
                val probe = CachedStreamProbe(
                    episodeKey = MovieCache.streamCacheKey(slug, ep.serverName, episode),
                    serverName = ep.serverName,
                    episodeNumber = episode,
                    source = VideoSource(
                        streamUrl = playable,
                        resolution = extracted.resolution.ifEmpty { "HD" },
                        formatId = extracted.formatId.ifEmpty { if (MovieCache.isHlsUrl(playable)) "hls" else "mp4" },
                        isEmbed = false
                    ),
                    embedUrl = embedFallback.ifBlank { extracted.streamUrl },
                    isDirectPlayable = true
                )
                MovieCache.putCachedStreamProbe(slug, probe)
                return probe
            }

            return CachedStreamProbe(
                episodeKey = MovieCache.streamCacheKey(slug, ep.serverName, episode),
                serverName = ep.serverName,
                episodeNumber = episode,
                source = VideoSource(
                    streamUrl = embedFallback.ifBlank { extracted.streamUrl },
                    resolution = "Embed",
                    formatId = "embed",
                    isEmbed = true
                ),
                embedUrl = embedFallback.ifBlank { extracted.streamUrl },
                isDirectPlayable = false
            )
        }

        return if (embedFallback.isNotBlank()) {
            CachedStreamProbe(
                episodeKey = MovieCache.streamCacheKey(slug, ep.serverName, episode),
                serverName = ep.serverName,
                episodeNumber = episode,
                source = VideoSource(
                    streamUrl = embedFallback,
                    resolution = "Embed",
                    formatId = "embed",
                    isEmbed = true
                ),
                embedUrl = embedFallback,
                isDirectPlayable = false
            )
        } else {
            null
        }
    }

    private fun launchAsyncSubtitles(slug: String, episode: Int, ep: Episode) {
        val inlineSubs = ep.subtitles.orEmpty()
        if (inlineSubs.isNotEmpty()) {
            if (isCurrentTarget(slug, episode)) {
                _uiState.value = _uiState.value.copy(subtitles = inlineSubs)
            }
            return
        }
        val embed = ep.embedUrl?.takeIf { it.isNotBlank() } ?: return
        subtitlesJob?.cancel()
        subtitlesJob = viewModelScope.launch {
            val fetched = runCatching { ApiClient.api.getStreamSubtitles(embed) }.getOrDefault(emptyList())
            if (fetched.isNotEmpty() && isCurrentTarget(slug, episode)) {
                _uiState.value = _uiState.value.copy(subtitles = fetched)
            }
        }
    }

    private fun scheduleNextEpisodeWarmup(movie: MovieDetail, currentEpisode: Int, serverName: String) {
        val nextEpNum = currentEpisode + 1
        val nextEp = findEpisode(movie, nextEpNum, serverName) ?: return
        if (nextEp.number != nextEpNum) return
        if (MovieCache.getCachedStreamProbe(movie.slug, nextEp.serverName, nextEpNum) != null) return

        nextEpPrefetchJob?.cancel()
        nextEpPrefetchJob = viewModelScope.launch {
            // Brief breather so current ExoPlayer buffer wins the radio first
            delay(350)
            runCatching {
                resolveSingleEpisodeSource(movie.slug, nextEpNum, nextEp)
            }
        }
    }

    private fun findEpisode(movie: MovieDetail, episode: Int, serverName: String): Episode? {
        return movie.episodes?.find { it.number == episode && (serverName.isEmpty() || it.serverName == serverName) }
            ?: movie.episodes?.find { it.number == episode }
            ?: movie.episodes?.firstOrNull()
    }

    private fun resolveFallbackEmbedUrl(ep: Episode?): String? {
        if (ep == null) return null
        ep.embedUrl?.takeIf { it.isNotBlank() }?.let { return it }
        val url = ep.url.trim()
        if (url.isBlank()) return null
        val realUrl = MovieCache.extractRealStreamUrl(url)
        return if (!MovieCache.isDirectMediaUrl(realUrl)) url else null
    }

    private fun isCurrentTarget(slug: String, episode: Int): Boolean {
        val state = _uiState.value
        val activeSlug = state.movie?.slug ?: state.previewMovie?.slug
        return activeSlug == slug && state.currentEpisode == episode
    }
}
