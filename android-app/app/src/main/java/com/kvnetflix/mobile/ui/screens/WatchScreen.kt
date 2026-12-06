package com.kvnetflix.mobile.ui.screens

import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Crop169
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPicture
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.kvnetflix.mobile.data.api.ApiClient
import com.kvnetflix.mobile.data.model.Category
import com.kvnetflix.mobile.data.model.Movie
import com.kvnetflix.mobile.data.model.MovieDetail
import com.kvnetflix.mobile.data.repository.UserDataRepository
import com.kvnetflix.mobile.ui.adaptive.LocalWindowState
import com.kvnetflix.mobile.ui.adaptive.findActivity
import com.kvnetflix.mobile.ui.components.AppleGlassIconButton
import com.kvnetflix.mobile.ui.components.AppleSectionHeader
import com.kvnetflix.mobile.ui.components.CompactMovieRow
import com.kvnetflix.mobile.ui.components.EpisodeGrid
import com.kvnetflix.mobile.ui.components.HorizontalMovieCard
import com.kvnetflix.mobile.ui.components.LiquidGlassSurface
import com.kvnetflix.mobile.ui.components.MovieRow
import com.kvnetflix.mobile.ui.components.appleHoverable
import com.kvnetflix.mobile.ui.theme.KvTheme
import com.kvnetflix.mobile.ui.theme.tabular
import com.kvnetflix.mobile.util.Constants
import com.kvnetflix.mobile.util.stripHtml
import com.kvnetflix.mobile.viewmodel.PlayerUiState
import com.kvnetflix.mobile.viewmodel.PlayerViewModel
import kotlinx.coroutines.delay
import java.io.ByteArrayInputStream

private val AD_BLOCK_DOMAINS = listOf(
    "googleads.g.doubleclick.net",
    "pagead2.googlesyndication.com",
    "adservice.google.com",
    "googleadservices.com",
    "ad.doubleclick.net",
    "ad.turn.com",
    "adroll.com",
    "amazon-adsystem.com",
    "pubmatic.com",
    "adnxs.com",
    "adskeeper.com",
    "propellerads.com",
    "exoclick.com",
    "voom.mgid.com",
    "cdn.popinads.com",
    "ads.twitter.com",
    "analytics.twitter.com",
    "static.ads-twitter.com",
    "syndication.twitter.com",
    "ads.facebook.com",
    "analytics.facebook.com",
    "connect.facebook.net",
    "vsbet", "1xbet", "fun88", "w88", "m88", "fb88", "bk8", "dafabet",
    "histats.com", "onclickads.net", "popads.net", "popcash.net", "adsterra.com",
    "mc.yandex.ru", "creative", "banner", "popup", "adserver", "syndication"
)

private const val AD_BLOCK_JS = """
(function() {
    try {
        if (!document.getElementById('streamflow-adblock-style')) {
            var style = document.createElement('style');
            style.id = 'streamflow-adblock-style';
            style.type = 'text/css';
            style.innerHTML = `
                [class*="ad-"], [class*="ads-"], [class*="advert"], 
                [id*="ad-"], [id*="ads-"], [id*="advert"],
                .ad, .ads, .advert, .advertisement,
                [class*="popup"], [id*="popup"],
                [class*="overlay"], [id*="overlay"],
                [class*="banner"], [id*="banner"],
                [class*="vsbet"], [id*="vsbet"],
                .vsbet, .banner, .popup, .overlay,
                iframe[src*="doubleclick"], iframe[src*="googlesyndication"],
                iframe[src*="facebook"], iframe[src*="adskeeper"],
                iframe[src*="propeller"], iframe[src*="exoclick"],
                iframe[src*="mgid"], iframe[src*="popin"],
                div[style*="z-index: 9999"], div[style*="z-index:9999"],
                div[style*="z-index: 2147483647"],
                [class*="interstitial"], [class*="preroll"],
                [class*="midroll"], [class*="postroll"] {
                    display: none !important;
                    visibility: hidden !important;
                    opacity: 0 !important;
                    pointer-events: none !important;
                    width: 0px !important;
                    height: 0px !important;
                }
            `;
            (document.head || document.documentElement).appendChild(style);
        }

        var cleanAndElevateVideo = function() {
            var selectors = [
                '[class*="ad-"]', '[class*="ads-"]', '[class*="advert"]',
                '[id*="ad-"]', '[id*="ads-"]', '[id*="advert"]',
                '.ad', '.ads', '.advert', '.advertisement',
                '[class*="popup"]', '[class*="overlay"]',
                '[class*="banner"]', '[id*="banner"]',
                '[class*="vsbet"]', '.vsbet', '[id*="vsbet"]',
                'iframe[src*="doubleclick"]', 'iframe[src*="googlesyndication"]',
                'iframe[src*="facebook"]', 'iframe[src*="adskeeper"]',
                'iframe[src*="propeller"]', 'iframe[src*="exoclick"]',
                'iframe[src*="mgid"]', 'iframe[src*="popin"]',
                '[class*="skip"]', '[id*="skip"]', '.skip-ad', '.skip-btn'
            ];
            selectors.forEach(function(sel) {
                try {
                    document.querySelectorAll(sel).forEach(function(el) {
                        if (el.tagName !== 'VIDEO' && el.tagName !== 'SOURCE') {
                            el.remove();
                        }
                    });
                } catch(e) {}
            });
            document.querySelectorAll('div[style]').forEach(function(el) {
                var z = parseInt(el.style.zIndex) || 0;
                if (z > 100 && el.querySelector('video') === null) {
                    el.remove();
                }
            });

            var v = document.querySelector('video');
            if (v) {
                v.style.position = 'fixed';
                v.style.top = '0px';
                v.style.left = '0px';
                v.style.width = '100vw';
                v.style.height = '100vh';
                v.style.zIndex = '2147483647';
                v.style.objectFit = 'contain';
                v.style.backgroundColor = '#000';
                if (v.paused) {
                    v.play().catch(function(){});
                }
            }
        };

        cleanAndElevateVideo();
        if (!window.__adBlockInterval) {
            window.__adBlockInterval = setInterval(cleanAndElevateVideo, 250);
        }
    } catch(e) {}
})();
"""

