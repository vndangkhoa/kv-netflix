# Changelog

All notable changes to this project will be documented in this file.

## [v1.8.3] - 2026-12-07
### Fixed
- **First-Load Home Screen Layout & `serverUrl` Startup Race (`MainActivity.kt`, `AppNavigation.kt`, `HomeViewModel.kt`, `HomeScreen.kt`)**:
  - Eliminated the cold-start race where `userRepo.serverUrl.collect` triggered `HomeViewModel.onServerUrlChanged()`, cancelled initial `loadHome()`, and reset `isLoading = false` while `heroMovies` and `categoryMovies` were still empty — which caused `"Tiếp tục xem"` (`Continue Watching`) to render directly beneath the status bar and floating Liquid Glass top tab bar on tablets/foldables.
  - Gated initial `HomeScreen` fetch and `MainActivity` remote auth sync on `userRepo.serverUrl` readiness so cold starts keep displaying `HomeSkeletonLoading` until the configured server URL loads.
  - Updated `HomeViewModel.onServerUrlChanged()` to preserve active loading state and automatically re-trigger `loadHome()` when a load has already been requested or is in progress.
  - Added defensive top chrome clearance (`chromePadding.top + 8.dp`) and guarded `HeroCarousel` in `HomePageContent` whenever `heroMovies` is empty so content never overlaps floating navigation bars or the status bar.

### Changed
- Bumped Android Phone app version to `v1.8.3` (`versionCode: 30`).

## [v1.8.2] - 2026-12-06
### Improved
- **Instant Android Watch Opening, Multi-Layer Caching & Fast-Start Playback (`android-app`)**:
  - **Multi-Layer SWR, Singleflight & Stream Probe Caching (`MovieCache.kt`, `MovieRepository.kt`)**: Added stale-while-revalidate caches with singleflight request coalescing for movie details (`5m` fresh / `30m` stale), home & explore catalogs, genres/countries, tapped movie previews, and direct HLS/MP4 stream probes (`10m` TTL, 3.5s fast direct CDN probe with automatic `/api/stream` backend proxy fallback).
  - **Shared HTTP/2 Connection Pool & Expanded Coil Cache (`ApiClient.kt`, `KvNetflixApp.kt`)**: Exposed shared `okHttpClient` & `streamOkHttpClient` backed by `ConnectionPool(16, 5m)` and `Dispatcher(48, 16)`, wired Coil `ImageLoader` to share the pool with `30%` memory cache, `100 MB` disk cache, and `120ms` crossfade, and fed ExoPlayer with `OkHttpDataSource.Factory(ApiClient.streamOkHttpClient)`.
  - **Instant Optimistic Watch Screen & Backdrop Display (`WatchScreen.kt`, `MovieCard.kt`, `HeroCarousel.kt`, `CompactMovieRow.kt`)**: Seeded clicked movie previews across cards, hero buttons, and recommendation rows so `WatchScreen` opens immediately without the full-screen `"Đang tải stream..."` blocking spinner; displayed the movie backdrop behind `PlayerView` until `onRenderedFirstFrame()` and shimmering episode placeholders while details hydrate.
  - **Fast-Start Playback & Failover (`PlayerViewModel.kt`, `WatchScreen.kt`)**: Tuned `DefaultLoadControl` (`600ms` initial playback buffer / `1500ms` rebuffer), moved sidecar subtitle fetching off the critical start path with position-preserving attachment, added concurrent server racing, fast `500ms` server failover, real `fallbackEmbedUrl` WebView fallback, background Episode `N+1` stream warming, and 2-wave `HomeViewModel` loading with Hero top-3 detail prefetching.

### Changed
- Bumped Android Phone app version to `v1.8.2` (`versionCode: 29`).

