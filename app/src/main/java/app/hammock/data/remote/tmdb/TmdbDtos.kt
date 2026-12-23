package app.hammock.data.remote.tmdb

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TmdbPageDto<T>(
    val page: Int = 1,
    val results: List<T> = emptyList(),
    @SerialName("total_pages") val totalPages: Int = 0,
    @SerialName("total_results") val totalResults: Int = 0
)

/** One /search/multi result: a movie, a TV show or a person (people are dropped). */
@Serializable
data class TmdbMultiResultDto(
    val id: Long,
    @SerialName("media_type") val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    val overview: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("vote_count") val voteCount: Int = 0,
    /** How much it is being looked at now; all there is to go on before release. */
    val popularity: Double = 0.0
)

@Serializable
data class TmdbNamedDto(val id: Long = 0, val name: String? = null)

@Serializable
data class TmdbMovieDto(
    val id: Long,
    val title: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    val overview: String? = null,
    val runtime: Int? = null,
    val genres: List<TmdbNamedDto> = emptyList(),
    @SerialName("production_companies") val productionCompanies: List<TmdbNamedDto> = emptyList(),
    val status: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("vote_count") val voteCount: Int = 0,
    /** The series the movie belongs to, if any. */
    @SerialName("belongs_to_collection") val collection: TmdbNamedDto? = null,
    /** Only when asked for with append_to_response. */
    val recommendations: TmdbPageDto<TmdbMultiResultDto>? = null
)

@Serializable
data class TmdbCollectionDto(val id: Long, val parts: List<TmdbMultiResultDto> = emptyList())

@Serializable
data class TmdbEpisodeRefDto(
    @SerialName("season_number") val seasonNumber: Int = 0,
    @SerialName("episode_number") val episodeNumber: Int = 0,
    @SerialName("air_date") val airDate: String? = null,
    val runtime: Int? = null
)

@Serializable
data class TmdbSeasonSummaryDto(
    @SerialName("season_number") val seasonNumber: Int,
    @SerialName("episode_count") val episodeCount: Int = 0,
    @SerialName("air_date") val airDate: String? = null
)

@Serializable
data class TmdbTvDto(
    val id: Long,
    val name: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    val overview: String? = null,
    @SerialName("episode_run_time") val episodeRunTime: List<Int> = emptyList(),
    val genres: List<TmdbNamedDto> = emptyList(),
    val networks: List<TmdbNamedDto> = emptyList(),
    @SerialName("production_companies") val productionCompanies: List<TmdbNamedDto> = emptyList(),
    @SerialName("number_of_episodes") val numberOfEpisodes: Int? = null,
    @SerialName("number_of_seasons") val numberOfSeasons: Int? = null,
    val seasons: List<TmdbSeasonSummaryDto> = emptyList(),
    @SerialName("last_episode_to_air") val lastEpisodeToAir: TmdbEpisodeRefDto? = null,
    @SerialName("next_episode_to_air") val nextEpisodeToAir: TmdbEpisodeRefDto? = null,
    val status: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("vote_count") val voteCount: Int = 0,
    /** Only when asked for with append_to_response. */
    val recommendations: TmdbPageDto<TmdbMultiResultDto>? = null
)

@Serializable
data class TmdbSeasonDto(
    @SerialName("season_number") val seasonNumber: Int,
    val episodes: List<TmdbEpisodeDto> = emptyList()
)

@Serializable
data class TmdbEpisodeDto(
    @SerialName("season_number") val seasonNumber: Int,
    @SerialName("episode_number") val episodeNumber: Int,
    val name: String? = null,
    @SerialName("air_date") val airDate: String? = null,
    @SerialName("still_path") val stillPath: String? = null
)