private const val AUTO_PLAY_JS = """
(function() {
    try {
        var v = document.querySelector('video');
        if (v) { v.play(); }
    } catch(e) {}
})();
"""

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun WatchScreen(
    viewModel: PlayerViewModel,
    slug: String,
    episode: Int,
    userRepo: UserDataRepository?,
    language: String = "vi",
    isInPip: Boolean = false,
    onBack: () -> Unit,
    onMovieClick: (String) -> Unit = {},
    onCategoryClick: (String) -> Unit = {},
    onEnterPip: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val colors = KvTheme.colors
    val context = LocalContext.current
    val activity = context.findActivity()
    val windowState = LocalWindowState.current

    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    var isTheater by rememberSaveable { mutableStateOf(false) }
    var dismissedTabletop by rememberSaveable { mutableStateOf(false) }
    var isControlsVisible by remember { mutableStateOf(true) }
    var userPaused by rememberSaveable { mutableStateOf(false) }
    var isFallbackToEmbed by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(windowState.isTabletop) {
        if (windowState.isTabletop) dismissedTabletop = false
    }

    val canToggleTheater = windowState.isLandscapeTwoPaneWatch && !windowState.isTabletop
    val theaterMode = isTheater && canToggleTheater

    LaunchedEffect(uiState.currentEpisode) {
        userPaused = false
    }

    DisposableEffect(activity) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            val prevLight = controller.isAppearanceLightStatusBars
            @Suppress("DEPRECATION")
            val prevStatusColor = window.statusBarColor
            controller.isAppearanceLightStatusBars = false
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.BLACK
            onDispose {
                controller.isAppearanceLightStatusBars = prevLight
                @Suppress("DEPRECATION")
                window.statusBarColor = prevStatusColor
            }
        } else {
            onDispose {}
        }
    }

    LaunchedEffect(isFullscreen) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (isFullscreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.window?.let { window ->
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    BackHandler(enabled = isFullscreen) {
        isFullscreen = false
    }

    LaunchedEffect(isControlsVisible) {
        if (isControlsVisible) {
            delay(4000)
            isControlsVisible = false
        }
    }

    LaunchedEffect(slug, episode) {
        viewModel.loadPlayer(slug, episode, userRepo)
    }

    val exoPlayer = remember {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000, // minBufferMs
                50_000, // maxBufferMs
                600,    // bufferForPlaybackMs: fast start
                1_500   // bufferForPlaybackAfterRebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .build()
    }

    var exoRetryCount by remember { mutableIntStateOf(0) }
    val maxRetries = 1
    var reprepareStream by remember { mutableStateOf<(() -> Unit)?>(null) }
    val retryHandler = remember { Handler(Looper.getMainLooper()) }

    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var hasRenderedFirstFrame by remember { mutableStateOf(false) }
    var preparedStreamKey by remember { mutableStateOf<String?>(null) }
    var preparedSubsKey by remember { mutableStateOf("") }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var playbackSpeed by rememberSaveable { mutableFloatStateOf(1f) }
    var seekFlash by remember { mutableStateOf<String?>(null) }
    var speedMenuOpen by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var currentCues by remember { mutableStateOf<List<Cue>>(emptyList()) }

    LaunchedEffect(playbackSpeed) {
        exoPlayer.setPlaybackSpeed(playbackSpeed)
    }

    LaunchedEffect(seekFlash) {
        if (seekFlash != null) {
            delay(750)
            seekFlash = null
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
            }

            override fun onRenderedFirstFrame() {
                hasRenderedFirstFrame = true
            }

            override fun onIsPlayingChanged(isNowPlaying: Boolean) {
                isPlaying = isNowPlaying
                if (isNowPlaying) {
                    userPaused = false
                }
            }

            override fun onCues(cueGroup: CueGroup) {
                currentCues = cueGroup.cues
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e(
                    "WatchScreen",
                    "ExoPlayer error (attempt ${exoRetryCount + 1}/$maxRetries): ${error.message}",
                    error
                )
                if (exoRetryCount < maxRetries && !isFallbackToEmbed) {
                    exoRetryCount++
                    exoPlayer.stop()
                    retryHandler.postDelayed({
                        reprepareStream?.invoke()
                    }, 500L)
                } else if (!viewModel.tryFailoverServer()) {
                    if (!uiState.fallbackEmbedUrl.isNullOrBlank()) {
                        Log.e("WatchScreen", "All servers failed, switching to WebView embed")
                        isFallbackToEmbed = true
                    } else {
                        exoPlayer.stop()
                        isBuffering = false
                    }
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            retryHandler.removeCallbacksAndMessages(null)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(isControlsVisible, isBuffering, isPlaying) {
        while (true) {
            if (!dragging) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            delay(500)
        }
    }

    val currentSource = uiState.source
    val shouldUseEmbed = currentSource != null && (currentSource.isEmbed || isFallbackToEmbed)

    LaunchedEffect(uiState.source?.streamUrl, uiState.currentEpisode) {
        isFallbackToEmbed = false
        hasRenderedFirstFrame = false
    }

    LaunchedEffect(shouldUseEmbed) {
        if (shouldUseEmbed) {
            retryHandler.removeCallbacksAndMessages(null)
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            preparedStreamKey = null
            preparedSubsKey = ""
        }
    }

    LaunchedEffect(uiState.source?.streamUrl, uiState.subtitles, uiState.currentEpisode, isFallbackToEmbed) {
        val source = uiState.source ?: return@LaunchedEffect
        if (source.isEmbed || isFallbackToEmbed) {
            if (userRepo != null) {
                viewModel.saveToHistory(userRepo)
            }
            return@LaunchedEffect
        }
        if (source.streamUrl.isEmpty()) return@LaunchedEffect

        val streamKey = "${uiState.currentEpisode}|${source.streamUrl}"
        val subsKey = uiState.subtitles.joinToString("|") { it.url }

        // Skip redundant re-prepare if stream already prepared with exact same subtitles
        if (preparedStreamKey == streamKey && preparedSubsKey == subsKey) {
            return@LaunchedEffect
        }
        val isSubtitleLateArrival = preparedStreamKey == streamKey && subsKey.isNotEmpty()
        if (preparedStreamKey == streamKey && subsKey.isEmpty()) {
            return@LaunchedEffect
        }

        try {
            val resumePos = if (isSubtitleLateArrival) exoPlayer.currentPosition.coerceAtLeast(0L) else 0L
            val resumePlayWhenReady = if (isSubtitleLateArrival) exoPlayer.playWhenReady else !userPaused

            exoRetryCount = 0
            retryHandler.removeCallbacksAndMessages(null)
            val httpDataSourceFactory = OkHttpDataSource.Factory(ApiClient.streamOkHttpClient)
                .setUserAgent("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36")
            val dataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)

            val subtitleConfigs = uiState.subtitles.map { sub ->
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                    .setMimeType(MimeTypes.TEXT_VTT)
                    .setLanguage(sub.lang)
                    .setLabel(sub.label)
                    .setSelectionFlags(
                        if (sub.default || sub.lang.equals("vi", ignoreCase = true)) C.SELECTION_FLAG_DEFAULT else 0
                    )
                    .build()
            }

            val mediaItem = MediaItem.Builder()
                .setUri(source.streamUrl)
                .apply {
                    if (com.kvnetflix.mobile.data.repository.MovieCache.isHlsUrl(source.streamUrl)) {
                        setMimeType(MimeTypes.APPLICATION_M3U8)
                    }
                }
                .setSubtitleConfigurations(subtitleConfigs)
                .build()

            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                .buildUpon()
                .setPreferredTextLanguage("vi")
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .build()

            val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

            val prepare: () -> Unit = {
                exoPlayer.setMediaSource(mediaSourceFactory.createMediaSource(mediaItem))
                if (resumePos > 0L) {
                    exoPlayer.seekTo(resumePos)
                }
                exoPlayer.prepare()
                exoPlayer.playWhenReady = resumePlayWhenReady
            }
            reprepareStream = prepare
            preparedStreamKey = streamKey
            preparedSubsKey = subsKey
            prepare()

            if (userRepo != null) {
                viewModel.saveToHistory(userRepo)
            }
        } catch (e: Exception) {
            Log.e("WatchScreen", "Player setup error", e)
            if (!viewModel.tryFailoverServer() && !uiState.fallbackEmbedUrl.isNullOrBlank()) {
                isFallbackToEmbed = true
            }
        }
    }

    if (uiState.isLoading && uiState.movie == null && uiState.previewMovie == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bgPrimary)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            AppleGlassIconButton(
                onClick = onBack,
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = if (language == "vi") "Quay lại" else "Back",
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp)
            )
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = colors.accent)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (language == "vi") "Đang tải stream..." else "Loading stream...",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        return
    }

    if (uiState.error != null && uiState.source == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bgPrimary)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            AppleGlassIconButton(
                onClick = onBack,
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = if (language == "vi") "Quay lại" else "Back",
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp)
            )
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = uiState.error ?: "Error loading stream",
                    color = colors.semanticRed,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { viewModel.retryStream() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    ),
                    shape = CircleShape,
                    modifier = Modifier.height(44.dp)
                ) {
                    Text(
                        text = if (language == "vi") "Thử lại" else "Retry",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        return
    }

    val hasEpisodes = (uiState.movie?.episodes?.size ?: 0) > 0
    val hasPrevEpisode = hasEpisodes && uiState.currentEpisode > 1
    val maxEpisodeNumber = uiState.movie?.episodes?.maxOfOrNull { it.number } ?: uiState.currentEpisode
    val hasNextEpisode = hasEpisodes && uiState.currentEpisode < maxEpisodeNumber

    val seekBy: (Long) -> Unit = { deltaMs ->
        val target = (exoPlayer.currentPosition + deltaMs)
            .coerceIn(0L, durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE)
        exoPlayer.seekTo(target)
        positionMs = target
    }

    val playerContent: @Composable (Modifier, Boolean) -> Unit = { playerModifier, hideOverlayControls ->
        Box(
            modifier = playerModifier
                .background(Color.Black)
                .focusable()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown || shouldUseEmbed) return@onPreviewKeyEvent false
                    when (keyEvent.key) {
                        Key.Spacebar, Key.K -> {
                            if (exoPlayer.isPlaying) {
                                exoPlayer.pause()
                                userPaused = true
                            } else {
                                exoPlayer.play()
                                userPaused = false
                            }
                            isControlsVisible = true
                            true
                        }
                        Key.DirectionLeft, Key.J -> {
                            seekBy(-10_000L)
                            seekFlash = "back"
                            isControlsVisible = true
                            true
                        }
                        Key.DirectionRight, Key.L -> {
                            seekBy(10_000L)
                            seekFlash = "forward"
                            isControlsVisible = true
                            true
                        }
                        Key.F -> {
                            isFullscreen = !isFullscreen
                            true
                        }
                        Key.M -> {
                            exoPlayer.volume = if (exoPlayer.volume == 0f) 1f else 0f
                            true
                        }
                        Key.Escape -> {
                            if (isFullscreen) {
                                isFullscreen = false
                                true
                            } else {
                                false
                            }
                        }
                        else -> false
                    }
                }
        ) {
            val posterRaw = (uiState.movie?.backdrop ?: uiState.movie?.thumbnail
                ?: uiState.previewMovie?.backdrop ?: uiState.previewMovie?.thumbnail).orEmpty()
            val backdropUrl = remember(posterRaw) {
                if (posterRaw.isNotBlank()) ApiClient.imageProxyUrl(posterRaw, 1280) else ""
            }

            if (shouldUseEmbed) {
                val embedSource = currentSource ?: return@Box
                val embedTargetUrl = uiState.fallbackEmbedUrl?.takeIf { it.isNotBlank() } ?: embedSource.streamUrl
                val webView = remember(context, embedTargetUrl) {
                    WebView(context).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.userAgentString =
                            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val url = request?.url?.toString()
                                    ?: return super.shouldInterceptRequest(view, request)
                                if (AD_BLOCK_DOMAINS.any { url.contains(it, ignoreCase = true) }) {
                                    return WebResourceResponse(
                                        "text/plain",
                                        "UTF-8",
                                        ByteArrayInputStream(ByteArray(0))
                                    )
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                view?.evaluateJavascript(AD_BLOCK_JS, null)
                                if (!userPaused) {
                                    view?.evaluateJavascript(AUTO_PLAY_JS, null)
                                }
                            }

                            override fun onReceivedSslError(
                                view: WebView?,
                                handler: SslErrorHandler?,
                                error: android.net.http.SslError?
                            ) {
                                handler?.proceed()
                            }
                        }

                        loadUrl(embedTargetUrl)
                    }
                }

                DisposableEffect(webView) {
                    onDispose {
                        (webView.parent as? ViewGroup)?.removeView(webView)
                        webView.destroy()
                    }
                }

                AndroidView(
                    factory = {
                        (webView.parent as? ViewGroup)?.removeView(webView)
                        webView
                    },
                    modifier = Modifier.fillMaxSize()
                )

                if (!hideOverlayControls && !isInPip) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xB3000000), Color.Transparent)
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .align(Alignment.TopStart),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppleGlassIconButton(
                            onClick = {
                                if (isFullscreen) isFullscreen = false else onBack()
                            },
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            clearVariant = true
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        if (!isFullscreen && canToggleTheater) {
                            AppleGlassIconButton(
                                onClick = { isTheater = !isTheater },
                                icon = if (theaterMode) Icons.Rounded.AspectRatio else Icons.Rounded.Crop169,
                                contentDescription = if (theaterMode) "Default view" else "Theater mode",
                                tint = if (theaterMode) colors.accent else Color.White,
                                clearVariant = true
                            )
                        }
                        AppleGlassIconButton(
                            onClick = { isFullscreen = !isFullscreen },
                            icon = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                            contentDescription = "Fullscreen",
                            clearVariant = true
                        )
                    }
                }
            } else if (currentSource != null) {
                val barsVisible = isControlsVisible && !hideOverlayControls && !isInPip

                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            this.player = exoPlayer
                            useController = false
                            keepScreenOn = true
                            setKeepContentOnPlayerReset(true)
                            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                            subtitleView?.visibility = View.GONE
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) {
                            view.player = exoPlayer
                        }
                    },
                    onRelease = { view ->
                        view.player = null
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Keep poster backdrop visible cleanly until ExoPlayer renders the very first video frame
                if (!hasRenderedFirstFrame && backdropUrl.isNotBlank()) {
                    AsyncImage(
                        model = backdropUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.35f))
                    )
                }

                if (currentCues.isNotEmpty() && !isInPip) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                bottom = if (barsVisible) {
                                    if (isFullscreen) 114.dp else 98.dp
                                } else {
                                    if (isFullscreen) 48.dp else 16.dp
                                }
                            ),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 24.dp)
                        ) {
                            currentCues.forEach { cue ->
                                cue.text?.let { text ->
                                    Box(
                                        modifier = Modifier
                                            .background(Color(0xB8000000), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = text.toString(),
                                            color = Color.White,
                                            fontSize = if (isFullscreen) 18.sp else 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center,
                                            lineHeight = if (isFullscreen) 24.sp else 18.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(hideOverlayControls) {
                            detectTapGestures(
                                onTap = {
                                    if (!hideOverlayControls) {
                                        isControlsVisible = !isControlsVisible
                                    }
                                },
                                onDoubleTap = { offset ->
                                    val goBack = offset.x < size.width / 2f
                                    seekBy(if (goBack) -10_000L else 10_000L)
                                    seekFlash = if (goBack) "back" else "forward"
                                }
                            )
                        }
                )

                if (seekFlash != null && !isInPip) {
                    LiquidGlassSurface(
                        modifier = Modifier.align(Alignment.Center),
                        shape = CircleShape,
                        clearVariant = true
                    ) {
                        Text(
                            text = if (seekFlash == "back") "-10s" else "+10s",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall.tabular(),
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                        )
                    }
                }

                if (isBuffering && !isInPip) {
                    CircularProgressIndicator(
                        color = colors.accent,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(44.dp)
                    )
                }

                // Top Clear Liquid Glass HUD
                AnimatedVisibility(
                    visible = barsVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xCC000000), Color(0x40000000), Color.Transparent)
                            )
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = 12.dp,
                                vertical = if (isFullscreen) 10.dp else 8.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppleGlassIconButton(
                            onClick = {
                                if (isFullscreen) isFullscreen = false else onBack()
                            },
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            clearVariant = true
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.movie?.title ?: "",
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (hasEpisodes) {
                                Text(
                                    text = if (language == "vi") "Tập ${uiState.currentEpisode}" else "Episode ${uiState.currentEpisode}",
                                    color = Color.White.copy(alpha = 0.78f),
                                    style = MaterialTheme.typography.labelMedium.tabular()
                                )
                            }
                        }

                        if (!isFullscreen && canToggleTheater) {
                            AppleGlassIconButton(
                                onClick = { isTheater = !isTheater },
                                icon = if (theaterMode) Icons.Rounded.AspectRatio else Icons.Rounded.Crop169,
                                contentDescription = if (theaterMode) "Default view" else "Theater mode",
                                tint = if (theaterMode) colors.accent else Color.White,
                                clearVariant = true
                            )
                        }

                        AppleGlassIconButton(
                            onClick = onEnterPip,
                            icon = Icons.Rounded.PictureInPicture,
                            contentDescription = "Picture in Picture",
                            clearVariant = true
                        )

                        AppleGlassIconButton(
                            onClick = { isFullscreen = !isFullscreen },
                            icon = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                            contentDescription = "Fullscreen",
                            clearVariant = true
                        )
                    }
                }

                // Bottom Clear Liquid Glass HUD
                AnimatedVisibility(
                    visible = barsVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0x66000000), Color(0xE6000000))
                            )
                        )
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatPlaybackTime(if (positionMs > 0) positionMs else 0L),
                                color = Color.White.copy(alpha = 0.88f),
                                style = MaterialTheme.typography.labelMedium.tabular()
                            )
                            Slider(
                                value = positionMs.toFloat()
                                    .coerceIn(0f, if (durationMs > 0) durationMs.toFloat() else 1f),
                                onValueChange = {
                                    dragging = true
                                    positionMs = it.toLong()
                                },
                                onValueChangeFinished = {
                                    dragging = false
                                    if (durationMs > 0) exoPlayer.seekTo(positionMs)
                                },
                                valueRange = 0f..(if (durationMs > 0) durationMs.toFloat() else 1f),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(if (isFullscreen) 36.dp else 28.dp)
                                    .padding(horizontal = 10.dp),
                                colors = SliderDefaults.colors(
                                    thumbColor = colors.accent,
                                    activeTrackColor = colors.accent,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                                )
                            )
                            Text(
                                text = formatPlaybackTime(durationMs),
                                color = Color.White.copy(alpha = 0.88f),
                                style = MaterialTheme.typography.labelMedium.tabular()
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box {
                                LiquidGlassSurface(
                                    modifier = Modifier
                                        .heightIn(min = 36.dp)
                                        .appleHoverable(CircleShape)
                                        .clickable { speedMenuOpen = true },
                                    shape = CircleShape,
                                    clearVariant = true,
                                    elevation = 4.dp
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 36.dp)
                                            .padding(horizontal = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = playbackSpeedLabel(playbackSpeed),
                                            color = if (playbackSpeed != 1f) colors.accent else Color.White,
                                            style = MaterialTheme.typography.labelMedium.tabular(),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = speedMenuOpen,
                                    onDismissRequest = { speedMenuOpen = false },
                                    containerColor = colors.bgElevated
                                ) {
                                    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { spd ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    playbackSpeedLabel(spd),
                                                    color = if (spd == playbackSpeed) colors.accentText else colors.textPrimary,
                                                    fontWeight = if (spd == playbackSpeed) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                playbackSpeed = spd
                                                speedMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        val transportSize = 44.dp
                        val playSize = if (isFullscreen) 60.dp else 52.dp
                        val transportIconSize = if (isFullscreen) 26.dp else 22.dp
                        val playIconSize = if (isFullscreen) 32.dp else 28.dp

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 2.dp,
                                    bottom = if (isFullscreen) 18.dp else 10.dp
                                ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (hasPrevEpisode) viewModel.changeEpisode(uiState.currentEpisode - 1)
                                },
                                modifier = Modifier
                                    .size(transportSize)
                                    .alpha(if (hasPrevEpisode) 1f else 0.35f),
                                enabled = hasPrevEpisode
                            ) {
                                Icon(
                                    Icons.Rounded.SkipPrevious,
                                    "Previous episode",
                                    tint = Color.White,
                                    modifier = Modifier.size(transportIconSize)
                                )
                            }
                            IconButton(
                                onClick = { seekBy(-10_000L) },
                                modifier = Modifier.size(transportSize)
                            ) {
                                Icon(
                                    Icons.Rounded.FastRewind,
                                    "Back 10 seconds",
                                    tint = Color.White,
                                    modifier = Modifier.size(transportIconSize)
                                )
                            }
                            AppleGlassIconButton(
                                onClick = {
                                    if (exoPlayer.isPlaying) {
                                        exoPlayer.pause()
                                        userPaused = true
                                    } else {
                                        exoPlayer.play()
                                        userPaused = false
                                    }
                                },
                                icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                clearVariant = true,
                                size = playSize,
                                iconSize = playIconSize
                            )
                            IconButton(
                                onClick = { seekBy(10_000L) },
                                modifier = Modifier.size(transportSize)
                            ) {
                                Icon(
                                    Icons.Rounded.FastForward,
                                    "Forward 10 seconds",
                                    tint = Color.White,
                                    modifier = Modifier.size(transportIconSize)
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (hasNextEpisode) viewModel.changeEpisode(uiState.currentEpisode + 1)
                                },
                                modifier = Modifier
                                    .size(transportSize)
                                    .alpha(if (hasNextEpisode) 1f else 0.35f),
                                enabled = hasNextEpisode
                            ) {
                                Icon(
                                    Icons.Rounded.SkipNext,
                                    "Next episode",
                                    tint = Color.White,
                                    modifier = Modifier.size(transportIconSize)
                                )
                            }
                        }
                    }
                }
            } else {
                // Optimistic instant player frame while stream URL resolves in background
                if (backdropUrl.isNotBlank()) {
                    AsyncImage(
                        model = backdropUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.42f))
                    )
                }
                if (!hideOverlayControls && !isInPip) {
                    AppleGlassIconButton(
                        onClick = {
                            if (isFullscreen) isFullscreen = false else onBack()
                        },
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = if (language == "vi") "Quay lại" else "Back",
                        clearVariant = true,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
                if (!isInPip) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = colors.accent,
                            modifier = Modifier.size(38.dp)
                        )
                        if (uiState.isResolvingStream) {
                            LiquidGlassSurface(
                                shape = CircleShape,
                                clearVariant = true
                            ) {
                                Text(
                                    text = if (language == "vi") "Đang kết nối stream..." else "Connecting stream...",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val movie = uiState.movie
    val preview = uiState.previewMovie

    val movieInfoBlock: @Composable (Modifier) -> Unit = { mod ->
        when {
            movie != null -> {
                WatchMovieInfoCard(
                    movie = movie,
                    isSaved = uiState.isSaved,
                    language = language,
                    onToggleSave = {
                        if (userRepo != null) viewModel.toggleMyList(userRepo)
                    },
                    modifier = mod
                )
            }
            preview != null -> {
                WatchPreviewInfoCard(
                    preview = preview,
                    isSaved = uiState.isSaved,
                    language = language,
                    onToggleSave = {
                        if (userRepo != null) viewModel.toggleMyList(userRepo)
                    },
                    modifier = mod
                )
            }
        }
    }

    val episodesBlock: @Composable (Dp) -> Unit = { horizontalPadding ->
        if (movie != null && !movie.episodes.isNullOrEmpty()) {
            WatchEpisodesSection(
                movie = movie,
                uiState = uiState,
                language = language,
                onEpisodeClick = { ep -> viewModel.changeEpisode(ep.number) },
                onServerChange = { server -> viewModel.changeServer(server) },
                horizontalPadding = horizontalPadding
            )
        } else if (uiState.isHydratingDetail) {
            WatchEpisodesPlaceholderSection(
                horizontalPadding = horizontalPadding,
                language = language
            )
        }
    }

    val genresBlock: @Composable (Dp) -> Unit = { horizontalPadding ->
        if (uiState.genres.isNotEmpty()) {
            WatchGenresSection(
                genres = uiState.genres,
                language = language,
                onCategoryClick = onCategoryClick,
                horizontalPadding = horizontalPadding
            )
        }
    }

    val tabletopSubtitle = remember(movie, uiState.currentEpisode, hasEpisodes) {
        buildString {
            if (hasEpisodes) append("Episode ${uiState.currentEpisode}")
            movie?.year?.takeIf { it > 0 }?.let { yr ->
                if (isNotEmpty()) append(" • ")
                append(yr)
            }
        }
    }

    WatchLayoutContainer(
        movie = movie,
        uiState = uiState,
        language = language,
        isFullscreen = isFullscreen,
        isInPip = isInPip,
        theaterMode = theaterMode,
        dismissedTabletop = dismissedTabletop,
        shouldUseEmbed = shouldUseEmbed,
        onShowTabletopControls = { dismissedTabletop = false },
        onMovieClick = onMovieClick,
        playerContent = playerContent,
        tabletopControlsContent = { mod ->
            KvTabletopVideoControls(
                player = exoPlayer,
                title = movie?.title.orEmpty(),
                subtitle = tabletopSubtitle,
                hasPrevEpisode = hasPrevEpisode,
                hasNextEpisode = hasNextEpisode,
                playbackSpeed = playbackSpeed,
                onPlaybackSpeedChange = { playbackSpeed = it },
                onPreviousEpisode = {
                    if (hasPrevEpisode) viewModel.changeEpisode(uiState.currentEpisode - 1)
                },
                onNextEpisode = {
                    if (hasNextEpisode) viewModel.changeEpisode(uiState.currentEpisode + 1)
                },
                onFullscreen = { isFullscreen = true },
                onClose = { dismissedTabletop = true },
                onUserPausedChanged = { userPaused = it },
                modifier = mod
            )
        },
        movieInfoBlock = movieInfoBlock,
        episodesBlock = episodesBlock,
        genresBlock = genresBlock
    )
}

@Composable
fun WatchLayoutContainer(
    movie: MovieDetail?,
    uiState: PlayerUiState,
    language: String,
    isFullscreen: Boolean,
    isInPip: Boolean,
    theaterMode: Boolean,
    dismissedTabletop: Boolean,
    shouldUseEmbed: Boolean,
    onShowTabletopControls: () -> Unit,
    onMovieClick: (String) -> Unit,
    playerContent: @Composable (Modifier, Boolean) -> Unit,
    tabletopControlsContent: @Composable (Modifier) -> Unit,
    movieInfoBlock: @Composable (Modifier) -> Unit,
    episodesBlock: @Composable (Dp) -> Unit,
    genresBlock: @Composable (Dp) -> Unit
) {
    val colors = KvTheme.colors
    val windowState = LocalWindowState.current

    when {
        isFullscreen || isInPip -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                playerContent(Modifier.fillMaxSize(), isInPip)
            }
        }

        windowState.isTabletop -> {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                val topPaneHeight = if (windowState.hingeTopDp > 120f) {
                    windowState.hingeTopDp.dp
                } else {
                    maxHeight * 0.5f
                }
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(topPaneHeight)
                            .background(Color.Black)
                            .statusBarsPadding()
                    ) {
                        playerContent(Modifier.fillMaxSize(), !dismissedTabletop && !shouldUseEmbed)
                    }
                    if (windowState.hingeHeightDp > 0f) {
                        Spacer(modifier = Modifier.height(windowState.hingeHeightDp.dp))
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (!dismissedTabletop && !shouldUseEmbed) {
                            tabletopControlsContent(Modifier.fillMaxSize())
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(colors.bgPrimary)
                                    .navigationBarsPadding()
                            ) {
                                if (!shouldUseEmbed) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .heightIn(min = 44.dp)
                                                .clip(CircleShape)
                                                .background(colors.bgSecondary)
                                                .border(0.5.dp, colors.borderSubtle, CircleShape)
                                                .clickable(onClick = onShowTabletopControls)
                                                .padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Tune,
                                                contentDescription = null,
                                                tint = colors.accentText,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = if (language == "vi") "Hiện điều khiển" else "Show video controls",
                                                color = colors.textPrimary,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }
                                }

                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(2),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentPadding = PaddingValues(bottom = 24.dp)
                                ) {
                                    gridWatchDetailsItems(
                                        movie = movie,
                                        uiState = uiState,
                                        language = language,
                                        movieInfoBlock = movieInfoBlock,
                                        episodesBlock = episodesBlock,
                                        genresBlock = genresBlock,
                                        onMovieClick = onMovieClick
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        windowState.isFoldablePortraitWatch -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.bgPrimary)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black)
                        .windowInsetsTopHeight(WindowInsets.statusBars)
                )
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val playerHeight = min(maxWidth * 9f / 16f, maxHeight * 0.52f)
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(playerHeight)
                                .background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) {
                            playerContent(Modifier.fillMaxSize(), false)
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .navigationBarsPadding(),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            gridWatchDetailsItems(
                                movie = movie,
                                uiState = uiState,
                                language = language,
                                movieInfoBlock = movieInfoBlock,
                                episodesBlock = episodesBlock,
                                genresBlock = genresBlock,
                                onMovieClick = onMovieClick
                            )
                        }
                    }
                }
            }
        }

        windowState.isLandscapeTwoPaneWatch -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.bgPrimary),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 1600.dp)
                        .fillMaxSize()
                        .background(colors.bgPrimary)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black)
                            .windowInsetsTopHeight(WindowInsets.statusBars)
                    )

                    val sidePanelContent: LazyListScope.() -> Unit = {
                        if ((movie != null && !movie.episodes.isNullOrEmpty()) || uiState.isHydratingDetail) {
                            item {
                                episodesBlock(0.dp)
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }
                        if (uiState.recommendations.isNotEmpty()) {
                            item {
                                WatchRecommendationsHeader(
                                    language = language,
                                    horizontalPadding = 0.dp
                                )
                            }
                            itemsIndexed(
                                items = uiState.recommendations,
                                key = { idx, rec -> "rec_${rec.slug}_$idx" }
                            ) { _, rec ->
                                CompactMovieRow(
                                    movie = rec,
                                    onClick = { onMovieClick(rec.slug) }
                                )
                            }
                        }
                    }

                    if (theaterMode) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            val playerHeight = min(maxWidth * 9f / 16f, maxHeight * 0.72f)
                            val playerWidth = playerHeight * 16f / 9f
                            Column(modifier = Modifier.fillMaxSize()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(playerHeight)
                                        .background(Color.Black),
                                    contentAlignment = Alignment.Center
                                ) {
                                    playerContent(
                                        Modifier
                                            .width(playerWidth)
                                            .fillMaxHeight(),
                                        false
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .navigationBarsPadding()
                                ) {
                                    LazyColumn(
                                        modifier = Modifier
                                            .weight(0.65f)
                                            .fillMaxHeight(),
                                        contentPadding = PaddingValues(bottom = 24.dp)
                                    ) {
                                        item { movieInfoBlock(Modifier.padding(18.dp)) }
                                        item { genresBlock(18.dp) }
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .weight(0.35f)
                                            .fillMaxHeight()
                                            .padding(start = 6.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                                        shape = RoundedCornerShape(20.dp),
                                        color = colors.bgSecondary,
                                        border = BorderStroke(0.5.dp, colors.borderSubtle)
                                    ) {
                                        LazyColumn(
                                            modifier = Modifier.fillMaxSize(),
                                            contentPadding = PaddingValues(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                            content = sidePanelContent
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val useHingeSplit = windowState.isBook && windowState.hingeStartDp > 200f
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                        ) {
                            val leftModifier = if (useHingeSplit) {
                                Modifier.width(windowState.hingeStartDp.dp)
                            } else {
                                Modifier.weight(0.65f)
                            }
                            BoxWithConstraints(modifier = leftModifier.fillMaxHeight()) {
                                val playerHeight = min(maxWidth * 9f / 16f, maxHeight * 0.64f)
                                val playerWidth = playerHeight * 16f / 9f
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(playerHeight)
                                            .background(Color.Black),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        playerContent(
                                            Modifier
                                                .width(playerWidth)
                                                .fillMaxHeight(),
                                            false
                                        )
                                    }
                                    LazyColumn(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentPadding = PaddingValues(bottom = 24.dp)
                                    ) {
                                        item { movieInfoBlock(Modifier.padding(18.dp)) }
                                        item { genresBlock(18.dp) }
                                    }
                                }
                            }

                            if (useHingeSplit && windowState.hingeWidthDp > 0f) {
                                Spacer(modifier = Modifier.width(windowState.hingeWidthDp.dp))
                            }

                            val rightModifier = if (useHingeSplit) {
                                Modifier.weight(1f)
                            } else {
                                Modifier.weight(0.35f)
                            }
                            Surface(
                                modifier = rightModifier
                                    .fillMaxHeight()
                                    .padding(start = 6.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                                shape = RoundedCornerShape(20.dp),
                                color = colors.bgSecondary,
                                border = BorderStroke(0.5.dp, colors.borderSubtle)
                            ) {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    content = sidePanelContent
                                )
                            }
                        }
                    }
                }
            }
        }

        else -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.bgPrimary)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black)
                        .windowInsetsTopHeight(WindowInsets.statusBars)
                )
                playerContent(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                    false
                )
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    item { movieInfoBlock(Modifier.padding(16.dp)) }
                    if ((movie != null && !movie.episodes.isNullOrEmpty()) || uiState.isHydratingDetail) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            episodesBlock(16.dp)
                        }
                    }
                    if (uiState.recommendations.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(22.dp))
                            MovieRow(
                                title = if (language == "vi") "Có thể bạn cũng thích" else "You May Also Like",
                                movies = uiState.recommendations,
                                onClick = { onMovieClick(it.slug) }
                            )
                        }
                    }
                    if (uiState.genres.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(22.dp))
                            genresBlock(16.dp)
                        }
                    }
                }
            }
        }
    }
}