## [v1.0.0-42] - 2026-12-06
### Improved
- **Instant Thumbnail Navigation, Multi-Layer Caching & Fast-Start Playback**:
  - **Backend SWR, Singleflight & Manifest Caching (`backend/internal/api/cache.go`, `handlers.go`)**: Added thread-safe stale-while-revalidate caches with singleflight request coalescing for `/api/videos/home` (5m fresh / 30m stale), `/api/videos/search` (3m fresh / 15m stale), `/api/videos/{slug}` (10m fresh / 60m stale), genres/countries (30m fresh), and rewritten HLS `.m3u8` manifests (`manifestCache`, 30s TTL with `X-KV-Cache` headers); added background warming of top-6 movie details and first-episode master/variant `.m3u8` playlists; invalidated caches cleanly on addon changes.
  - **Backend HTTP Compression & Static Asset Headers (`backend/cmd/server/main.go`)**: Enabled gzip middleware across JSON, HTML, JS, CSS, SVG, M3U8, VTT, and WebManifest responses, plus `immutable` 1-year caching on `/assets/` and `no-cache` on `index.html` / `sw.js`.
  - **Code Splitting & Bundle Isolation (`Home.tsx`, `Watch.tsx`, `vite.config.ts`)**: Decoupled `Home` from `WatchPage`/`hls.js`/`plyr` into manual `vendor-react`, `vendor-icons`, and `vendor-player` chunks (reducing main entry chunk from `736 KB` to `32.5 KB` / `11.7 KB` gzip) and switched Workbox `/api/videos/` runtime caching to `StaleWhileRevalidate`.
  - **Instant Thumbnail Click & Predictive Prefetching (`frontend-react/src/services/cache.ts`, `MovieCard.tsx`, `Hero.tsx`, `MovieDetailPage.tsx`, `WatchPage.tsx`)**: Seeded clicked movie metadata via route state and preview cache so detail and watch stages paint immediately at frame 0 without blocking spinners; prefetched chunks, backdrops, movie details, and direct HLS probes on hover/touch intent, unified proxied image widths for 100% browser cache hits, and eliminated duplicate `/api/videos/{slug}` requests in `Watch.tsx`.
  - **Faster Playback Startup & Next-Episode Pre-Warming (`useWatchMovie.ts`)**: Added `streamProbeMem` fast-path reuse, removed `Range` header from `.m3u8` probes so `hls.js` shares the cached manifest response, tuned `Hls` (`startFragPrefetch`, `abrEwmaDefaultEstimate`, tightened timeouts/retries), and added background Episode `N+1` stream pre-probing.

### Changed
- Bumped Docker container image tag and SPK package version to `1.0.0-42` (standalone SPK `1.0.0-0007`).

## [v1.0.0-41] - 2026-12-06
### Added
- **Apple HIG 2026 Liquid Glass Web & PWA Redesign (`frontend-react`)**:
  - **Adaptive Navigation Architecture**: Collapsible frosted sidebar on desktop (`>=1200px`), centered Liquid Glass floating pill on tablets (`768px–1199px`), compact left-edge vertical rail on foldable/mobile landscape (`max-height: 540px`, hiding both bottom and tablet pills to maximize 16:9 canvas), and iOS floating capsule bottom tab bar on mobile and foldable cover screens (`<768px`) with 44pt+ touch targets and `safe-area-inset-*` spacing.
  - **Foldable & Dual-Screen Support**: Added `@media (horizontal-viewport-segments: 2)` split-grid layout (`.fold-split-grid`) respecting CSS `env(viewport-segment-*)` hinge bounds and responsive multi-pose viewports (`360px` cover, `720px` unfolded inner, `844x390` landscape).
  - **Liquid Glass Material & Color System**: Redesigned `index.css`, `tailwind.config.js`, and `ThemeContext.tsx` around Apple Dark `#0B0C10` & Light `#F5F5F7` canvas tokens, `#F5C451` warm gold accent with `12.6:1` dark-ink contrast (`--accent-contrast`), two-layer `.liquid-glass` / `.liquid-glass-clear` / `.liquid-glass-bar` surfaces, and automatic `@media (prefers-reduced-transparency: reduce)`, `(prefers-contrast: more)`, and `(prefers-reduced-motion: reduce)` fallbacks.
  - **PWA & Command Search Experience**: Updated `vite.config.ts` (`VitePWA` manifest `#0B0C10`, 5 app shortcuts, Workbox caching with `/api/stream` `NetworkOnly`), `index.html` (`viewport-fit=cover`, Apple touch/PWA tags), layered obsidian/gold SVG + 6 PNG icons (`favicon-16x16.png`, `favicon-32x32.png`, `apple-touch-icon.png`, `pwa-192x192.png`, `pwa-512x512.png`, `pwa-maskable-512x512.png`), `usePWAInstall` hook, and `SearchSheet` (`/` or `Cmd/Ctrl+K`) modal.
  - **All Pages & Components**: Rebuilt `Layout`, `Navbar`, `Footer`, `Modal`, `AppDownloadModal`, `Hero` (with loading skeleton + light-mode scrim), `MovieCard`, `MovieRow`, `MobileGenreBar`, `ChartColumns`, `HomeContent`, `FAQSection`, `MovieDetailPage`, `WatchPage` (preserving Plyr/HLS/MP4/embed/WebOS logic), `CatalogPage`, `SchedulePage`, `ActorPage`, `MyList`, `ExtensionsPage`, auth/device pairing pages, and `ListHome`.

### Changed
- Bumped Docker container image tag and SPK package version to `1.0.0-41` (standalone SPK `1.0.0-0006`).

## [v1.8.1] - 2026-12-05
### Fixed & Improved
- **Non-Wrapping Tab Headers (`Phim Lẻ` / `Movies` / `Series` / `Search` / `Library` / `Settings`)**:
  - Updated compact-phone `CategoryPageContent` to a 2-row Apple Large Title header so titles sit cleanly on one line with `TopUtilityCluster` on row 1 and the title count + sort pill on row 2; enforced single-line `TextOverflow.Ellipsis` across all top-level headers.
