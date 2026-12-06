package com.kvnetflix.mobile

import com.kvnetflix.mobile.data.api.ApiClient
import com.kvnetflix.mobile.data.model.Episode
import com.kvnetflix.mobile.data.model.Movie
import com.kvnetflix.mobile.data.model.MovieDetail
import com.kvnetflix.mobile.data.model.VideoSource
import com.kvnetflix.mobile.data.repository.CachedStreamProbe
import com.kvnetflix.mobile.data.repository.MovieCache
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class MovieCacheTest {

    private var fakeNowMs = 1_000_000L

    @Before
    fun setUp() {
        fakeNowMs = 1_000_000L
        MovieCache.clear()
        MovieCache.clockMs = { fakeNowMs }
    }

    @After
    fun tearDown() {
        MovieCache.clear()
        MovieCache.clockMs = { System.currentTimeMillis() }
    }

    private fun sampleMovie(slug: String = "bay-tien", title: String = "Bẫy Tiền") = Movie(
        id = slug,
        title = title,
        slug = slug,
        thumbnail = "https://img.example.com/$slug.jpg",
        backdrop = "https://img.example.com/$slug-bg.jpg",
        quality = "FHD",
        year = 2026
    )

    private fun sampleDetail(slug: String = "bay-tien", title: String = "Bẫy Tiền") = MovieDetail(
        id = slug,
        title = title,
        slug = slug,
        thumbnail = "https://img.example.com/$slug.jpg",
        backdrop = "https://img.example.com/$slug-bg.jpg",
        quality = "FHD",
        year = 2026,
        episodes = listOf(
            Episode(
                number = 1,
                title = "Full",
                url = "https://a.kvp1202.com/20261013/cbcYptZk/index.m3u8",
                serverName = "#Hà Nội (Vietsub)",
                embedUrl = "https://player.phimapi.com/player/?url=https://a.kvp1202.com/20261013/cbcYptZk/index.m3u8"
            )
        )
    )

    @Test
    fun seedAndRetrievePreviewsAndClear() {
        val m = sampleMovie("dune-2", "Dune: Part Two")
        MovieCache.seedPreview(m)
        assertEquals("Dune: Part Two", MovieCache.getPreview("dune-2")?.title)

        MovieCache.clear()
        assertNull(MovieCache.getPreview("dune-2"))
    }

    @Test
    fun detailFreshHitAndSingleflightDeduplication() = runBlocking {
        val calls = AtomicInteger(0)
        val results = (1..8).map {
            async {
                MovieCache.getOrFetchDetail("bay-tien") {
                    calls.incrementAndGet()
                    delay(40)
                    sampleDetail("bay-tien")
                }
            }
        }.awaitAll()

        assertEquals(1, calls.get())
        assertEquals(8, results.size)
        assertTrue(results.all { it.slug == "bay-tien" })

        // Subsequent call within fresh TTL must reuse cached entry without network call
        val second = MovieCache.getOrFetchDetail("bay-tien") {
            calls.incrementAndGet()
            sampleDetail("bay-tien", "ShouldNotFetch")
        }
        assertEquals(1, calls.get())
        assertEquals("Bẫy Tiền", second.title)
    }

    @Test
    fun detailStaleWhileRevalidateAndExpiry() = runBlocking {
        val calls = AtomicInteger(0)
        MovieCache.getOrFetchDetail("bay-tien") {
            calls.incrementAndGet()
            sampleDetail("bay-tien", "Initial")
        }
        assertEquals(1, calls.get())

        // Advance into stale-while-revalidate window (between 5m and 30m)
        fakeNowMs += MovieCache.DETAIL_FRESH_TTL_MS + 10_000L
        val staleReturned = MovieCache.getOrFetchDetail("bay-tien") {
            calls.incrementAndGet()
            sampleDetail("bay-tien", "RefreshedInBg")
        }
        assertEquals("Initial", staleReturned.title)

        // Allow async background revalidation coroutine to settle
        delay(120)
        assertEquals(2, calls.get())
        val updated = MovieCache.getCachedDetail("bay-tien")
        assertEquals("RefreshedInBg", updated?.title)

        // Advance beyond stale TTL (30m) -> must block on fresh fetch
        fakeNowMs += MovieCache.DETAIL_STALE_TTL_MS + 10_000L
        val expiredFetched = MovieCache.getOrFetchDetail("bay-tien") {
            calls.incrementAndGet()
            sampleDetail("bay-tien", "FreshAfterExpiry")
        }
        assertEquals(3, calls.get())
        assertEquals("FreshAfterExpiry", expiredFetched.title)
    }

    @Test
    fun homeCatalogSeedsPreviewsAutomatically() = runBlocking {
        val list = MovieCache.getOrFetchHome("phim-le", 1) {
            listOf(sampleMovie("m1", "Movie 1"), sampleMovie("m2", "Movie 2"))
        }
        assertEquals(2, list.size)
        assertEquals("Movie 1", MovieCache.getPreview("m1")?.title)
        assertEquals("Movie 2", MovieCache.getPreview("m2")?.title)
    }

    @Test
    fun streamProbeCacheLookupAndExpiry() {
        val probe = CachedStreamProbe(
            episodeKey = MovieCache.streamCacheKey("bay-tien", "Vietsub", 1),
            serverName = "Vietsub",
            episodeNumber = 1,
            source = VideoSource(streamUrl = "https://a.kvp1202.com/index.m3u8", formatId = "hls"),
            embedUrl = "https://player.phimapi.com/player/?url=abc",
            isDirectPlayable = true,
            probedAtMs = fakeNowMs
        )
        MovieCache.putCachedStreamProbe("bay-tien", probe)

        assertNotNull(MovieCache.getCachedStreamProbe("bay-tien", "Vietsub", 1))
        assertNotNull(MovieCache.getAnyCachedStreamProbeForEpisode("bay-tien", 1))

        fakeNowMs += MovieCache.STREAM_PROBE_TTL_MS + 1L
        assertNull(MovieCache.getCachedStreamProbe("bay-tien", "Vietsub", 1))
        assertNull(MovieCache.getAnyCachedStreamProbeForEpisode("bay-tien", 1))
    }

    @Test
    fun directUrlClassificationAndUnwrapHelpers() {
        val wrapped = "https://player.phimapi.com/player/?url=https%3A%2F%2Fa.kvp1202.com%2F2026%2Findex.m3u8"
        assertFalse(MovieCache.isDirectMediaUrl(wrapped))
        val unwrapped = MovieCache.extractRealStreamUrl(wrapped)
        assertEquals("https://a.kvp1202.com/2026/index.m3u8", unwrapped)
        assertTrue(MovieCache.isDirectMediaUrl(unwrapped))
        assertTrue(MovieCache.isHlsUrl(unwrapped))

        val mp4 = "https://cdn.example.com/videos/movie.mp4?token=123"
        assertTrue(MovieCache.isDirectMediaUrl(mp4))
        assertFalse(MovieCache.isHlsUrl(mp4))

        val proxied = MovieCache.buildProxiedStreamUrl(unwrapped, "https://n.khoavo.vndns.net")
        assertTrue(proxied.startsWith("https://n.khoavo.vndns.net/api/stream?url="))
        assertTrue(MovieCache.isHlsUrl(proxied))
    }

    @Test
    fun changingApiBaseUrlClearsMovieCache() {
        val originalUrl = ApiClient.baseUrl
        try {
            MovieCache.seedPreview(sampleMovie("cached-slug", "Cached"))
            assertNotNull(MovieCache.getPreview("cached-slug"))

            ApiClient.baseUrl = "https://alternate-test-server.local/"
            assertNull(MovieCache.getPreview("cached-slug"))
        } finally {
            ApiClient.baseUrl = originalUrl
        }
    }
}
