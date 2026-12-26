package com.example.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PaginatedResponse<T>(
    val page: Int = 1,
    val results: List<T> = emptyList(),
    @SerialName("total_pages") val totalPages: Int = 1,
    @SerialName("total_results") val totalResults: Int = 0
)

@Serializable
data class Genre(
    val id: Int,
    val name: String
)

@Serializable
data class GenreListResponse(
    val genres: List<Genre> = emptyList()
)

@Serializable
data class MediaSummary(
    val id: Int,
    @SerialName("media_type") val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    val overview: String = "",
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("genre_ids") val genreIds: List<Int> = emptyList(),
    val adult: Boolean = false,
    @SerialName("original_language") val originalLanguage: String? = null
) {
    val displayTitle: String
        get() = title ?: name ?: "Untitled"

    val resolvedMediaType: String
        get() = when {
            mediaType == "tv" || mediaType == "movie" -> mediaType
            name != null && title == null -> "tv"
            else -> "movie"
        }

    val releaseYear: String
        get() = (releaseDate ?: firstAirDate)?.take(4).orEmpty()

    val isAnimationOrAnime: Boolean
        get() = genreIds.contains(16) || originalLanguage.equals("ja", ignoreCase = true)
}

@Serializable
data class SeasonSummary(
    val id: Int = 0,
    val name: String = "",
    val overview: String = "",
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("season_number") val seasonNumber: Int = 0,
    @SerialName("episode_count") val episodeCount: Int = 0,
    @SerialName("air_date") val airDate: String? = null
)

@Serializable
data class Episode(
    val id: Int = 0,
    val name: String = "",
    val overview: String = "",
    @SerialName("episode_number") val episodeNumber: Int = 1,
    @SerialName("season_number") val seasonNumber: Int = 1,
    @SerialName("still_path") val stillPath: String? = null,
    @SerialName("air_date") val airDate: String? = null,
    val runtime: Int? = null,
    @SerialName("vote_average") val voteAverage: Double = 0.0
)

@Serializable
data class SeasonDetails(
    val id: Int = 0,
    val name: String = "",
    val overview: String = "",
    @SerialName("season_number") val seasonNumber: Int = 1,
    val episodes: List<Episode> = emptyList()
)

@Serializable
data class CastMember(
    val id: Int,
    val name: String = "",
    val character: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
    @SerialName("known_for_department") val knownForDepartment: String? = null
)

@Serializable
data class AggregateRole(
    val character: String? = null
)

@Serializable
data class AggregateCastMember(
    val id: Int,
    val name: String = "",
    @SerialName("profile_path") val profilePath: String? = null,
    val roles: List<AggregateRole> = emptyList()
)

@Serializable
data class Credits(
    val cast: List<CastMember> = emptyList()
)

@Serializable
data class AggregateCredits(
    val cast: List<AggregateCastMember> = emptyList()
)

@Serializable
data class VideoItem(
    val id: String = "",
    val key: String = "",
    val name: String = "",
    val site: String = "",
    val type: String = "",
    val official: Boolean = false
)

@Serializable
data class VideoList(
    val results: List<VideoItem> = emptyList()
)

@Serializable
data class ExternalIds(
    @SerialName("imdb_id") val imdbId: String? = null
)

@Serializable
data class ContentRatingItem(
    @SerialName("iso_3166_1") val iso: String = "",
    val rating: String = ""
)

@Serializable
data class ContentRatingsResponse(
    val results: List<ContentRatingItem> = emptyList()
)

@Serializable
data class ReleaseDateEntry(
    val certification: String = ""
)

@Serializable
data class ReleaseDatesCountry(
    @SerialName("iso_3166_1") val iso: String = "",
    @SerialName("release_dates") val releaseDates: List<ReleaseDateEntry> = emptyList()
)

@Serializable
data class ReleaseDatesResponse(
    val results: List<ReleaseDatesCountry> = emptyList()
)

@Serializable
data class MediaCollection(
    val id: Int,
    val name: String = "",
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null
)