private fun LazyGridScope.gridWatchDetailsItems(
    movie: MovieDetail?,
    uiState: PlayerUiState,
    language: String,
    movieInfoBlock: @Composable (Modifier) -> Unit,
    episodesBlock: @Composable (Dp) -> Unit,
    genresBlock: @Composable (Dp) -> Unit,
    onMovieClick: (String) -> Unit
) {
    item(span = { GridItemSpan(maxLineSpan) }) {
        movieInfoBlock(Modifier.padding(16.dp))
    }
    if ((movie != null && !movie.episodes.isNullOrEmpty()) || uiState.isHydratingDetail) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            episodesBlock(16.dp)
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
    if (uiState.genres.isNotEmpty()) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            genresBlock(16.dp)
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
    if (uiState.recommendations.isNotEmpty()) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            WatchRecommendationsHeader(
                language = language,
                horizontalPadding = 16.dp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        gridItemsIndexed(
            items = uiState.recommendations,
            key = { idx, rec -> "grec_${rec.slug}_$idx" }
        ) { idx, rec ->
            HorizontalMovieCard(
                movie = rec,
                onClick = { onMovieClick(rec.slug) },
                width = null,
                modifier = Modifier.padding(
                    start = if (idx % 2 == 0) 16.dp else 6.dp,
                    end = if (idx % 2 == 0) 6.dp else 16.dp,
                    bottom = 12.dp
                )
            )
        }
    }
}

