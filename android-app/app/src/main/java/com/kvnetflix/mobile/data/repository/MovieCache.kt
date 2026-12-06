package com.kvnetflix.mobile.data.repository

import com.kvnetflix.mobile.data.api.ApiClient
import com.kvnetflix.mobile.data.model.Category
import com.kvnetflix.mobile.data.model.Movie
import com.kvnetflix.mobile.data.model.MovieDetail
import com.kvnetflix.mobile.data.model.VideoSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class CachedStreamProbe(
    val episodeKey: String,
    val serverName: String,
    val episodeNumber: Int,
    val source: VideoSource,
    val embedUrl: String,
    val isDirectPlayable: Boolean,
    val probedAtMs: Long = System.currentTimeMillis()
)

/**
 * Multi-layer in-memory SWR (Stale-While-Revalidate) + Singleflight cache for
 * movie previews, MovieDetail responses, home/explore catalogs, genres/countries,
 * and direct HLS/MP4 stream probe results.
 *
 * Kept free of Android framework calls (e.g. android.net.Uri / android.util.Log)
 * so all caching and URL classification logic runs cleanly in JVM unit tests.
 */
object MovieCache {

    internal const val DETAIL_FRESH_TTL_MS = 5 * 60_000L
    internal const val DETAIL_STALE_TTL_MS = 30 * 60_000L
    internal const val CATALOG_FRESH_TTL_MS = 5 * 60_000L
    internal const val CATALOG_STALE_TTL_MS = 30 * 60_000L
    internal const val STREAM_PROBE_TTL_MS = 10 * 60_000L
    private const val MAX_PREVIEW_ENTRIES = 600
    private const val MAX_DETAIL_ENTRIES = 120

    internal data class CacheEntry<T>(
        val value: T,
        val fetchedAtMs: Long
    )

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefetchSemaphore = Semaphore(3)

    private val previewCache = ConcurrentHashMap<String, Movie>()
    private val detailCache = ConcurrentHashMap<String, CacheEntry<MovieDetail>>()
    private val homeCache = ConcurrentHashMap<String, CacheEntry<List<Movie>>>()
    private val exploreCache = ConcurrentHashMap<String, CacheEntry<List<Movie>>>()
    private val genresCache = ConcurrentHashMap<String, CacheEntry<List<Category>>>()
    private val countriesCache = ConcurrentHashMap<String, CacheEntry<List<Category>>>()
    private val streamProbeCache = ConcurrentHashMap<String, CachedStreamProbe>()

    private val inFlightDetails = ConcurrentHashMap<String, Deferred<MovieDetail>>()
    private val inFlightLists = ConcurrentHashMap<String, Deferred<List<Movie>>>()
    private val inFlightCategories = ConcurrentHashMap<String, Deferred<List<Category>>>()
    private val inFlightPrefetches = ConcurrentHashMap<String, Boolean>()

    @Volatile
    internal var clockMs: () -> Long = { System.currentTimeMillis() }

    // --- Previews (for optimistic instant WatchScreen open) ---

    fun seedPreview(movie: Movie) {
        val slug = movie.slug.trim()
        if (slug.isEmpty()) return
        if (previewCache.size >= MAX_PREVIEW_ENTRIES && !previewCache.containsKey(slug)) {
            previewCache.keys().asSequence().take(100).forEach { previewCache.remove(it) }
        }
        previewCache[slug] = movie
    }

    fun seedPreviews(movies: List<Movie>) {
        for (movie in movies) {
            seedPreview(movie)
        }
    }

    fun getPreview(slug: String): Movie? = previewCache[slug.trim()]

    // --- Details SWR + Singleflight ---

    fun getCachedDetail(slug: String): MovieDetail? {
        val entry = detailCache[slug.trim()] ?: return null
        val age = clockMs() - entry.fetchedAtMs
        return if (age <= DETAIL_STALE_TTL_MS) entry.value else null
    }