- **0ms Tab Caching & Scroll Restoration**:
  - Cached Home and per-category catalogs in `HomeViewModel` (5-minute TTL) and `Explore` in `MyListViewModel` (5-minute TTL), preserved scroll positions per tab (`Home`, `Movies`, `Series`, genres), and stopped redundant `Home` route pops in `MainActivity`.
- **Faster Initial & Cold Category Loads**:
  - Initialized `OkHttpClient` lazily after `ApiClient.init(context)` so the 25MB HTTP disk cache and `ConnectionPool(10)` / `Dispatcher` (`12` per-host, `32` total) are active; streamed `mainCategories` progressively onto Home and published category page 1 immediately while remaining pages load concurrently in the background.

### Changed
- Bumped Android Phone app version to `v1.8.1` (`versionCode: 28`).

## [v1.8.0] - 2026-12-05
### Added
- **Apple HIG Adaptive Android Redesign (`v1.8.0`, `versionCode: 27`)**:
  - **Adaptive Chrome Across Form Factors**: Floating Liquid Glass bottom pill tab bar with detached Search orb (`CompactPhone`), collapsible vertical rail (`CompactLandscape`), floating top glass tab bar (`FoldablePortrait` & `Tabletop`), and collapsible sidebar (`Tablet`, `Desktop`, & `FoldableBook`), plus `Ctrl/Meta+K` Search and `Ctrl/Meta+,` Settings desktop shortcuts.
  - **Editorial Light & Obsidian Dark System**: Automatic system Dark (`Obsidian Cinema`) and Light (`Editorial Alabaster`) themes with transparent edge-to-edge bars, Apple HIG typography (`AppTypography`), `AppleGroupedSection`/`AppleSegmentedControl` inset grouped surfaces, and full-bleed `HeroCarousel` with status-bar luminance adaptation.
  - **Redesigned Screens & Shimmering Skeletons**: Dedicated `SearchScreen` genre browser & instant results grid, revamped `MyListScreen` library/account/device management, `SettingsScreen` with Apple-styled external scraper provider sources (`Provider Sources` / `Nguồn phim ngoài`), `LoginScreen`/`RegisterScreen`/`DeviceScreens`, Clear Liquid Glass `WatchScreen` player HUD, and high-contrast Light/Dark shimmer skeleton loading.

### Changed
- Bumped Android Phone app version to `v1.8.0` (`versionCode: 27`).

## [v9.3.7] - 2026-11-21
### Added
- **Android Phone, Foldable & Tablet Adaptive UI (`v1.6.0`, `versionCode: 23`)**:
  - **Flex / Tabletop Mode**: Added Jetpack WindowManager `FoldingFeature` posture detection with `KvTabletopVideoControls` lower-half control sheet (episode skip, `±10s`, speed cycle, scrub bar, mute, and fullscreen) while keeping the upper half unobstructed for playback.
  - **Unfolded Foldable Portrait Watch**: Pure-black status strip with white icons, pinned 16:9 player, full-span metadata/episodes/genres, and 2-column 16:9 recommendations grid.
  - **Unfolded Foldable Landscape, Book Posture & Tablet Watch**: 2-pane layout (pinned player + movie info/genres on left, elevated episodes + `CompactMovieRow` side panel on right) with Theater Mode toggle and hoisted `ExoPlayer` / `WebView` instances for uninterrupted playback across fold/rotate/theater switches.
  - **Adaptive Navigation Chrome**: Centered `560.dp` `BottomTabBar` (`>= 60.dp` height, bilingual `EN`/`VI` labels) on phones and foldables; fixed `88.dp` `KvNavigationRail` on large landscape tablets (`>= 960dp`); adaptive `Navbar` with `KV-NETFLIX` wordmark and `540.dp` capped search bar.
  - **Responsive Grids & Screens**: Adaptive poster grids (`2` / `3–4` / `4–6` columns), responsive `HeroCarousel`, non-lazy chunked `EpisodeGrid`, `720.dp` readable width caps on Settings & Account, scrollable/IME-safe auth cards, and `KvOnAccent` (`#191B24`) contrast on `#FFD875` surfaces.

### Changed
- Bumped Android Phone app version to `v1.6.0` (`versionCode: 23`).
- Bumped Docker container image tag to `1.0.0-32` and SPK package version to `1.0.0-35`.

## [v9.3.6] - 2026-10-24
### Fixed
- **WebVTT Subtitle Timestamp Normalization & Proxy (`GET /api/stream/vtt`)**:
  - Fixed VSMOV sidecar `.vtt` subtitles that contain SRT comma millisecond separators (`00:01:30,780` -> `00:01:30.780`) via `NormalizeWebVTT` and `StreamSubtitleVTT`, ensuring strict W3C WebVTT compliance across Web HTML5 `<track>`, Android Mobile/TV ExoPlayer, and iOS AVPlayer.
  - Rewrote sidecar subtitle track URLs returned by `GET /api/stream/subtitles` and movie detail endpoints through `/api/stream/vtt?url=...` with permissive CORS headers and upstream `Referer` spoofing; cleaned VSMOV server labels.
