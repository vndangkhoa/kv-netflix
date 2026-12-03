package com.streamflow.tv.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = false)
data class Movie(
    val id: String = "",
    val title: String = "",
    @Json(name = "original_title") val originalTitle: String? = null,
    val slug: String = "",
    val thumbnail: String = "",
    val backdrop: String? = null,
    val quality: String? = null,
    val year: Int? = null,
    val category: String = "",
    val time: String? = null,
    val lang: String? = null,
    val director: String? = null,
    val cast: List<String>? = null,
    val provider: String? = null
)

@JsonClass(generateAdapter = false)
data class MovieDetail(
    val id: String = "",
    val title: String = "",
    @Json(name = "original_title") val originalTitle: String? = null,
    val slug: String = "",
    val thumbnail: String = "",
    val backdrop: String? = null,
    val quality: String? = null,
    val year: Int? = null,
    val category: String = "",
    val description: String = "",
    val rating: String? = null,
    val duration: Int? = null,
    val genre: String? = null,
    val director: String? = null,
    val country: String? = null,
    val cast: List<String>? = null,
    val provider: String? = null,
    val episodes: List<Episode>? = null
) {
    fun toMovie(): Movie = Movie(
        id = id,
        title = title,
        originalTitle = originalTitle,
        slug = slug,
        thumbnail = thumbnail,
        backdrop = backdrop,
        quality = quality,
        year = year,
        category = category,
        director = director,
        cast = cast,
        provider = provider
    )
}

@JsonClass(generateAdapter = false)
data class SubtitleTrack(
    val label: String = "",
    val lang: String = "",
    val url: String = "",
    val default: Boolean = false
)

@JsonClass(generateAdapter = false)
data class Episode(
    val number: Int = 0,
    val title: String = "",
    val url: String = "",
    @Json(name = "serverName") val serverName: String = "",
    @Json(name = "server_name") val server_name: String = "",
    @Json(name = "embedUrl") val embedUrl: String? = null,
    val subtitles: List<SubtitleTrack>? = null
) {
    val displayServerName: String
        get() {
            val name = serverName.ifBlank { server_name }
            return if (name.isBlank()) "Default Server" else name
        }
}

@JsonClass(generateAdapter = false)
data class VideoSource(
    @Json(name = "stream_url") val streamUrl: String = "",
    val resolution: String = "",
    @Json(name = "format_id") val formatId: String = "",
    val isEmbed: Boolean = false
)

@JsonClass(generateAdapter = false)
data class Category(
    val name: String = "",
    val slug: String = ""
)

@JsonClass(generateAdapter = false)
data class HomeResponse(
    val items: List<Movie> = emptyList(),
    val totalPages: Int = 1,
    val currentPage: Int = 1
)

@JsonClass(generateAdapter = false)
data class ExtractRequest(
    val url: String
)

@JsonClass(generateAdapter = false)
data class MovieDetailResponse(
    val id: String = "",
    val title: String = "",
    @Json(name = "original_title") val originalTitle: String? = null,
    val slug: String = "",
    val thumbnail: String = "",
    val backdrop: String? = null,
    val quality: String? = null,
    val year: Int? = null,
    val category: String = "",
    val description: String = "",
    val rating: String? = null,
    val duration: Int? = null,
    val genre: String? = null,
    val director: String? = null,
    val country: String? = null,
    val cast: List<String>? = null,
    val episodes: List<Episode>? = null
)

@JsonClass(generateAdapter = false)
data class AuthResponse(
    val token: String,
    val user: UserProfile
)

@JsonClass(generateAdapter = false)
data class UserProfile(
    val id: Int,
    val name: String,
    val email: String
)

@JsonClass(generateAdapter = false)
data class RemoteSavedMovie(
    @Json(name = "movie_id") val movieId: String,
    val title: String,
    val slug: String,
    val thumbnail: String,
    val backdrop: String?,
    val year: Int,
    val category: String,
    val quality: String?
) {
    fun toMovie(): Movie = Movie(
        id = movieId,
        title = title,
        slug = slug,
        thumbnail = thumbnail,
        backdrop = backdrop,
        year = year,
        category = category,
        quality = quality
    )
}

@JsonClass(generateAdapter = false)
data class RemoteWatchHistory(
    @Json(name = "movie_id") val movieId: String,
    val title: String,
    val slug: String,
    val thumbnail: String,
    val backdrop: String?,
    val year: Int,
    val category: String,
    val quality: String?,
    @Json(name = "current_episode") val currentEpisode: Int,
    @Json(name = "watched_timestamp") val watchedTimestamp: Int,
    val duration: Int,
    val progress: Double
) {
    fun toMovie(): Movie = Movie(
        id = movieId,
        title = title,
        slug = slug,
        thumbnail = thumbnail,
        backdrop = backdrop,
        year = year,
        category = category,
        quality = quality
    )
}

@JsonClass(generateAdapter = false)
data class ScraperAddonDto(
    val id: Int = 0,
    val name: String = "",
    val url: String = "",
    val description: String = "",
    val version: String = "",
    @Json(name = "source_count") val sourceCount: Int = 0,
    val enabled: Boolean = true
)

@JsonClass(generateAdapter = false)
data class AddonsListResponse(
    val addons: List<ScraperAddonDto> = emptyList()
)

@JsonClass(generateAdapter = false)
data class AddAddonRequest(
    val url: String
)

@JsonClass(generateAdapter = false)
data class ToggleAddonRequest(
    val enabled: Boolean
)