    suspend fun getOrFetchDetail(
        slug: String,
        forceRefresh: Boolean = false,
        fetcher: suspend () -> MovieDetail
    ): MovieDetail {
        val key = slug.trim()
        val now = clockMs()
        val cached = if (!forceRefresh) detailCache[key] else null

        if (cached != null) {
            val age = now - cached.fetchedAtMs
            if (age < DETAIL_FRESH_TTL_MS) {
                return cached.value
            }
            if (age < DETAIL_STALE_TTL_MS) {
                // Return stale immediately and revalidate asynchronously
                triggerBackgroundDetailRevalidation(key, fetcher)
                return cached.value
            }
        }

        val deferred = getOrCreateSingleflight(inFlightDetails, "detail:$key") {
            val fresh = fetcher()
            if (detailCache.size >= MAX_DETAIL_ENTRIES && !detailCache.containsKey(key)) {
                detailCache.entries.minByOrNull { it.value.fetchedAtMs }?.key?.let {
                    detailCache.remove(it)
                }
            }
            detailCache[key] = CacheEntry(fresh, clockMs())
            fresh
        }

        return try {
            deferred.await()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            if (!forceRefresh && cached != null) cached.value else throw t
        }
    }

    private fun triggerBackgroundDetailRevalidation(
        key: String,
        fetcher: suspend () -> MovieDetail
    ) {
        if (inFlightDetails.containsKey("detail:$key")) return
        ioScope.launch {
            runCatching {
                val deferred = getOrCreateSingleflight(inFlightDetails, "detail:$key") {
                    val fresh = fetcher()
                    detailCache[key] = CacheEntry(fresh, clockMs())
                    fresh
                }
                deferred.await()
            }
        }
    }

    // --- Catalog Lists (Home / Explore) SWR + Singleflight ---

    suspend fun getOrFetchHome(
        category: String?,
        page: Int,
        forceRefresh: Boolean = false,
        fetcher: suspend () -> List<Movie>
    ): List<Movie> {
        val key = "home:${category.orEmpty()}:$page"
        return getOrFetchMovieList(homeCache, key, forceRefresh, fetcher)
    }

    suspend fun getOrFetchExplore(
        forceRefresh: Boolean = false,
        fetcher: suspend () -> List<Movie>
    ): List<Movie> {
        return getOrFetchMovieList(exploreCache, "explore", forceRefresh, fetcher)
    }

    private suspend fun getOrFetchMovieList(
        cache: ConcurrentHashMap<String, CacheEntry<List<Movie>>>,
        key: String,
        forceRefresh: Boolean,
        fetcher: suspend () -> List<Movie>
    ): List<Movie> {
        val now = clockMs()
        val cached = if (!forceRefresh) cache[key] else null

        if (cached != null) {
            val age = now - cached.fetchedAtMs
            if (age < CATALOG_FRESH_TTL_MS) {
                seedPreviews(cached.value)
                return cached.value
            }
            if (age < CATALOG_STALE_TTL_MS) {
                if (!inFlightLists.containsKey(key)) {
                    ioScope.launch {
                        runCatching {
                            getOrCreateSingleflight(inFlightLists, key) {
                                val fresh = fetcher()
                                seedPreviews(fresh)
                                cache[key] = CacheEntry(fresh, clockMs())
                                fresh
                            }.await()
                        }
                    }
                }
                seedPreviews(cached.value)
                return cached.value
            }
        }

        val deferred = getOrCreateSingleflight(inFlightLists, key) {
            val fresh = fetcher()
            seedPreviews(fresh)
            cache[key] = CacheEntry(fresh, clockMs())
            fresh
        }

        return try {
            deferred.await()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            if (!forceRefresh && cached != null) cached.value else throw t
        }
    }

    // --- Genres & Countries SWR + Singleflight ---

    suspend fun getOrFetchGenres(
        forceRefresh: Boolean = false,
        fetcher: suspend () -> List<Category>
    ): List<Category> = getOrFetchCategoryList(genresCache, "genres", forceRefresh, fetcher)

    suspend fun getOrFetchCountries(
        forceRefresh: Boolean = false,
        fetcher: suspend () -> List<Category>
    ): List<Category> = getOrFetchCategoryList(countriesCache, "countries", forceRefresh, fetcher)