@Composable
fun WatchMovieInfoCard(
    movie: MovieDetail,
    isSaved: Boolean,
    language: String = "vi",
    onToggleSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    WatchInfoCardBody(
        slug = movie.slug,
        title = movie.title,
        originalTitle = movie.originalTitle,
        quality = movie.quality,
        year = movie.year,
        country = movie.country,
        description = movie.description,
        isSaved = isSaved,
        language = language,
        onToggleSave = onToggleSave,
        modifier = modifier
    )
}

@Composable
fun WatchPreviewInfoCard(
    preview: Movie,
    isSaved: Boolean,
    language: String = "vi",
    onToggleSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    WatchInfoCardBody(
        slug = preview.slug,
        title = preview.title,
        originalTitle = preview.originalTitle,
        quality = preview.quality,
        year = preview.year,
        country = null,
        description = preview.description.orEmpty(),
        isSaved = isSaved,
        language = language,
        onToggleSave = onToggleSave,
        modifier = modifier
    )
}

@Composable
private fun WatchInfoCardBody(
    slug: String,
    title: String,
    originalTitle: String?,
    quality: String?,
    year: Int?,
    country: String?,
    description: String,
    isSaved: Boolean,
    language: String,
    onToggleSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KvTheme.colors
    var expandedDesc by remember(slug) { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.bgSecondary,
        border = BorderStroke(0.5.dp, colors.borderSubtle),
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.headlineMedium
                    )
                    if (!originalTitle.isNullOrBlank() && originalTitle != title) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = originalTitle,
                            color = colors.textMuted,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quality?.takeIf { it.isNotBlank() }?.let { q ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.bgTertiary)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = q,
                                    color = colors.textPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        year?.takeIf { it > 0 }?.let { yr ->
                            Text(
                                text = "$yr",
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall.tabular()
                            )
                        }
                        country?.takeIf { it.isNotBlank() }?.let { c ->
                            Text(
                                text = "• $c",
                                color = colors.textMuted,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Prominent single Save/Saved capsule button (>= 44dp)
                Row(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(CircleShape)
                        .background(if (isSaved) colors.accentBg else colors.bgTertiary)
                        .border(
                            0.5.dp,
                            if (isSaved) colors.accent else colors.borderSubtle,
                            CircleShape
                        )
                        .appleHoverable(CircleShape)
                        .clickable(role = Role.Button, onClick = onToggleSave)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Rounded.Check else Icons.Rounded.Add,
                        contentDescription = if (isSaved) "Saved" else "Save",
                        tint = if (isSaved) colors.accentText else colors.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = when {
                            isSaved && language == "vi" -> "Đã lưu"
                            isSaved -> "Saved"
                            language == "vi" -> "Lưu"
                            else -> "Save"
                        },
                        color = if (isSaved) colors.accentText else colors.textPrimary,
                        style = MaterialTheme.typography.labelLarge,
                        fontSize = 13.sp
                    )
                }
            }

            if (description.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                val cleanDesc = remember(description) { description.stripHtml() }
                Text(
                    text = cleanDesc,
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = if (expandedDesc) Int.MAX_VALUE else 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { expandedDesc = !expandedDesc }
                )
            }
        }
    }
}