@Serializable
data class MediaDetails(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    val tagline: String? = null,
    val overview: String = "",
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    val runtime: Int? = null,
    @SerialName("episode_run_time") val episodeRunTime: List<Int> = emptyList(),
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    val status: String? = null,
    @SerialName("number_of_seasons") val numberOfSeasons: Int? = null,
    @SerialName("number_of_episodes") val numberOfEpisodes: Int? = null,
    val genres: List<Genre> = emptyList(),
    val seasons: List<SeasonSummary> = emptyList(),
    val credits: Credits? = null,
    @SerialName("aggregate_credits") val aggregateCredits: AggregateCredits? = null,
    val videos: VideoList? = null,
    val similar: PaginatedResponse<MediaSummary>? = null,
    @SerialName("external_ids") val externalIds: ExternalIds? = null,
    @SerialName("release_dates") val releaseDates: ReleaseDatesResponse? = null,
    @SerialName("content_ratings") val contentRatings: ContentRatingsResponse? = null,
    @SerialName("belongs_to_collection") val belongsToCollection: MediaCollection? = null,
    @SerialName("original_language") val originalLanguage: String? = null
) {
    val isAnimationOrAnime: Boolean
        get() = genres.any { it.id == 16 } || originalLanguage.equals("ja", ignoreCase = true)
    val displayTitle: String
        get() = title ?: name ?: "Untitled"

    val releaseYear: String
        get() = (releaseDate ?: firstAirDate)?.take(4).orEmpty()

    val validSeasons: List<SeasonSummary>
        get() = seasons
            .filter { !(it.seasonNumber == 0 && it.episodeCount == 0) }
            .sortedBy { it.seasonNumber }

    val topCast: List<CastMember>
        get() {
            val regular = credits?.cast.orEmpty()
            val agg = aggregateCredits?.cast.orEmpty().map {
                CastMember(
                    id = it.id,
                    name = it.name,
                    character = it.roles.firstOrNull()?.character,
                    profilePath = it.profilePath
                )
            }
            return (if (agg.size > regular.size) agg else regular)
                .distinctBy { it.id }
                .take(20)
        }

    val officialTrailerKey: String?
        get() = videos?.results
            ?.filter { it.site.equals("YouTube", ignoreCase = true) }
            ?.sortedByDescending {
                (if (it.official) 10 else 0) +
                    (if (it.type.equals("Trailer", ignoreCase = true)) 5 else 0)
            }
            ?.firstOrNull()
            ?.key

    val certification: String?
        get() {
            val tvRating = contentRatings?.results
                ?.firstOrNull { it.iso == "US" }?.rating
                ?: contentRatings?.results?.firstOrNull()?.rating
            if (!tvRating.isNullOrBlank()) return tvRating
            val movieCert = releaseDates?.results
                ?.firstOrNull { it.iso == "US" }
                ?.releaseDates
                ?.firstOrNull { it.certification.isNotBlank() }
                ?.certification
            return movieCert?.takeIf { it.isNotBlank() }
        }
}

@Serializable
data class PersonCreditItem(
    val id: Int,
    @SerialName("media_type") val mediaType: String = "movie",
    val title: String? = null,
    val name: String? = null,
    val character: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null
) {
    val displayTitle: String
        get() = title ?: name ?: "Untitled"
}

@Serializable
data class CombinedCredits(
    val cast: List<PersonCreditItem> = emptyList()
)

@Serializable
data class PersonDetails(
    val id: Int,
    val name: String = "",
    val biography: String = "",
    val birthday: String? = null,
    @SerialName("place_of_birth") val placeOfBirth: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
    @SerialName("known_for_department") val knownForDepartment: String? = null,
    @SerialName("combined_credits") val combinedCredits: CombinedCredits? = null
)

object TmdbImages {
    fun poster(path: String?, size: String = "w500"): String? =
        path?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/$size$it" }

    fun backdrop(path: String?, size: String = "w1280"): String? =
        path?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/$size$it" }

    fun profile(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w342$it" }

    fun still(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }
}