- **Plyr Caption Overlay & Track Synchronization (`WatchPage.tsx` / `useWatchMovie.ts`)**:
  - Synchronized `plyr.currentTrack`, `.plyr--captions-active`, and `TextTrack.mode` (including iOS native fullscreen `webkitbeginfullscreen` / `webkitendfullscreen` handling) so Vietnamese sidecar, custom, and HLS subtitles render reliably regardless of browser UI locale.

### Changed
- Bumped Docker container image tag to `1.0.0-31` and SPK package version to `1.0.0-34` (standalone SPK `1.0.0-0005`).

## [v9.3.5] - 2026-09-22
### Added
- **Native VSMOV Sidecar Subtitle Integration (Android Mobile & Android TV)**:
  - Extended Android Mobile (`v1.5.1`) and Android TV (`v1.4.6`) clients to query and stream native sidecar WebVTT subtitles directly from the KV Netflix backend via `GET /api/stream/subtitles?embedUrl=...`.
  - Injected external subtitle tracks via ExoPlayer's `DefaultMediaSourceFactory` using `MediaItem.SubtitleConfiguration` with `MimeTypes.APPLICATION_M3U8`.
  - Implemented custom elevated Compose Subtitle Overlays (styled with rounded dark pill background `Color(0x99000000)`, high-contrast text shadow, and crisp bold typography `18.sp` on mobile / `24.sp` on TV) replacing ExoPlayer's default low-position subtitle view.
  - Added smart anti-collision layout adjustments: subtitle overlays dynamically raise higher when player controls are visible (Mobile: 48dp hidden $\rightarrow$ 110dp visible; TV: 54dp hidden $\rightarrow$ 120dp visible), preventing overlap with progress bars or control buttons.
  - Added automated Vietnamese (`vi`) subtitle track discovery and pre-selection on playback initiation.
  - Implemented deep linking support (`kvnetflix://watch/{movieId}?ep={episodeId}&provider={provider}`) across both Android platforms for direct external playback routing.

### Changed
- Bumped Android Phone app version to `v1.5.1` (`versionCode: 22`).
- Bumped Android TV app version to `v1.4.6` (`versionCode: 117`).
- Bumped Docker container image tag to `1.0.0-30` and SPK package version to `1.0.0-32`.

## [v9.3.4] - 2026-09-21
### Added
- **Native VSMOV Subtitles Extraction Without Iframe**:
  - Implemented automated subtitle discovery and parsing for VSMOV streams via regex extraction directly from embed player configuration (`ExtractVSMOVSubtitles`, `ExtractSubtitlesFromEmbed`).
  - Added on-demand backend endpoint `GET /api/stream/subtitles?embedUrl=...` with high-performance concurrent in-memory caching (`subtitlesCache` sync.Map).
  - Pre-extracts subtitle tracks for single movies and first episodes during movie detail scraping to ensure instantaneous subtitle availability upon playback.
- **Dynamic WebVTT Subtitle Track Mounting & Auto-Selection**:
  - Extended React player hook (`useWatchMovie.ts`) to dynamically fetch, parse, and inject sidecar subtitle tracks into `<video>` text tracks with full cross-origin anonymous access.
  - Automatically selects Vietnamese (`vi`) subtitles by default upon video load.
  - Coordinated native text tracks with Hls.js subtitle tracks to prevent track desynchronization or conflicting duplicate subtitles.
- **Subtitles Position Elevation & High-Legibility Styling**:
  - Enhanced WebVTT cues dynamically using client-side parser to inject `line:82% position:50% align:center`, lifting subtitle cues 18% above the bottom edge of the player.
  - Added dedicated CSS overrides targeting `.plyr__captions`, `video::cue`, and WebKit native subtitle shadow DOM containers (`video::-webkit-media-text-track-container`).
  - Subtitle styling elevated 80px (115px when player controls are visible), font size enlarged to 1.55rem - 1.75rem with deep multi-layer text shadow and semi-transparent dark backdrop for maximum legibility on high-res displays.

### Changed
- Bumped Docker container image tag to `1.0.0-29` and SPK version to `1.0.0-31`.

## [v9.3.3] - 2026-09-17
### Added
- **Multi-Stage Resilient Thumbnail & Poster Fallback Pipeline**:
  - Implemented 5-tier fallback in Android Mobile (`MovieCard.kt`): Proxy Thumb $\rightarrow$ Direct Thumb $\rightarrow$ Proxy Backdrop $\rightarrow$ Direct Backdrop $\rightarrow$ Elegant Dark UI Placeholder with film reel icon.
  - Added strict MIME type verification (`strings.HasPrefix(contentType, "image/")`) in backend image proxy (`image.go`), preventing 404/redirect HTML pages from upstream news CDNs (e.g. `danviet.vn`) from being treated or cached as images.
  - Hardened scraper image sanitizer (`kkphim.go`) to automatically prune dead CDN hosts and fall back to backdrop URLs.