@Composable
private fun WatchEpisodesPlaceholderSection(
    horizontalPadding: Dp,
    language: String = "vi"
) {
    val colors = KvTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        AppleSectionHeader(
            title = if (language == "vi") "Danh sách tập" else "Episodes",
            subtitle = if (language == "vi") "Đang tải..." else "Loading...",
            horizontalPadding = horizontalPadding
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            repeat(6) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.bgSecondary)
                        .border(0.5.dp, colors.borderSubtle, RoundedCornerShape(12.dp))
                )
            }
        }
    }
}

@Composable
fun WatchEpisodesSection(
    movie: MovieDetail,
    uiState: PlayerUiState,
    language: String = "vi",
    onEpisodeClick: (com.kvnetflix.mobile.data.model.Episode) -> Unit,
    onServerChange: (String) -> Unit,
    horizontalPadding: Dp
) {
    val episodes = movie.episodes ?: return
    val filteredCount = if (uiState.selectedServer.isNotEmpty()) {
        episodes.count { it.serverName == uiState.selectedServer }
    } else {
        episodes.size
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        AppleSectionHeader(
            title = if (language == "vi") "Danh sách tập" else "Episodes",
            subtitle = if (language == "vi") {
                "$filteredCount tập"
            } else if (filteredCount == 1) {
                "1 episode"
            } else {
                "$filteredCount episodes"
            },
            horizontalPadding = horizontalPadding
        )
        Spacer(modifier = Modifier.height(6.dp))
        EpisodeGrid(
            episodes = episodes,
            currentEpisode = uiState.currentEpisode,
            onEpisodeClick = onEpisodeClick,
            servers = uiState.servers,
            selectedServer = uiState.selectedServer,
            onServerChange = onServerChange,
            horizontalPadding = horizontalPadding,
            language = language
        )
    }
}