    private suspend fun getOrFetchCategoryList(
        cache: ConcurrentHashMap<String, CacheEntry<List<Category>>>,
        key: String,
        forceRefresh: Boolean,
        fetcher: suspend () -> List<Category>
    ): List<Category> {
        val now = clockMs()
        val cached = if (!forceRefresh) cache[key] else null

        if (cached != null) {
            val age = now - cached.fetchedAtMs
            if (age < CATALOG_FRESH_TTL_MS) return cached.value
            if (age < CATALOG_STALE_TTL_MS) {
                if (!inFlightCategories.containsKey(key)) {
                    ioScope.launch {
                        runCatching {
                            getOrCreateSingleflight(inFlightCategories, key) {
                                val fresh = fetcher()
                                cache[key] = CacheEntry(fresh, clockMs())
                                fresh
                            }.await()
                        }
                    }
                }
                return cached.value
            }
        }

        val deferred = getOrCreateSingleflight(inFlightCategories, key) {
            val fresh = fetcher()
            cache[key] = CacheEntry(fresh, clockMs())
            fresh
        }

        return try {
            deferred.await()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            if (!forceRefresh && cached != null) cached.value else throw t
        }
    }

    // --- Stream Probe Cache ---

    fun streamCacheKey(slug: String, serverName: String, episodeNumber: Int): String =
        "${slug.trim()}|${serverName.trim()}|$episodeNumber"

    fun getCachedStreamProbe(
        slug: String,
        serverName: String,
        episodeNumber: Int
    ): CachedStreamProbe? {
        val key = streamCacheKey(slug, serverName, episodeNumber)
        val cached = streamProbeCache[key] ?: return null
        return if (clockMs() - cached.probedAtMs <= STREAM_PROBE_TTL_MS) cached else null
    }

    fun getAnyCachedStreamProbeForEpisode(
        slug: String,
        episodeNumber: Int
    ): CachedStreamProbe? {
        val prefix = "${slug.trim()}|"
        val suffix = "|$episodeNumber"
        val now = clockMs()
        return streamProbeCache.entries
            .asSequence()
            .filter { it.key.startsWith(prefix) && it.key.endsWith(suffix) }
            .map { it.value }
            .filter { now - it.probedAtMs <= STREAM_PROBE_TTL_MS }
            .maxByOrNull { it.probedAtMs }
    }

    fun putCachedStreamProbe(slug: String, probe: CachedStreamProbe) {
        val key = streamCacheKey(slug, probe.serverName, probe.episodeNumber)
        streamProbeCache[key] = probe
    }

    // --- Pure URL Helpers & Fast Stream Probing ---