- **Horizontal (16:9) and Vertical (2:3) Movie Covers on Mobile**:
  - Added `HorizontalMovieCard` component with 16:9 widescreen backdrop, bottom gradient, quality badges, release year, and resume progress bar.
  - Added `isHorizontal: Boolean` parameter to `MovieRow.kt` matching Android TV architecture.
  - Configured `HomeScreen.kt` with widescreen 16:9 rows for *Continue Watching*, *My List*, *Phim Lồng Tiếng*, and *C-drama*, maintaining 2:3 vertical posters for main category grids.
- **Player Rotation & Orientation Fix**:
  - Fixed issue in mobile `WatchScreen.kt` where rotating device triggered playback involuntarily; fullscreen toggle and sensor rotations now seamlessly preserve paused/playing state.

### Changed
- Bumped Android Phone app version to `v1.5.0` (`versionCode: 21`).
- Bumped Android TV app version to `v1.4.5` (`versionCode: 116`).
- Bumped Docker container image tag to `1.0.0-27` and SPK version to `1.0.0-29`.

## [v9.3.2] - 2026-09-13
### Added
- **Full Yellow/Gold Branding Synchronization Across All SPK & Client Channels**:
  - Generated and synchronized high-resolution yellow gold icons for Synology DSM (`PACKAGE_ICON.PNG` 72×72 and `PACKAGE_ICON_256.PNG` 256×256) across standalone and Package Center SPK distributions.
  - Updated Synology DSM App Portal icon suite (`KVNetflix-16.png` through `KVNetflix-256.png`) to gold styling.
  - Aligned Android mobile launcher adaptive background to cinematic dark `#191B24` to complement the yellow icon foreground.
- **Smart Audio Mode Filter (Vietsub vs Lồng Tiếng)**:
  - Added dynamic audio stream toggle on Movie Detail page with automated availability detection, disabling audio tracks when unavailable and preventing broken navigation.
  - Smarter episode list sorting, label formatting ("Phim trọn bộ" vs "Đang phát sóng"), and deduplication across providers.

### Changed
- **Scraper & Image Proxy Hardening**:
  - Increased poster proxy thumbnail resolution for Schedule and MovieCard components (up to 500px).
  - Improved fallback handling and mirror failover for KKPhim and OPhim sources.

## [v9.3.1] - 2026-09-12
### Added
- **Visual Branding & App Icons Overhaul**:
  - Replaced legacy icons with newly styled, modern vector SVG icons and favicons (`favicon.ico`, `favicon.svg`, `icon.svg`, `mask-icon.svg`, `appinfo.json`).
  - Updated Android Mobile launcher icon and logo assets (`ic_launcher_foreground.xml`, `ic_logo.xml`).
  - Updated Android TV launcher banner and mipmap icons (`app_banner.xml`, `ic_launcher.xml`, `ic_logo.xml`).
  - Updated PWA manifest theme and background colors to cinematic dark `#191b24`.

### Changed
- **WatchPage Player Controls & Responsive Optimization**:
  - Streamlined player action bar with responsive button wrapping and compact styling for mobile screens.
  - Enhanced layout resilience for Theater mode, Skip Intro, Auto Next, and Share toggles.
  - Optimized spacing and border contrast for episode grids, movie summary box, and comments.

## [v9.3.0] - 2026-09-12
### Added
- **Actor Profiles & Filmography**:
  - Added actor scraping backend service (`/api/actors`, `/api/actors/{slug}`) and dedicated responsive Actor page (`ActorPage.tsx`).
  - Allows users to explore actor biographies, profile photos, and complete filmography with direct links to movies.
- **Advanced Catalog & Filters**:
  - Added dedicated `CatalogPage.tsx` with multi-provider aggregation, genre/country filtering, and sorting options.
- **Broadcast & Release Schedule**:
  - Added `SchedulePage.tsx` to keep track of ongoing and upcoming drama air dates by day of the week.
- **VidLink Streaming Provider**:
  - Added VidLink provider integration to expand streaming source availability and reliability.
- **OPhim Multi-Mirror Failover**:
  - Added automatic mirror rotation (`ophim17.cc`, `ophim.live`, `ophim.cc`, `ophim6.cc`, `ophim1.com`) with health checks to bypass ISP blocking and dead mirrors.

### Changed
- **Clean & Lean Architecture**:
  - Removed experimental Groq Whisper / Llama subtitle generation backend and Synology Package Center setup wizards for a leaner codebase and faster installation.
  - Retained manual subtitle upload (.srt, .vtt) and native HLS stream subtitles.
- **Enhanced UI & Navigation**:
  - Upgraded Navbar and Footer with dynamic links to Catalog, Schedule, and Actors.
  - Improved MovieCard metadata display and error handling.
  - Optimized WatchPage player controls and stream candidate selection.

