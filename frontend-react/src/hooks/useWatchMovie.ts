import { useState, useEffect, useRef, useCallback } from 'react';
import Hls from 'hls.js';
import type { Movie, MovieDetail, VideoSource } from '../types';
import { useWatchProgress } from './useWatchProgress';
import {
    fetchMovieDetail,
    getCachedMovieDetail,
    getCachedStreamProbe,
    isDirectHlsStreamUrl,
    isDirectVideoFileUrl,
    isEmbedStreamUrl,
    preprobeEpisodeStream,
    probeDirectStreamCandidate,
    setCachedStreamProbe,
} from '../services/cache';

export interface SubtitleTrack {
    id: number;
    name: string;
    lang: string;
    isCustom?: boolean;
    isSidecar?: boolean;
}

export const elevateVttPosition = (vttText: string): string => {
    return vttText.replace(
        /^(\s*\d{2,}:\d{2}(?::\d{2})?\.\d{3}\s*-->\s*\d{2,}:\d{2}(?::\d{2})?\.\d{3})([^\r\n]*)$/gm,
        (_match, timestamps: string, rest: string) => {
            const trimmedRest = rest.trim();
            if (!trimmedRest) {
                return `${timestamps} line:82%`;
            }
            if (/\bline:\S+/.test(trimmedRest)) {
                return `${timestamps} ${trimmedRest.replace(/\bline:\S+/g, 'line:82%')}`;
            }
            return `${timestamps} ${trimmedRest} line:82%`;
        }
    );
};

export const normalizeVtt = (rawText: string): string => {
    let vtt = rawText
        .replace(/^\uFEFF/, '')
        .replace(/\r\n/g, '\n')
        .replace(/\r/g, '\n')
        .trim();

    // Convert SRT-style comma millisecond separators in timestamp cue lines
    vtt = vtt
        .split('\n')
        .map(line =>
            line.includes('-->')
                ? line.replace(/(\d{2}:\d{2}(?::\d{2})?),(\d{3})/g, '$1.$2')
                : line
        )
        .join('\n');

    // Prepend WEBVTT header if missing, and ensure a blank line separates the header from the first cue
    if (!/^WEBVTT(?=$|[ \t\n])/.test(vtt)) {
        vtt = vtt ? `WEBVTT\n\n${vtt}` : 'WEBVTT\n\n';
    } else if (!vtt.includes('\n')) {
        vtt = `${vtt}\n\n`;
    } else {
        const firstBlankIdx = vtt.indexOf('\n\n');
        const firstBlock = firstBlankIdx === -1 ? vtt : vtt.slice(0, firstBlankIdx);
        if (firstBlock.includes('-->')) {
            const lines = vtt.split('\n');
            const cueTimeIdx = lines.findIndex((l, idx) => idx > 0 && l.includes('-->'));
            if (cueTimeIdx !== -1) {
                const prevLine = lines[cueTimeIdx - 1];
                const isCueId =
                    cueTimeIdx - 1 > 0 &&
                    prevLine.trim() !== '' &&
                    !/^[A-Za-z-]+:|X-TIMESTAMP-MAP/i.test(prevLine.trim());
                const insertAt = isCueId ? cueTimeIdx - 1 : cueTimeIdx;
                lines.splice(insertAt, 0, '');
                vtt = lines.join('\n');
            }
        }
    }

    return elevateVttPosition(vtt);
};

export const convertSrtToVtt = (srtContent: string): string => {
    return normalizeVtt(srtContent);
};

export const isLikelyEmbedUrl = (rawUrl: string): boolean => {
    const lower = rawUrl.trim().toLowerCase();
    if (!lower) return false;
    return lower.includes('embed.php') || lower.includes('/embed/') || lower.includes('/player/');
};

export const isDirectHlsUrl = (rawUrl: string): boolean => {
    const lower = rawUrl.trim().toLowerCase();
    if (!lower || isLikelyEmbedUrl(lower)) return false;
    try {
        const u = new URL(lower);
        return u.pathname.endsWith('.m3u8') || lower.includes('.m3u8') || lower.includes('index.m3u8');
    } catch {
        return lower.includes('.m3u8') || lower.includes('index.m3u8');
    }
};

export const isDirectVideoUrl = (rawUrl: string): boolean => {
    const lower = rawUrl.trim().toLowerCase();
    if (!lower || isLikelyEmbedUrl(lower)) return false;
    try {
        const u = new URL(lower);
        if (/\.(mp4|webm|mkv)$/i.test(u.pathname)) return true;
    } catch {
        // fallback regex below
    }
    return /\.(mp4|webm|mkv)(\?|$)/i.test(lower);
};

async function raceFirstValid<T>(tasks: Array<(signal: AbortSignal) => Promise<T | null>>, parentSignal?: AbortSignal): Promise<T | null> {
    if (tasks.length === 0) return null;
    const controller = new AbortController();
    const onParentAbort = () => controller.abort();
    parentSignal?.addEventListener('abort', onParentAbort);

    return new Promise<T | null>((resolve) => {
        let settled = false;
        let remaining = tasks.length;

        const finish = (val: T | null) => {
            if (settled) return;
            settled = true;
            parentSignal?.removeEventListener('abort', onParentAbort);
            controller.abort();
            resolve(val);
        };

        tasks.forEach(task => {
            task(controller.signal)
                .then(res => {
                    if (res !== null && !settled) {
                        finish(res);
                        return;
                    }
                    remaining -= 1;
                    if (remaining <= 0 && !settled) {
                        finish(null);
                    }
                })
                .catch(() => {
                    remaining -= 1;
                    if (remaining <= 0 && !settled) {
                        finish(null);
                    }
                });
        });
    });
}