    fun extractRealStreamUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        return try {
            val query = URI(trimmed).rawQuery ?: return trimmed
            val urlParam = query.split('&')
                .asSequence()
                .mapNotNull { pair ->
                    val idx = pair.indexOf('=')
                    if (idx <= 0) null
                    else pair.substring(0, idx) to pair.substring(idx + 1)
                }
                .firstOrNull { (k, _) -> k == "url" }
                ?.second
                ?.let { java.net.URLDecoder.decode(it, "UTF-8") }
            if (!urlParam.isNullOrBlank() &&
                (urlParam.startsWith("http://", ignoreCase = true) ||
                    urlParam.startsWith("https://", ignoreCase = true))
            ) {
                urlParam
            } else {
                trimmed
            }
        } catch (_: Exception) {
            trimmed
        }
    }

    fun isDirectMediaUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return false
        }
        val path = try {
            URI(trimmed).path.orEmpty().lowercase()
        } catch (_: Exception) {
            trimmed.substringBefore('?').substringBefore('#').lowercase()
        }
        return path.endsWith(".m3u8") ||
            path.endsWith(".mp4") ||
            path.endsWith(".mkv") ||
            path.endsWith(".webm")
    }

    fun isHlsUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val path = try {
            URI(url.trim()).path.orEmpty().lowercase()
        } catch (_: Exception) {
            url.trim().substringBefore('?').substringBefore('#').lowercase()
        }
        return path.endsWith(".m3u8") ||
            (path.contains("/api/stream") && url.contains(".m3u8", ignoreCase = true))
    }

    fun buildProxiedStreamUrl(rawUrl: String, baseUrl: String): String {
        val normalizedBase = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        val encoded = URLEncoder.encode(rawUrl, "UTF-8")
        return "${normalizedBase}api/stream?url=$encoded"
    }

    /**
     * Probes a candidate direct media URL with a short timeout (3.5s) to verify it actually
     * resolves to playable HLS (#EXTM3U) or binary media before handing it to ExoPlayer.
     * Falls back to backend `/api/stream?url=...` if direct CDN blocks the mobile client
     * (e.g. strict Referer / 403 / TLS mismatch).
     */
    suspend fun probePlayableStream(
        rawUrl: String,
        baseUrl: String = ApiClient.baseUrl,
        baseClient: OkHttpClient = ApiClient.streamOkHttpClient
    ): String? = withContext(Dispatchers.IO) {
        if (!isDirectMediaUrl(rawUrl)) return@withContext null

        val probeClient = baseClient.newBuilder()
            .connectTimeout(3500, TimeUnit.MILLISECONDS)
            .readTimeout(3500, TimeUnit.MILLISECONDS)
            .build()

        val expectHls = isHlsUrl(rawUrl)
        if (probeSingleUrl(probeClient, rawUrl, expectHls)) {
            return@withContext rawUrl
        }

        if (baseUrl.isNotBlank() && !rawUrl.contains("/api/stream", ignoreCase = true)) {
            val proxied = buildProxiedStreamUrl(rawUrl, baseUrl)
            if (probeSingleUrl(probeClient, proxied, expectHls)) {
                return@withContext proxied
            }
        }
        null
    }

    private fun probeSingleUrl(client: OkHttpClient, url: String, expectHls: Boolean): Boolean {
        return try {
            val reqBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36")
            if (!expectHls) {
                reqBuilder.header("Range", "bytes=0-1023")
            }
            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 206) return false
                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                if (contentType.contains("text/html") || contentType.contains("application/json")) {
                    return false
                }
                if (!expectHls) return true
                val body = resp.body ?: return false
                val bytes = ByteArray(512)
                val read = body.byteStream().use { it.read(bytes) }
                if (read <= 0) return false
                val snippet = String(bytes, 0, read).trimStart('\uFEFF', ' ', '\n', '\r', '\t')
                snippet.startsWith("#EXTM3U")
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Background warming hook for visible hero items (bounded by semaphore & deduplicated).
     */
    fun schedulePrefetchDetail(slug: String, fetcher: suspend () -> MovieDetail) {
        val key = slug.trim()
        if (key.isEmpty() || getCachedDetail(key) != null) return
        if (inFlightPrefetches.putIfAbsent("d:$key", true) != null) return
        ioScope.launch {
            try {
                prefetchSemaphore.withPermit {
                    getOrFetchDetail(key, fetcher = fetcher)
                }
            } catch (_: Exception) {
                // Best-effort warming
            } finally {
                inFlightPrefetches.remove("d:$key")
            }
        }
    }

    fun clear() {
        previewCache.clear()
        detailCache.clear()
        homeCache.clear()
        exploreCache.clear()
        genresCache.clear()
        countriesCache.clear()
        streamProbeCache.clear()
        inFlightPrefetches.clear()
    }

    private fun <T> getOrCreateSingleflight(
        map: ConcurrentHashMap<String, Deferred<T>>,
        key: String,
        block: suspend () -> T
    ): Deferred<T> {
        map[key]?.let { existing ->
            if (existing.isActive) return existing
        }
        val created = ioScope.async {
            try {
                block()
            } finally {
                map.remove(key)
            }
        }
        val prior = map.putIfAbsent(key, created)
        return if (prior != null && prior.isActive) {
            created.cancel()
            prior
        } else {
            created
        }
    }
}