## [v9.2.9] - 2026-09-11
### Fixed
- **AI Subtitle Generation Failure & Timeout**:
  - **Asynchronous Background Processing**: Refactored `POST /api/videos/{slug}/subtitles/generate` to return `HTTP 202 Accepted` immediately, running audio extraction, Whisper ASR, and Llama 3.3 translation in a decoupled background task with a 10-minute timeout. This prevents Synology DSM Nginx reverse proxy 60-second timeouts (`504 Gateway Timeout`).
  - **Proxy Stream URL Unwrapping**: Added automatic extraction of raw upstream stream URLs from `/api/stream?url=...` query parameters, resolving the immediate `500 No such file or directory` error.
  - **Non-Standard HLS Segments**: Added FFmpeg flags `-allowed_extensions ALL -allowed_segment_extensions ALL -extension_picky 0` and dynamic upstream `Referer`/`Origin` headers to support providers that disguise HLS segments as `.png` images (e.g. VSMOV).
  - **Multi-Provider Fallback**: Backend now automatically aggregates stream URLs across all available providers for an episode and falls back sequentially if any stream fails to extract audio.
  - **Frontend Auto-Polling**: The player actively polls subtitle status every 3s upon receiving `HTTP 202` and automatically mounts and activates the subtitle track when ready.

## [v9.2.8] - 2026-09-11
### Added
- **Synology NAS SPK Package**:
  - Production-grade Synology DSM 7.0+ `.spk` package with service isolation (`sc-kvnetflix`).
  - One-command packaging script (`synology/build_spk.sh`).

### Changed
- **Player Visual Icons Overhaul**:
  - Fixed Plyr control bar SVG rendering bug that turned outline icons into solid white shapes.
  - Replaced subtitle and settings icons with sharp, compound SVG paths (`fill-rule="evenodd"`): crisp `[ CC ]` badge and 8-tooth gear `⚙`.
  - Added active glow and accent highlight (`var(--accent)`) when subtitles are enabled or menus are open.
  - Standardized settings icon across desktop and mobile controls.

## [v9.2.7] - 2026-09-11
### Changed
- **Desktop Player UI Optimization**:
  - Removed redundant floating mobile buttons (`[|<] [>|]` skip buttons and floating volume/settings buttons) on desktop viewports (`md:hidden`).
  - Integrated native volume control slider (`'mute'`, `'volume'`) directly into Plyr's bottom control bar.
  - Injected Subtitles (`CC`) and Settings (`Gauge`) buttons into Plyr's bottom control bar on desktop, matching Netflix/YouTube player layout.
  - Decoupled Subtitles and Quality/Speed settings popup menus to anchor cleanly above the bottom control bar on both desktop and mobile.

### Fixed
- **Missing Thumbnails & Placeholder Lock**:
  - Fixed race condition in `MovieCard.tsx` where duplicate movies across rows (e.g. "Mới Cập Nhật" and "Top Phim Bộ") caused `isAlreadyCached` state transitions to disconnect the `IntersectionObserver` before `isVisible` was set, permanently trapping cards in the error placeholder state.
  - Replaced error placeholder with an animated skeleton loader while images are downloading.
  - Implemented 4-tier image fallback cascade: proxy primary -> direct primary -> proxy secondary (backdrop) -> direct secondary, before showing error state.
  - Added `referrerPolicy="no-referrer"` to `<img>` tags to prevent cross-origin referrer CDN blocks.
  - Made movie keys unique per row in `MovieRow.tsx` (`${rowId || title}-${movie.id || movie.slug || movie.title}`).
  - Increased backend image service timeout to 15s, raised connection pool limits (`MaxIdleConns: 100`, `MaxConnsPerHost: 50`), and added upstream `Referer` headers to proxy requests.

## [v9.2.6] - 2026-09-11
### Added
- **Closed Captions (CC) & Multi-Language Subtitles**:
  - Dedicated Subtitles / CC button added to player control bar with active track highlight.
  - Interactive subtitle selection popup menu displaying all available stream subtitle tracks (Vietnamese, English, etc.) and an "Off" toggle.
  - **Vietnamese Default Preference**:
    - Automatically activates Vietnamese subtitle tracks (`vi`, `vie`, `Tiếng Việt`) by default whenever available in the stream manifest.
    - Remembers user's preferred subtitle selection across movies and episodes via `localStorage`.
  - **External Subtitle Upload (.srt / .vtt)**:
    - User can upload custom `.srt` or `.vtt` files directly in the player.
    - Automatic client-side SRT to WebVTT format conversion with normalized timestamp timing.
  - **Keyboard Shortcut**:
    - Press `c` or `C` to quickly toggle subtitles on/off during video playback.
- **Enhanced Subtitle Typography & Styling**:
  - Crisp readability with semi-transparent background (`rgba(0, 0, 0, 0.78)`), high-contrast white text, subtle text drop-shadow, and responsive font sizing for both Plyr captions and native HTML5 video cues (`::cue`).

## [v9.2.5] - 2026-09-11
### Added
- **VSMOV Direct 4K/HD Streaming Provider**:
  - Integrated high-speed video provider (`https://vsmov.com/api`) delivering direct master HLS (`.m3u8`) playlists with open CORS and real video chunks.
  - Mitigates peak evening hours (7–9 PM) slowdowns caused by dead mirrors and congested single-provider CDNs.