export const useWatchMovie = (
    slug: string | undefined,
    episode: string | undefined,
    selectedServer?: string,
    onServerFallback?: (server: string) => void,
    onAutoSwitched?: (server: string) => void,
    initialMovie?: MovieDetail | Movie | null
) => {
    const videoRef = useRef<HTMLVideoElement>(null);
    const hlsRef = useRef<Hls | null>(null);
    const [movie, setMovie] = useState<MovieDetail | null>(() => {
        if (slug) {
            const cached = getCachedMovieDetail(slug);
            if (cached) return cached;
        }
        if (initialMovie && 'episodes' in initialMovie && Array.isArray(initialMovie.episodes) && initialMovie.episodes.length > 0) {
            return initialMovie as MovieDetail;
        }
        return null;
    });
    const [source, setSource] = useState<VideoSource | null>(null);
    const [loading, setLoading] = useState(true);
    const [buffering, setBuffering] = useState(false);
    const [playerError, setPlayerError] = useState(false);
    const [retryKey, setRetryKey] = useState(0);
    const [levels, setLevels] = useState<{ index: number; height: number }[]>([]);
    const [currentLevel, setCurrentLevel] = useState(-1);
    const [subtitles, setSubtitles] = useState<SubtitleTrack[]>([]);
    const [currentSubtitle, setCurrentSubtitle] = useState<number>(-1);
    const currentSubtitleRef = useRef<number>(-1);
    const customTracksRef = useRef<{ el: HTMLTrackElement; url: string }[]>([]);
    const [currentEpisode, setCurrentEpisode] = useState(parseInt(episode || '1'));
    const [episodeEnded, setEpisodeEnded] = useState(false);
    const { getProgress, saveProgress, clearProgress } = useWatchProgress();
    const saveIntervalRef = useRef<ReturnType<typeof setInterval> | null>(null);
    const hasTriggeredNearEnd = useRef(false);
    const [videoActuallyEnded, setVideoActuallyEnded] = useState(false);

    // Refs to avoid effect re-running when these functions change
    const getProgressRef = useRef(getProgress);
    const saveProgressRef = useRef(saveProgress);
    const clearProgressRef = useRef(clearProgress);
    const movieRef = useRef(movie);
    const onServerFallbackRef = useRef(onServerFallback);
    const onAutoSwitchedRef = useRef(onAutoSwitched);
    const currentServerRef = useRef<string>('');
    const pendingSeekTimeRef = useRef<number>(0);
    const lastSwitchTimeRef = useRef<number>(0);
    const failedServersRef = useRef<Set<string>>(new Set());
    const stallTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

    // Tracks the stream URL and resolution context currently loaded in the player.
    // Used to avoid re-probing or re-initializing hls.js when a server-fallback
    // update syncs selectedServer back into the same active stream.
    const activeStreamUrlRef = useRef<string>('');
    const activeContextRef = useRef<{ slug: string; episode: number; server: string; retryKey: number; resolved: boolean } | null>(null);

    // Update refs when values change
    useEffect(() => {
        getProgressRef.current = getProgress;
    }, [getProgress]);

    useEffect(() => {
        saveProgressRef.current = saveProgress;
    }, [saveProgress]);

    useEffect(() => {
        clearProgressRef.current = clearProgress;
    }, [clearProgress]);

    useEffect(() => {
        movieRef.current = movie;
    }, [movie]);

    useEffect(() => {
        onServerFallbackRef.current = onServerFallback;
    }, [onServerFallback]);

    useEffect(() => {
        onAutoSwitchedRef.current = onAutoSwitched;
    }, [onAutoSwitched]);

    useEffect(() => {
        currentSubtitleRef.current = currentSubtitle;
    }, [currentSubtitle]);

    // Reset failed servers and active stream tracking on movie or episode switch
    useEffect(() => {
        failedServersRef.current.clear();
        lastSwitchTimeRef.current = 0;
        pendingSeekTimeRef.current = 0;
        activeStreamUrlRef.current = '';
        activeContextRef.current = null;
    }, [slug, currentEpisode]);

    // Load saved progress on mount
    useEffect(() => {
        if (!slug) return;
        const progress = getProgress(slug);
        if (progress) {
            setCurrentEpisode(progress.episode);
        }
    }, [slug, getProgress]);

    useEffect(() => {
        if (!slug) return;
        let cancelled = false;
        const cached = getCachedMovieDetail(slug);
        if (cached) {
            setMovie(cached);
        }
        const loadDetails = async () => {
            try {
                const data = await fetchMovieDetail(slug, {
                    onRevalidate: (fresh) => {
                        if (!cancelled) setMovie(fresh);
                    },
                });
                if (!cancelled && data) setMovie(data);
            } catch {
                console.error("Failed to fetch details");
            }
        };
        loadDetails();
        return () => { cancelled = true; };
    }, [slug]);

    // Save progress when episode changes
    useEffect(() => {
        // Don't clear progress here - it's handled by onEnded or manual episode switch
    }, [currentEpisode]);

    useEffect(() => {
        if (!movie?.episodes || movie.episodes.length === 0) return;
        const hasCurrentEp = movie.episodes.some(e => e.number === currentEpisode);
        if (!hasCurrentEp && movie.episodes.length > 0) {
            setCurrentEpisode(movie.episodes[0].number);
        }
    }, [movie, currentEpisode]);

    // Fast-streaming & Multi-source probing
    useEffect(() => {
        if (!movie || !slug) return;

        const reqServer = selectedServer || '';
        if (
            activeContextRef.current &&
            activeContextRef.current.slug === slug &&
            activeContextRef.current.episode === currentEpisode &&
            activeContextRef.current.retryKey === retryKey &&
            activeContextRef.current.resolved &&
            (reqServer === '' || reqServer === activeContextRef.current.server)
        ) {
            return;
        }

        let cancelled = false;
        const effectAbort = new AbortController();

        const fetchStream = async () => {
            setLoading(true);
            setPlayerError(false);

            const commitSource = (server: string, nextSource: VideoSource, finalUrl: string) => {
                if (cancelled) return;
                currentServerRef.current = server;
                activeContextRef.current = {
                    slug,
                    episode: currentEpisode,
                    server,
                    retryKey,
                    resolved: true,
                };
                if (server && server !== reqServer) {
                    onServerFallbackRef.current?.(server);
                }
                if (activeStreamUrlRef.current === finalUrl) {
                    setLoading(false);
                    if (nextSource.isEmbed) {
                        setBuffering(false);
                    }
                    return;
                }
                activeStreamUrlRef.current = finalUrl;
                setSource(nextSource);
                if (nextSource.isEmbed) {
                    setBuffering(false);
                }
                setPlayerError(false);
                setLoading(false);
            };

            const buildAbort = (ms: number, parentSignal?: AbortSignal) => {
                const ctrl = new AbortController();
                const onParent = () => ctrl.abort();
                parentSignal?.addEventListener('abort', onParent);
                const timer = setTimeout(() => ctrl.abort(), ms);
                return {
                    signal: ctrl.signal,
                    cleanup: () => {
                        clearTimeout(timer);
                        parentSignal?.removeEventListener('abort', onParent);
                    },
                };
            };

            const probeManifest = async (proxyUrl: string, parentSignal?: AbortSignal): Promise<boolean> => {
                const { signal, cleanup } = buildAbort(4500, parentSignal);
                try {
                    // Omit Range on .m3u8 so browser cache + Go manifestCache coalesce cleanly with hls.js.
                    const probe = await fetch(proxyUrl, { signal });
                    cleanup();
                    if (!probe || !probe.ok) return false;
                    const head = (await probe.text()).trimStart();
                    return head.startsWith('#EXTM3U') && !head.toLowerCase().includes('enc-aesgcm');
                } catch {
                    cleanup();
                    return false;
                }
            };

            const probeVideoStream = async (proxyUrl: string, parentSignal?: AbortSignal): Promise<boolean> => {
                const { signal, cleanup } = buildAbort(4500, parentSignal);
                try {
                    const probe = await fetch(proxyUrl, {
                        headers: { Range: 'bytes=0-63' },
                        signal,
                    });
                    cleanup();
                    if (!probe || !probe.ok) return false;
                    const ct = (probe.headers?.get?.('Content-Type') || '').toLowerCase();
                    if (ct.includes('text/html')) return false;
                    return true;
                } catch {
                    cleanup();
                    return false;
                }
            };

            const probeDirectCandidate = async (
                serverName: string,
                directUrl: string,
                parentSignal?: AbortSignal
            ): Promise<{ server: string; proxyUrl: string; formatId: 'hls' | 'mp4'; latency: number } | null> => {
                const proxyUrl = `/api/stream?url=${encodeURIComponent(directUrl)}`;
                const start = performance.now();
                const isHls = isDirectHlsUrl(directUrl);
                const isVideo = isDirectVideoUrl(directUrl);
                if (!isHls && !isVideo) return null;

                const ok = isHls
                    ? await probeManifest(proxyUrl, parentSignal)
                    : await probeVideoStream(proxyUrl, parentSignal);
                if (!ok) return null;

                return {
                    server: serverName,
                    proxyUrl,
                    formatId: isHls ? 'hls' : 'mp4',
                    latency: performance.now() - start,
                };
            };
            void isDirectHlsStreamUrl;
            void isDirectVideoFileUrl;
            void isEmbedStreamUrl;
            void probeDirectStreamCandidate;

            const extractRemote = async (rawUrl: string): Promise<{ source: VideoSource; isEmbed: boolean; finalUrl: string } | null> => {
                const { signal, cleanup } = buildAbort(15000, effectAbort.signal);
                try {
                    const res = await fetch(`/api/extract`, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ url: rawUrl }),
                        signal,
                    });
                    cleanup();
                    if (!res || !res.ok) return null;
                    const data = await res.json();
                    const rawStreamUrl = String(data.url || data.stream_url || '').trim();
                    if (!rawStreamUrl) return null;

                    const isEmbedPage =
                        data.format_id === 'embed' ||
                        data.ext === 'embed' ||
                        data.isEmbed === true ||
                        isLikelyEmbedUrl(rawStreamUrl);
                    const needsProxy = !isEmbedPage && rawStreamUrl.startsWith('http');
                    const finalUrl = needsProxy
                        ? `/api/stream?url=${encodeURIComponent(rawStreamUrl)}`
                        : rawStreamUrl;

                    if (isEmbedPage) {
                        return {
                            isEmbed: true,
                            finalUrl,
                            source: {
                                ...data,
                                stream_url: finalUrl,
                                isEmbed: true,
                                format_id: 'embed',
                                resolution: data.resolution || 'HD',
                            },
                        };
                    }

                    const isHlsExtracted =
                        data.format_id === 'hls' ||
                        data.format_id === 'm3u8' ||
                        data.ext === 'm3u8' ||
                        isDirectHlsUrl(rawStreamUrl);

                    const live = isHlsExtracted
                        ? await probeManifest(finalUrl, effectAbort.signal)
                        : await probeVideoStream(finalUrl, effectAbort.signal);
                    if (!live) return null;

                    return {
                        isEmbed: false,
                        finalUrl,
                        source: {
                            ...data,
                            stream_url: finalUrl,
                            format_id: data.format_id || (isHlsExtracted ? 'hls' : 'mp4'),
                        },
                    };
                } catch {
                    cleanup();
                    return null;
                }
            };

            try {
                const episodes = movie.episodes ?? [];
                const allServerNames = Array.from(new Set(
                    episodes
                        .map(e => e.serverName || e.server_name)
                        .filter((s): s is string => !!s)
                ));

                const findEpForServer = (srv: string) =>
                    episodes.find(e => e.number === currentEpisode && (e.serverName || e.server_name) === srv) ||
                    (episodes.filter(e => (e.serverName || e.server_name) === srv).length === 1
                        ? episodes.find(e => (e.serverName || e.server_name) === srv)
                        : undefined);

                const collectEmbedUrl = (ep: (typeof episodes)[number] | undefined): string => {
                    if (!ep) return '';
                    const explicitEmbed = (ep.embedUrl || ep.embed_url || '').trim();
                    if (explicitEmbed) return explicitEmbed;
                    const u = (ep.url || '').trim();
                    if (u && isLikelyEmbedUrl(u)) return u;
                    return '';
                };

                // Fast-path: use pre-probed stream winner cached from hover / previous episode
                if (retryKey === 0) {
                    const preProbed = getCachedStreamProbe(slug, currentEpisode, reqServer || undefined);
                    if (preProbed && (!reqServer || preProbed.server === reqServer)) {
                        commitSource(preProbed.server, {
                            stream_url: preProbed.proxyUrl,
                            resolution: 'HD',
                            format_id: preProbed.formatId,
                        }, preProbed.proxyUrl);
                        return;
                    }
                }

                // Stage 1: If user pinned a specific server, try direct -> extract -> embed on that server first.
                if (reqServer) {
                    const preferredEp = findEpForServer(reqServer);
                    if (preferredEp) {
                        const rawUrl = (preferredEp.url || '').trim();
                        if (rawUrl && (isDirectHlsUrl(rawUrl) || isDirectVideoUrl(rawUrl))) {
                            const probeRes = await probeDirectCandidate(reqServer, rawUrl, effectAbort.signal);
                            if (probeRes) {
                                setCachedStreamProbe(slug, currentEpisode, {
                                    server: reqServer,
                                    proxyUrl: probeRes.proxyUrl,
                                    formatId: probeRes.formatId,
                                    checkedAt: Date.now(),
                                });
                                commitSource(reqServer, {
                                    stream_url: probeRes.proxyUrl,
                                    resolution: 'HD',
                                    format_id: probeRes.formatId,
                                }, probeRes.proxyUrl);
                                return;
                            }
                        } else if (rawUrl && !isLikelyEmbedUrl(rawUrl)) {
                            const extracted = await extractRemote(rawUrl);
                            if (extracted) {
                                commitSource(reqServer, extracted.source, extracted.finalUrl);
                                return;
                            }
                        }
                        const embedFallback = collectEmbedUrl(preferredEp);
                        if (embedFallback) {
                            commitSource(reqServer, {
                                stream_url: embedFallback,
                                isEmbed: true,
                                format_id: 'embed',
                                resolution: 'HD',
                            }, embedFallback);
                            return;
                        }
                    }
                }

                // Stage 2: Initial load (!selectedServer): race all direct HLS/MP4 candidates concurrently (first valid wins).
                if (!reqServer) {
                    const directCandidates: { server: string; url: string }[] = [];
                    for (const server of allServerNames) {
                        const ep = findEpForServer(server);
                        if (ep?.url && (isDirectHlsUrl(ep.url) || isDirectVideoUrl(ep.url))) {
                            directCandidates.push({ server, url: ep.url });
                        }
                    }

                    if (directCandidates.length > 0) {
                        const fastest = await raceFirstValid(
                            directCandidates.map(c => (sig: AbortSignal) => probeDirectCandidate(c.server, c.url, sig)),
                            effectAbort.signal
                        );
                        if (fastest) {
                            setCachedStreamProbe(slug, currentEpisode, {
                                server: fastest.server,
                                proxyUrl: fastest.proxyUrl,
                                formatId: fastest.formatId,
                                checkedAt: Date.now(),
                            });
                            commitSource(fastest.server, {
                                stream_url: fastest.proxyUrl,
                                resolution: 'HD',
                                format_id: fastest.formatId,
                            }, fastest.proxyUrl);
                            return;
                        }
                    }
                }

                // Stage 3: Sequential server fallback across remaining servers (direct retry, extraction, and embed collection).
                const candidates = reqServer
                    ? [reqServer, ...allServerNames.filter(s => s !== reqServer)]
                    : allServerNames;

                const embedFallbacks: Array<{ server: string; url: string }> = [];
                const pushEmbedFallback = (server: string, embedUrl: string) => {
                    if (!embedUrl) return;
                    if (!embedFallbacks.some(f => f.server === server && f.url === embedUrl)) {
                        embedFallbacks.push({ server, url: embedUrl });
                    }
                };

                for (const server of candidates) {
                    if (cancelled) return;
                    const ep = findEpForServer(server) ||
                        episodes.find(e => e.number === currentEpisode) ||
                        episodes[0];
                    if (!ep) continue;

                    const explicitEmbed = collectEmbedUrl(ep);
                    if (explicitEmbed) {
                        pushEmbedFallback(server, explicitEmbed);
                    }

                    const rawUrl = (ep.url || '').trim();
                    if (!rawUrl) continue;

                    // Skip re-probing direct candidates on initial load since Stage 2 already probed all of them.
                    if (isDirectHlsUrl(rawUrl) || isDirectVideoUrl(rawUrl)) {
                        if (reqServer && server !== reqServer) {
                            const probeRes = await probeDirectCandidate(server, rawUrl, effectAbort.signal);
                            if (probeRes) {
                                commitSource(server, {
                                    stream_url: probeRes.proxyUrl,
                                    resolution: 'HD',
                                    format_id: probeRes.formatId,
                                }, probeRes.proxyUrl);
                                return;
                            }
                        }
                        continue;
                    }

                    if (isLikelyEmbedUrl(rawUrl)) {
                        pushEmbedFallback(server, rawUrl);
                        continue;
                    }

                    const extracted = await extractRemote(rawUrl);
                    if (extracted) {
                        if (extracted.isEmbed) {
                            pushEmbedFallback(server, extracted.finalUrl);
                        } else {
                            commitSource(server, extracted.source, extracted.finalUrl);
                            return;
                        }
                    }
                }

                // Also collect any remaining episode embed URLs not tied to named servers.
                for (const ep of episodes) {
                    if (ep.number !== currentEpisode && episodes.length > 1) continue;
                    const emb = collectEmbedUrl(ep);
                    if (emb) {
                        pushEmbedFallback(ep.serverName || ep.server_name || 'Default', emb);
                    }
                }

                // Stage 4: Play best available embed iframe fallback.
                if (embedFallbacks.length > 0) {
                    const chosenEmbed = embedFallbacks[0];
                    commitSource(chosenEmbed.server, {
                        stream_url: chosenEmbed.url,
                        isEmbed: true,
                        format_id: 'embed',
                        resolution: 'HD',
                    }, chosenEmbed.url);
                    return;
                }

                // Stage 5: No server produced any playable stream or embed fallback.
                if (!cancelled) {
                    console.error('No playable stream found for episode', currentEpisode);
                    activeStreamUrlRef.current = '';
                    setSource(null);
                    setBuffering(false);
                    setPlayerError(true);
                    setLoading(false);
                }
            } catch {
                if (!cancelled) {
                    console.error('Failed to extract stream');
                    activeStreamUrlRef.current = '';
                    setSource(null);
                    setBuffering(false);
                    setPlayerError(true);
                    setLoading(false);
                }
            }
        };

        fetchStream();

        return () => {
            cancelled = true;
            effectAbort.abort();
        };
    }, [movie, currentEpisode, slug, selectedServer, retryKey]);

    // Automatic stream switching on stall or fatal network errors
    const triggerAutoSwitch = useCallback((reason: string): boolean => {
        const now = Date.now();
        // Fast fallback for fatal stream errors (2s cooldown); 10s cooldown for transient stalls
        const isFatal = reason.includes('fatal') || reason.includes('error') || reason.includes('recovery');
        if (!isFatal && (now - lastSwitchTimeRef.current < 10000)) return false;
        if (isFatal && (now - lastSwitchTimeRef.current < 2000)) return false;

        const currentServer = currentServerRef.current || selectedServer || '';
        if (currentServer) {
            failedServersRef.current.add(currentServer);
        }

        const candidateEpisodes = (movieRef.current.episodes || []).filter(
            e => e.number === currentEpisode && !!e.url
        );
        const candidateServers = Array.from(new Set(
            candidateEpisodes
                .map(e => e.serverName || e.server_name)
                .filter((s): s is string => !!s)
        ));

        let alternatives = candidateServers.filter(s => s !== currentServer && !failedServersRef.current.has(s));
        if (alternatives.length === 0) {
            alternatives = candidateServers.filter(s => s !== currentServer);
        }

        if (alternatives.length === 0) {
            console.warn(`[player] auto-switch: no alternative servers available for episode ${currentEpisode}`);
            return false;
        }

        const nextServer = alternatives[0];
        console.log(`[player] auto-switch triggered (${reason}): switching from "${currentServer}" to "${nextServer}"`);

        lastSwitchTimeRef.current = now;

        // Remember current playback position so stream switches seamlessly
        if (videoRef.current && videoRef.current.currentTime > 0) {
            pendingSeekTimeRef.current = videoRef.current.currentTime;
        }

        onAutoSwitchedRef.current?.(nextServer);
        onServerFallbackRef.current?.(nextServer);
        return true;
    }, [currentEpisode, selectedServer]);

    const triggerAutoSwitchRef = useRef(triggerAutoSwitch);
    useEffect(() => {
        triggerAutoSwitchRef.current = triggerAutoSwitch;
    }, [triggerAutoSwitch]);

    // Save progress periodically and seek to saved position
    useEffect(() => {
        if (source?.isEmbed) {
            setBuffering(false);
            setPlayerError(false);
            return;
        }
        if (!source || !videoRef.current || !slug) return;

        const video = videoRef.current;
        let hls: Hls | null = null;
        let hasSeeked = false;
        // When this instance is torn down (source switch, unmount), its blob
        // gets revoked; any late media error from the stale instance must not
        // flip the error overlay that the fresh instance is about to use.
        let abandoned = false;
        hasTriggeredNearEnd.current = false;
        setBuffering(true);
        setPlayerError(false);

        // Reset subtitles and revoke custom tracks on source change
        customTracksRef.current.forEach(({ el, url }) => {
            try { el.remove(); } catch { }
            if (url && url.startsWith('blob:')) URL.revokeObjectURL(url);
        });
        customTracksRef.current = [];
        setSubtitles([]);
        currentSubtitleRef.current = -1;
        setCurrentSubtitle(-1);

        // Load sidecar subtitles for current episode
        const currentEp = movieRef.current?.episodes?.find(e =>
            e.number === currentEpisode &&
            (!currentServerRef.current || (e.serverName || e.server_name) === currentServerRef.current)
        ) || movieRef.current?.episodes?.find(e => e.number === currentEpisode);

        const getPreferredActiveTrackMode = (): TextTrackMode => {
            const isIosFS = Boolean(
                (video as HTMLVideoElement & { webkitDisplayingFullscreen?: boolean }).webkitDisplayingFullscreen
            );
            if (isIosFS) return 'showing';
            return video.closest?.('.plyr') ? 'hidden' : 'showing';
        };

        const loadEpisodeSubtitles = async () => {
            if (!currentEp || abandoned) return;
            let subTracks = currentEp.subtitles;
            const embedUrl = currentEp.embedUrl || currentEp.embed_url;
            if ((!subTracks || subTracks.length === 0) && embedUrl) {
                try {
                    const res = await fetch(`/api/stream/subtitles?embedUrl=${encodeURIComponent(embedUrl)}`);
                    if (res.ok) {
                        subTracks = await res.json();
                        currentEp.subtitles = subTracks;
                    }
                } catch (err) {
                    console.warn('[subtitles] Failed to fetch subtitles:', err);
                }
            }

            if (!subTracks || subTracks.length === 0 || abandoned) return;

            video.crossOrigin = 'anonymous';
            const pref = localStorage.getItem('preferred_subtitle_lang') || 'vi';
            const sidecarList: SubtitleTrack[] = [];

            // Disambiguate srclang deterministically so multiple tracks sharing a language
            // (e.g. 'vi', 'vi-2') never collide in Plyr's language lookup.
            const langCounts = new Map<string, number>();
            const prepared = subTracks.map((sub, idx) => {
                const baseLang = (sub.lang || 'vi').trim().toLowerCase() || 'vi';
                const count = (langCounts.get(baseLang) || 0) + 1;
                langCounts.set(baseLang, count);
                const srclang = count === 1 ? baseLang : `${baseLang}-${count}`;
                const isDefault = Boolean(sub.default || sub.lang?.toLowerCase().startsWith('vi'));
                return { sub, idx, srclang, isDefault };
            });

            const fetchedSources = await Promise.all(prepared.map(async ({ sub }) => {
                const isExternalHttp = sub.url.startsWith('http') && !sub.url.includes('/api/stream/vtt');
                const proxyUrl = isExternalHttp
                    ? `/api/stream/vtt?url=${encodeURIComponent(sub.url)}`
                    : sub.url;

                let rawText: string | null = null;
                try {
                    const vttRes = await fetch(sub.url);
                    if (vttRes.ok) {
                        rawText = await vttRes.text();
                    }
                } catch {
                    // Direct fetch failed (e.g. CORS); try backend VTT proxy below
                }

                if (rawText === null && isExternalHttp) {
                    try {
                        const proxyRes = await fetch(proxyUrl);
                        if (proxyRes.ok) {
                            rawText = await proxyRes.text();
                        }
                    } catch {
                        // Proxy fetch also failed; fall back to URL below
                    }
                }

                if (rawText !== null) {
                    const normalized = normalizeVtt(rawText);
                    const blob = new Blob([normalized], { type: 'text/vtt' });
                    return URL.createObjectURL(blob);
                }

                return proxyUrl;
            }));

            if (abandoned) {
                fetchedSources.forEach(src => {
                    if (src.startsWith('blob:')) URL.revokeObjectURL(src);
                });
                return;
            }

            prepared.forEach(({ sub, idx, srclang, isDefault }, i) => {
                const trackSrc = fetchedSources[i];
                const trackEl = document.createElement('track');
                trackEl.kind = 'subtitles';
                trackEl.label = sub.label;
                trackEl.srclang = srclang;
                trackEl.src = trackSrc;
                trackEl.default = isDefault;
                trackEl.crossOrigin = 'anonymous';

                video.appendChild(trackEl);
                customTracksRef.current.push({ el: trackEl, url: trackSrc });

                const trackId = 5000 + idx;
                sidecarList.push({
                    id: trackId,
                    name: sub.label,
                    lang: srclang,
                    isSidecar: true,
                });
            });

            if (sidecarList.length > 0 && !abandoned) {
                setSubtitles(prev => {
                    const filtered = prev.filter(p => !sidecarList.some(s => s.id === p.id));
                    return [...sidecarList, ...filtered];
                });

                if (pref !== 'off') {
                    const viTrack = sidecarList.find(t =>
                        t.lang.toLowerCase().startsWith('vi') ||
                        t.name.toLowerCase().includes('việt') ||
                        t.name.toLowerCase().includes('viet') ||
                        t.name.toLowerCase().includes('vn')
                    );
                    const targetTrack = viTrack || (pref !== 'vi' ? sidecarList.find(t => t.lang.toLowerCase().startsWith(pref.toLowerCase())) : undefined) || sidecarList[0];

                    if (targetTrack) {
                        setTimeout(() => {
                            if (abandoned) return;
                            if (hlsRef.current) {
                                hlsRef.current.subtitleTrack = -1;
                            }
                            const activeMode = getPreferredActiveTrackMode();
                            if (video.textTracks) {
                                for (let i = 0; i < video.textTracks.length; i++) {
                                    const t = video.textTracks[i];
                                    const isTarget =
                                        (t.label === targetTrack.name && (!targetTrack.lang || !t.language || t.language === targetTrack.lang)) ||
                                        (t.label === targetTrack.name && !targetTrack.lang);
                                    t.mode = isTarget ? activeMode : 'disabled';
                                }
                            }
                            currentSubtitleRef.current = targetTrack.id;
                            setCurrentSubtitle(targetTrack.id);
                        }, 250);
                    }
                }
            }
        };

        loadEpisodeSubtitles();

        const getNearEndThreshold = (duration: number): number => {
            if (duration <= 0) return 0;
            if (duration > 1800) return 300;
            if (duration > 600) return 120;
            return 30;
        };

        const saveCurrentProgress = () => {
            if (video && slug && movieRef.current) {
                const currentTime = video.currentTime;
                const duration = video.duration;
                if (duration > 0) {
                    saveProgressRef.current(slug, currentEpisode, currentTime, duration, {
                        title: movieRef.current.title,
                        thumbnail: movieRef.current.thumbnail,
                        backdrop: movieRef.current.backdrop,
                        year: movieRef.current.year,
                        category: movieRef.current.category,
                        genre: movieRef.current.genre,
                        country: movieRef.current.country,
                    });
                }
            }
        };

        const seekToSavedPosition = () => {
            if (hasSeeked) return;
            // First check if an auto-switch position was preserved
            if (pendingSeekTimeRef.current > 0) {
                hasSeeked = true;
                const target = Math.max(0, pendingSeekTimeRef.current - 2);
                pendingSeekTimeRef.current = 0;
                video.currentTime = target;
                return;
            }
            const progress = getProgressRef.current(slug);
            if (progress && progress.episode === currentEpisode && progress.timestamp > 10) {
                hasSeeked = true;
                video.currentTime = Math.max(0, progress.timestamp - 10);
            }
        };

        const onCanPlay = () => {
            seekToSavedPosition();
        };

        const onPause = () => {
            if (stallTimerRef.current) {
                clearTimeout(stallTimerRef.current);
                stallTimerRef.current = null;
            }
            saveCurrentProgress();
        };

        const onEnded = () => {
            if (stallTimerRef.current) {
                clearTimeout(stallTimerRef.current);
                stallTimerRef.current = null;
            }
            clearProgressRef.current(slug);
            setVideoActuallyEnded(true);
            setEpisodeEnded(true);
        };

        const onWaiting = () => {
            setBuffering(true);
            if (stallTimerRef.current) clearTimeout(stallTimerRef.current);
            stallTimerRef.current = setTimeout(() => {
                if (!abandoned && video && !video.paused && !video.ended) {
                    triggerAutoSwitchRef.current?.('stall_timeout');
                }
            }, 6000);
        };

        const onPlaying = () => {
            setBuffering(false);
            if (stallTimerRef.current) {
                clearTimeout(stallTimerRef.current);
                stallTimerRef.current = null;
            }
        };

        const onSeeking = () => {
            if (stallTimerRef.current) {
                clearTimeout(stallTimerRef.current);
                stallTimerRef.current = null;
            }
        };

        const onError = () => {
            if (abandoned) return;
            // In the hls.js path the media element's 'error' event is often a
            // zombie fired when the previous MediaSource blob is revoked during
            // recovery/re-init — hls.js reports real failures via its own
            // ERROR event, so only trust the element error for native playback.
            if (isHls) return;
            console.error('[player] media element error:', JSON.stringify({
                code: video.error?.code,
                message: video.error?.message,
                src: (video.currentSrc || '').slice(0, 80),
                networkState: video.networkState,
                readyState: video.readyState,
                srcObject: !!video.srcObject,
            }));
            if (!triggerAutoSwitchRef.current?.('native_media_error')) {
                setPlayerError(true);
            }
        };

        const onTimeUpdate = () => {
            if (!hasTriggeredNearEnd.current && video.duration > 0) {
                const remaining = video.duration - video.currentTime;
                const threshold = getNearEndThreshold(video.duration);
                if (threshold > 0 && remaining <= threshold && remaining > 0) {
                    hasTriggeredNearEnd.current = true;
                    setEpisodeEnded(true);
                }
            }
        };

        const isHls = source.stream_url.includes('.m3u8') || source.format_id === 'hls';

        // Defer init by one macrotask: StrictMode double-mount / rapid source
        // switches tear down the previous hls instance (revoking its blob and
        // calling video.load()) — attaching a new MediaSource in the same tick
        // can make Chrome remove the SourceBuffer mid-append.
        const initTimer = setTimeout(() => {
            if (abandoned) return;
            if (isHls && Hls.isSupported()) {
                hls = new Hls({
                    startLevel: -1,
                    startFragPrefetch: true,
                    capLevelToPlayerSize: true,
                    abrEwmaDefaultEstimate: 5_000_000,
                    maxBufferLength: 30,
                    maxMaxBufferLength: 90,
                    fragLoadingTimeOut: 10000,
                    manifestLoadingTimeOut: 8000,
                    levelLoadingTimeOut: 8000,
                    fragLoadingMaxRetry: 3,
                    fragLoadingRetryDelay: 350,
                    lowLatencyMode: false,
                    enableWorker: true,
                    backBufferLength: 30,
                });
                hlsRef.current = hls;
                setLevels([]);
                setCurrentLevel(-1);
                setBuffering(true);
                hls.loadSource(source.stream_url);
                hls.attachMedia(video);
                hls.on(Hls.Events.MANIFEST_PARSED, () => {
                    const parsedLevels = hls?.levels.map((l, index) => ({ index, height: l.height || 0 })).filter(l => l.height > 0) || [];
                    setLevels(parsedLevels);
                    setCurrentLevel(hls?.autoLevelEnabled ? -1 : hls?.currentLevel ?? -1);
                    seekToSavedPosition();
                    video.play().catch(() => { });
                });
                hls.on(Hls.Events.LEVEL_SWITCHED, (_e, data) => {
                    setCurrentLevel(data.level ?? -1);
                });
                hls.on(Hls.Events.SUBTITLE_TRACKS_UPDATED, (_e, data) => {
                    const hlsTracks: SubtitleTrack[] = (data.subtitleTracks || []).map((t, idx) => ({
                        id: t.id ?? idx,
                        name: t.name || t.lang || `Track ${idx + 1}`,
                        lang: t.lang || '',
                        isCustom: false,
                    }));

                    setSubtitles(prev => {
                        const customs = prev.filter(p => p.isCustom || p.isSidecar);
                        return [...hlsTracks, ...customs];
                    });

                    const pref = localStorage.getItem('preferred_subtitle_lang') || 'vi';
                    if (pref !== 'off' && currentSubtitleRef.current < 1000) {
                        const viTrack = hlsTracks.find(t =>
                            t.lang.toLowerCase().startsWith('vi') ||
                            t.name.toLowerCase().includes('việt') ||
                            t.name.toLowerCase().includes('viet') ||
                            t.name.toLowerCase().includes('vn')
                        );
                        if (viTrack) {
                            if (hlsRef.current) {
                                hlsRef.current.subtitleTrack = viTrack.id;
                            }
                            currentSubtitleRef.current = viTrack.id;
                            setCurrentSubtitle(viTrack.id);
                        } else if (pref !== 'vi') {
                            const prefTrack = hlsTracks.find(t => t.lang.toLowerCase().startsWith(pref.toLowerCase()));
                            if (prefTrack) {
                                if (hlsRef.current) {
                                    hlsRef.current.subtitleTrack = prefTrack.id;
                                }
                                currentSubtitleRef.current = prefTrack.id;
                                setCurrentSubtitle(prefTrack.id);
                            }
                        }
                    }
                });
                hls.on(Hls.Events.SUBTITLE_TRACK_SWITCH, (_e, data) => {
                    if (data.id === -1 && currentSubtitleRef.current >= 1000) {
                        return;
                    }
                    currentSubtitleRef.current = data.id;
                    setCurrentSubtitle(data.id);
                });
                let hlsRecoveryAttempts = 0;
                hls.on(Hls.Events.ERROR, (_e, data) => {
                    console.error('[player] hls error:', JSON.stringify({
                        type: data.type,
                        details: data.details,
                        fatal: data.fatal,
                        msg: (data as { error?: Error }).error?.message || '',
                        url: ((data as { url?: string }).url || '').slice(0, 90),
                        level: (data as { level?: number }).level,
                        frag: ((data as { frag?: { sn?: number; type?: string } }).frag?.sn),
                        bufferError: ((data as { buffer?: { error?: string } }).buffer?.error) || '',
                        reason: (data as { reason?: string }).reason || '',
                    }));
                    if (!data.fatal) return;
                    if (abandoned) return;
                    // Recover from transient network/buffer errors, but only a few
                    // times — if recovery fails, automatically switch to alternative server.
                    if (hlsRecoveryAttempts < 2) {
                        hlsRecoveryAttempts++;
                        if (data.type === Hls.ErrorTypes.NETWORK_ERROR) {
                            hls?.startLoad();
                        } else if (data.type === Hls.ErrorTypes.MEDIA_ERROR) {
                            hls?.recoverMediaError();
                        } else {
                            if (!triggerAutoSwitchRef.current?.('hls_fatal_other')) {
                                setPlayerError(true);
                            }
                        }
                        return;
                    }
                    if (!triggerAutoSwitchRef.current?.('hls_recovery_exhausted')) {
                        setPlayerError(true);
                    }
                });
                hls.on(Hls.Events.FRAG_LOADED, () => {
                    seekToSavedPosition();
                });
            } else {
                video.src = source.stream_url;
                video.play().catch(() => { });
            }
        }, 0);

        const syncNativeTracks = () => {
            if (!video || hls) return;
            const textTracks = video.textTracks;
            if (!textTracks || textTracks.length === 0) return;
            const tracks: SubtitleTrack[] = [];
            for (let i = 0; i < textTracks.length; i++) {
                const t = textTracks[i];
                const isManagedSidecarOrCustom = customTracksRef.current.some(
                    c => c.el.track === t || (c.el.label === t.label && c.el.srclang === t.language)
                );
                if (isManagedSidecarOrCustom) continue;
                if (t.kind === 'subtitles' || t.kind === 'captions') {
                    tracks.push({
                        id: i,
                        name: t.label || t.language || `Track ${i + 1}`,
                        lang: t.language || '',
                        isCustom: false,
                    });
                }
            }
            if (tracks.length > 0) {
                setSubtitles(prev => {
                    const customs = prev.filter(p => p.isCustom || p.isSidecar);
                    return [...tracks, ...customs];
                });
                const pref = localStorage.getItem('preferred_subtitle_lang') || 'vi';
                if (pref !== 'off' && currentSubtitleRef.current < 1000) {
                    const viTrack = tracks.find(t =>
                        t.lang.toLowerCase().startsWith('vi') ||
                        t.name.toLowerCase().includes('việt') ||
                        t.name.toLowerCase().includes('viet') ||
                        t.name.toLowerCase().includes('vn')
                    );
                    const targetTrack = viTrack || (pref !== 'vi' ? tracks.find(t => t.lang.toLowerCase().startsWith(pref.toLowerCase())) : undefined);
                    if (targetTrack) {
                        const activeMode = getPreferredActiveTrackMode();
                        for (let i = 0; i < textTracks.length; i++) {
                            textTracks[i].mode = i === targetTrack.id ? activeMode : 'disabled';
                        }
                        currentSubtitleRef.current = targetTrack.id;
                        setCurrentSubtitle(targetTrack.id);
                    }
                }
            }
        };
        video.addEventListener('loadedmetadata', syncNativeTracks);

        video.addEventListener('canplay', onCanPlay);
        video.addEventListener('pause', onPause);
        video.addEventListener('ended', onEnded);
        video.addEventListener('timeupdate', onTimeUpdate);
        video.addEventListener('waiting', onWaiting);
        video.addEventListener('playing', onPlaying);
        video.addEventListener('seeking', onSeeking);
        video.addEventListener('error', onError);

        // Save progress every 5 seconds
        saveIntervalRef.current = setInterval(saveCurrentProgress, 5000);

        return () => {
            abandoned = true;
            if (stallTimerRef.current) {
                clearTimeout(stallTimerRef.current);
                stallTimerRef.current = null;
            }
            clearTimeout(initTimer);
            if (hls) hls.destroy();
            if (hlsRef.current === hls) hlsRef.current = null;
            video.removeEventListener('loadedmetadata', syncNativeTracks);
            video.removeEventListener('canplay', onCanPlay);
            video.removeEventListener('pause', onPause);
            video.removeEventListener('ended', onEnded);
            video.removeEventListener('timeupdate', onTimeUpdate);
            video.removeEventListener('waiting', onWaiting);
            video.removeEventListener('playing', onPlaying);
            video.removeEventListener('seeking', onSeeking);
            video.removeEventListener('error', onError);
            if (saveIntervalRef.current) {
                clearInterval(saveIntervalRef.current);
                saveIntervalRef.current = null;
            }
            // Revoke and clear custom subtitle tracks
            customTracksRef.current.forEach(({ el, url }) => {
                try { el.remove(); } catch { }
                if (url && url.startsWith('blob:')) URL.revokeObjectURL(url);
            });
            customTracksRef.current = [];
            // Save final progress on unmount
            saveCurrentProgress();
        };
    }, [source, slug, currentEpisode]);

    const episodes = movie?.episodes || [];
    const currentServerName = selectedServer || currentServerRef.current || episodes.find(e => e.number === currentEpisode)?.serverName || episodes.find(e => e.number === currentEpisode)?.server_name || '';
    const sameServerEpisodes = episodes.filter(e => (e.serverName || e.server_name) === currentServerName);
    const maxEpisode = sameServerEpisodes.length > 0
        ? Math.max(...sameServerEpisodes.map(e => e.number))
        : 0;
    const minEpisode = sameServerEpisodes.length > 0
        ? Math.min(...sameServerEpisodes.map(e => e.number))
        : 0;

    const hasNextEpisode = currentEpisode < maxEpisode;
    const hasPrevEpisode = currentEpisode > minEpisode;

    // Background pre-probe & manifest warming for Episode N+1 during active playback
    useEffect(() => {
        if (!slug || !movie || !source || !hasNextEpisode) return;
        const timer = setTimeout(() => {
            void preprobeEpisodeStream(slug, movie, currentEpisode + 1, currentServerRef.current || selectedServer || undefined);
        }, 2500);
        return () => clearTimeout(timer);
    }, [slug, movie, source, hasNextEpisode, currentEpisode, selectedServer]);

    const playNextEpisode = useCallback(() => {
        if (hasNextEpisode) {
            setEpisodeEnded(false);
            setCurrentEpisode(currentEpisode + 1);
        }
    }, [currentEpisode, hasNextEpisode]);

    const playPrevEpisode = useCallback(() => {
        if (hasPrevEpisode) {
            setEpisodeEnded(false);
            setCurrentEpisode(currentEpisode - 1);
        }
    }, [currentEpisode, hasPrevEpisode]);

    const dismissEndScreen = useCallback(() => {
        setEpisodeEnded(false);
    }, []);

    const selectQuality = useCallback((index: number) => {
        const hls = hlsRef.current;
        if (!hls) return;
        hls.nextLevel = index;
        setCurrentLevel(index);
    }, []);

    const retryStream = useCallback(() => {
        activeStreamUrlRef.current = '';
        activeContextRef.current = null;
        setPlayerError(false);
        setEpisodeEnded(false);
        setRetryKey(k => k + 1);
    }, []);

    const selectSubtitle = useCallback((id: number) => {
        const video = videoRef.current;
        const hls = hlsRef.current;

        if (id === -1) {
            currentSubtitleRef.current = -1;
            if (hls) hls.subtitleTrack = -1;
            if (video && video.textTracks) {
                for (let i = 0; i < video.textTracks.length; i++) {
                    video.textTracks[i].mode = 'disabled';
                }
            }
            setCurrentSubtitle(-1);
            localStorage.setItem('preferred_subtitle_lang', 'off');
            return;
        }

        const track = subtitles.find(t => t.id === id);
        if (!track) return;

        const isIosFS = Boolean(
            video && (video as HTMLVideoElement & { webkitDisplayingFullscreen?: boolean }).webkitDisplayingFullscreen
        );
        const activeMode: TextTrackMode = !isIosFS && video?.closest?.('.plyr') ? 'hidden' : 'showing';

        if (track.isCustom || track.isSidecar) {
            currentSubtitleRef.current = id;
            if (hls) hls.subtitleTrack = -1;
            if (video && video.textTracks) {
                for (let i = 0; i < video.textTracks.length; i++) {
                    const t = video.textTracks[i];
                    const isMatch =
                        (t.label === track.name && (!track.lang || !t.language || t.language === track.lang)) ||
                        (t.label === track.name && !track.lang);
                    t.mode = isMatch ? activeMode : 'disabled';
                }
            }
            setCurrentSubtitle(id);
            if (track.lang && !track.isCustom) {
                localStorage.setItem('preferred_subtitle_lang', track.lang.replace(/-\d+$/, ''));
            }
        } else {
            currentSubtitleRef.current = id;
            if (video && video.textTracks) {
                for (let i = 0; i < video.textTracks.length; i++) {
                    if (!hls) {
                        video.textTracks[i].mode = (i === id) ? activeMode : 'disabled';
                    } else {
                        video.textTracks[i].mode = 'disabled';
                    }
                }
            }
            if (hls) {
                hls.subtitleTrack = id;
            }
            setCurrentSubtitle(id);
            if (track.lang) {
                localStorage.setItem('preferred_subtitle_lang', track.lang.replace(/-\d+$/, ''));
            }
        }
    }, [subtitles]);

    const loadCustomSubtitle = useCallback(async (file: File): Promise<boolean> => {
        try {
            const text = await file.text();
            const vttContent = normalizeVtt(text);
            const blob = new Blob([vttContent], { type: 'text/vtt' });
            const blobUrl = URL.createObjectURL(blob);

            const video = videoRef.current;
            if (!video) {
                URL.revokeObjectURL(blobUrl);
                return false;
            }

            const customId = 1000 + Math.floor(Math.random() * 9000);
            const customLang = `custom-${customId}`;
            const baseLabel = file.name.replace(/\.[^/.]+$/, '');
            const existingLabels = new Set(Array.from(video.textTracks || []).map(t => t.label));
            let trackLabel = baseLabel;
            let suffix = 2;
            while (existingLabels.has(trackLabel)) {
                trackLabel = `${baseLabel} (${suffix++})`;
            }

            const trackEl = document.createElement('track');
            trackEl.kind = 'subtitles';
            trackEl.label = trackLabel;
            trackEl.srclang = customLang;
            trackEl.src = blobUrl;
            trackEl.default = true;

            video.appendChild(trackEl);
            customTracksRef.current.push({ el: trackEl, url: blobUrl });

            const newTrack: SubtitleTrack = {
                id: customId,
                name: trackLabel,
                lang: customLang,
                isCustom: true,
            };

            setSubtitles(prev => [...prev, newTrack]);

            setTimeout(() => {
                if (hlsRef.current) {
                    hlsRef.current.subtitleTrack = -1;
                }
                const isIosFS = Boolean(
                    (video as HTMLVideoElement & { webkitDisplayingFullscreen?: boolean }).webkitDisplayingFullscreen
                );
                const activeMode: TextTrackMode = !isIosFS && video.closest?.('.plyr') ? 'hidden' : 'showing';
                if (video.textTracks) {
                    for (let i = 0; i < video.textTracks.length; i++) {
                        const t = video.textTracks[i];
                        if (t.label === trackLabel && (!t.language || t.language === customLang)) {
                            t.mode = activeMode;
                        } else {
                            t.mode = 'disabled';
                        }
                    }
                }
                currentSubtitleRef.current = customId;
                setCurrentSubtitle(customId);
            }, 100);

            return true;
        } catch (err) {
            console.error('Failed to load custom subtitle', err);
            return false;
        }
    }, []);

    const toggleSubtitles = useCallback(() => {
        if (currentSubtitle !== -1) {
            selectSubtitle(-1);
        } else if (subtitles.length > 0) {
            const viTrack = subtitles.find(t =>
                t.lang.toLowerCase().startsWith('vi') ||
                t.name.toLowerCase().includes('việt') ||
                t.name.toLowerCase().includes('viet') ||
                t.name.toLowerCase().includes('vn')
            );
            selectSubtitle(viTrack ? viTrack.id : subtitles[0].id);
        }
    }, [currentSubtitle, subtitles, selectSubtitle]);

    // Reset episodeEnded when episode changes
    useEffect(() => {
        setEpisodeEnded(false);
        setVideoActuallyEnded(false);
    }, [currentEpisode]);

    return {
        movie,
        source,
        loading,
        currentEpisode,
        setCurrentEpisode,
        videoRef,
        episodeEnded,
        videoActuallyEnded,
        hasNextEpisode,
        hasPrevEpisode,
        playNextEpisode,
        playPrevEpisode,
        dismissEndScreen,
        maxEpisode,
        buffering,
        playerError,
        retryStream,
        levels,
        currentLevel,
        selectQuality,
        subtitles,
        currentSubtitle,
        selectSubtitle,
        loadCustomSubtitle,
        toggleSubtitles,
    };
};