@Composable
fun WatchGenresSection(
    genres: List<Category>,
    language: String,
    onCategoryClick: (String) -> Unit,
    horizontalPadding: Dp
) {
    val colors = KvTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        AppleSectionHeader(
            title = if (language == "vi") "Thể loại" else "Categories",
            horizontalPadding = horizontalPadding
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            genres.forEach { genre ->
                val label = Constants.GENRES.find { it.id == genre.Slug }?.let {
                    if (language == "vi") it.vi else it.en
                } ?: when (genre.Slug) {
                    "hoat-hinh" -> if (language == "vi") "Hoạt Hình" else "Animation"
                    "tv-shows" -> "TV Shows"
                    else -> genre.Name
                }

                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(CircleShape)
                        .background(colors.bgSecondary)
                        .border(0.5.dp, colors.borderSubtle, CircleShape)
                        .appleHoverable(CircleShape)
                        .clickable { onCategoryClick(genre.Slug) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.labelLarge,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun WatchRecommendationsHeader(
    language: String,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier
) {
    AppleSectionHeader(
        title = if (language == "vi") "Có thể bạn cũng thích" else "You May Also Like",
        horizontalPadding = horizontalPadding,
        modifier = modifier
    )
}

private fun formatPlaybackTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

private fun playbackSpeedLabel(speed: Float): String {
    val str = if (speed % 1f == 0f) speed.toInt().toString() else speed.toString()
    return "${str}x"
}