- **Concurrent Stream Latency Probing**:
  - Web player concurrently probes all available server streams in parallel using byte-range manifest requests (`bytes=0-127`) and `performance.now()`.
  - Automatically selects the fastest responding source when no server is manually pinned.
- **Automatic Buffering Stall & Network Failover**:
  - Added continuous buffer stall monitoring (`onWaiting` > 6s) and fatal HLS network error failover.
  - Automatically saves current playback position (`currentTime`), switches to the alternative server candidate, and seamlessly resumes playback without user interruption.
- **Auto-Switch Notification**:
  - Toast alert notifies users when the player switches to a faster stream (`Đang tự động chuyển sang nguồn phát nhanh hơn: [Tên Server]`).

### Optimized
- **Backend Proxy Connection Pooling**:
  - Configured HTTP transport pooling (`MaxIdleConns: 100`, `MaxIdleConnsPerHost: 20`, `IdleConnTimeout: 90s`) to eliminate repeated TCP+TLS handshake latency on streaming segments.
- **Browser Segment Caching**:
  - Enabled 24-hour browser caching (`Cache-Control: public, max-age=86400, stale-while-revalidate=3600`) for immutable video chunks (`.ts`, `.m4s`, `.mp4`).
- **Player HLS Buffering Cushion**:
  - Increased `maxBufferLength` to 60s and `maxMaxBufferLength` to 120s to absorb peak-hour network jitter, and lowered fragment timeout to 12s.
- **Scraper Timeout Resilience**:
  - Lowered Ophim mirror timeout from 30s to 5s so dead external mirrors fail fast without delaying aggregation.

---

## [v9.2.4] - 2026-09-07
### Fixed
- **Authentication & Registration**:
  - Fixed 500 runtime panics (`nil.(uint)`) on all authenticated routes (`/account/*`, `/sync/*`, `/videos/explore`) by correcting request context key handling between middleware and handlers.
  - Normalized email addresses (trimming and lowercasing) across registration and login to prevent casing/whitespace authentication errors.
  - Added email format validation and username fallback on registration.
- **Device Pairing (Pair Code)**:
  - Added expired code cleanup and collision handling for 6-digit device pairing codes.
  - Populated complete user claims (UserID + Email) in JWT tokens generated during device pairing.
  - Added live status polling (every 2s) in web `DevicePairPage` so web UI updates immediately upon successful device connection.
  - Supported two-way pairing on web: generating link codes for other devices and entering TV/device codes.
- **Latest Movies Sorting**:
  - Ensured backend API (`/videos/home`, `/videos/search`) and frontend views (`HomeContent`, `MovieRow`, `ChartColumns`, explore, and search suggestions) always sort and show latest movies first by release year descending.

### Removed
- Removed login promo banner from the home page.

---

