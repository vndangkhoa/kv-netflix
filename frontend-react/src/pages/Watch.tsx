import { useCallback } from 'react';
import { useParams } from 'react-router-dom';
import { useMyList } from '../hooks/useMyList';
import { useWatchProgress } from '../hooks/useWatchProgress';
import { WatchPage } from '../themes/default/WatchPage';
import type { MovieDetail } from '../types';

const Watch = () => {
    const { slug, episode } = useParams();
    const { addToHistory } = useMyList();
    const { saveProgress } = useWatchProgress();

    const handleMovieLoaded = useCallback((data: MovieDetail) => {
        if (!slug) return;
        addToHistory({
            id: data.id,
            title: data.title,
            original_title: data.original_title,
            slug: data.slug,
            thumbnail: data.thumbnail,
            backdrop: data.backdrop,
            year: data.year,
            category: data.category || 'movies',
            quality: data.quality,
            director: data.director,
            cast: data.cast
        });

        saveProgress(slug, parseInt(episode || '1'), 1, 100, {
            title: data.title,
            thumbnail: data.thumbnail,
            backdrop: data.backdrop,
            year: data.year,
            category: data.category || 'movies',
            genre: data.genre,
            country: data.country,
        });
    // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [slug, episode]);

    return <WatchPage slug={slug || ''} episode={episode || '1'} onMovieLoaded={handleMovieLoaded} />;
};

export default Watch;