## [v9.2.3] - 2026-08-24
### Fixed
- **Android app: saved movies disappearing from My List**: login triggered two concurrent remote syncs, and a sync response that was requested *before* a save but returned *after* it overwrote the local list with the stale server snapshot — wiping freshly saved movies from the UI (they reappeared only after an app restart). Syncs are now serialized against save/remove/history mutations and merge local + remote lists instead of blind overwrite.
- Removed redundant duplicate `syncWithRemote()` calls on login/registration (MainActivity's auth collector already runs one).

---

## [v9.2.2] - 2026-08-24
### Fixed
- **Android app crash on "Check for Update"**: R8 minification (v9.2.1) obfuscated the release-parsing models (`ReleaseInfo`/`ReleaseAsset` live in `data.api`, not `data.model`), making Moshi's reflective adapter throw uncatchable `Error`s on tap. Added a `@JsonClass` ProGuard keep rule and `Throwable` guards so update-check failures now show an error state instead of crashing.
- **APK install**: on Android 8+ the installer silently no-oped without the "Install unknown apps" permission; users are now routed to grant it, then can retry.
- **Watch screen**: removed a force-unwrap (`uiState.source!!`) that could NPE if player state flipped between null check and use.
- **Update download**: survives configuration changes (ViewModel now lifecycle-scoped); guarded package-info lookup and unavailable external storage.

### Changed
- Removed unused duplicate GitHub API client (`data/api/GitHubApi.kt`).

---

## [v9.2.1] - 2026-08-23
### Fixed
- **Android app performance**: parallel category page loading for Phim Lẻ / Phim Bộ (was 10 sequential requests), stream playback no longer blocked by recommendations fetch, HTTP body logging disabled in release builds, added OkHttp response cache.
- **ExoPlayer**: fixed listener leak on episode/server changes and broken retry path for progressive (non-HLS) streams; failed streams now fall back to WebView embed cleanly.
- **Backend stream proxy**: dead CDN 404 pages are passed through untouched instead of being rewritten into broken HLS playlists; video segments stream via `io.Copy` instead of full in-memory buffering; `Range` passthrough verified.
- **Backend movie detail**: provider lookups and cross-provider metadata merge now run in parallel.

### Changed
- Release APK is now minified with R8 + resource shrinking: **17.2 MB → 3.3 MB** (much faster download & install).
- In-app update downloads throttle progress UI updates and use a larger copy buffer.

---

## [v9.2.0] - 2026-07-18
### Added
- **Android Mobile App** (`android-app/`): native Jetpack Compose client for Android phones and tablets.
  - Browse Home, Movies, Series, Animation, and TV Shows with a server-personalized Explore feed.
  - Inline search with live suggestions and multi-server ExoPlayer playback with resume-from-progress.
  - My List (saved movies), watch History, and server-side sync of saved movies & watch progress.
  - Account tools: change password, account recovery key, device pairing, and connected-device management.
  - Vietnamese / English language switcher and dark / light theming.

---

## [v9.1.0] - 2026-07-18
### Added
- Integrated **Plyr** (v3.8.4) as the video player library, replacing native `<video>` controls for a consistent playback UI.
- Added **Picture-in-Picture (PiP)** support via `usePiP` hook, with a dedicated button in the Plyr controls toolbar and iOS WebKit fallback for mobile Safari.
- Added CSS gradient overlay on Plyr controls and proper video aspect ratio containment.

### Changed
- Plyr instance now persists across episode changes; only HLS.js re-initializes, eliminating re-mount flicker.
- Moved PiP toggle from an absolute-positioned overlay button into Plyr's native toolbar.

### Fixed
- Eliminated iOS native fullscreen button overlap with the back-to-menu button by using Plyr's custom controls DOM.

---

## [v9.0.0] - 2026-07-17
### Added
- Built a keyboard-driven Terminal User Interface (TUI) client in Go using Bubble Tea and Lip Gloss.
  - Supports movie browsing, search, detail view, personal watch list, and user authentication/device pairing.
  - Integrates direct video playback within kitty-compatible terminals (Terminal VO) or via external mpv GPU windows (Window VO).
  - Includes local configuration storage for saving server URLs, preferred video output options, and authentication state.
- Added cross-platform release build system (`tui/Makefile`) and automated installer (`tui/install.sh`) supporting Linux, macOS, and Windows on both AMD64 and ARM64 architectures.
- Added startup dependency checker to verify that the required runtimes (`mpv` and `yt-dlp`) are installed.
- Integrated `yt-dlp` into the project Dockerfile to support background stream extraction and playback capabilities.

### Changed
- Configured mpv playback to default to the standalone GPU window (`--vo=window`) for smoother hardware-accelerated rendering.
- Bypassed broken backend CORS proxies in the TUI client by passing HLS stream URLs directly to mpv using the `--ytdl=yes` flag.
- Set a default 60-second HTTP timeout in the TUI client to prevent application hangs during slow backend operations.

### Fixed
- Fixed HLS manifest parser in backend API handlers to resolve relative stream URLs correctly.

---

## [v8.0.0] - 2026-06-30
### Added
- Created a global responsive navigation and shell structure (`Layout.tsx`) for fluid screen resizing.
- Added a sticky bottom tab bar for compact, mobile-friendly navigation on screens smaller than `1024px`.
- Built customizable Crimson Red color tokens (`#e50914`) in Tailwind CSS v4 configurations.

### Changed
- Overhauled page layouts, headers, buttons, progress bars, and tab panels to align with a cohesive cinematic Crimson Red theme.
- Revamped the homepage Hero carousel to display full-bleed high-resolution backdrops with dark top/bottom gradient overlays.
- Set movie row sliders to adapt card dimensions dynamically from mobile (`115px`) up to desktop (`215px`).
- Integrated transparent-to-solid transitions for navigation bars on scroll.
- Centered the main account settings dashboard and content pages on wide viewports.
- Rebranded SVG logos (`favicon.svg`, `icon.svg`, and `mask-icon.svg`) to use Crimson Red gradients instead of the legacy cyan colors.
- Renamed the Vietnamese translation for the Heart tab from `"Danh sách của tôi"` to `"Của tôi"` for a cleaner layout.
- Brightened top navigation link text to improve legibility on transparent dark backgrounds.

### Fixed
- Fixed Safari/Webkit console errors by replacing HTML `playsinline` attributes with camelCased React properties (`playsInline`).
- Fixed multiple TypeScript build issues (unused imports, missing types, interface descriptions).
- Verified production build compile succeeds with zero warnings.

---

## [v7.0.0] - 2026-06-15
### Added
- User registration, login, and secure JWT authentication.
- Device pairing via 6-digit code polling.
- Account recovery keys and password reset.
- Save list & watch progress synchronization.
- Vietnamese/English translations switcher in the Navbar.
- Light/Dark mode auto-detection and persistence.
- Recommendation algorithm based on user genre preferences.

---

## [v6.0.0] - 2026-05-20
### Added
- Progress tracking save loops.
- Continue watching lists with dynamic progress bars.
- Multi-server backup streams.
- Alpine-based Docker multi-stage configuration optimized for Synology NAS.
