package app.hammock.domain.model

import java.time.Instant
import java.time.LocalDate

/**
 * Progress through one item. For TV, [season] and [episode] are the last episode watched
 * (null before the first one). Books use [page], games use [percent] and [milestoneNote].
 * Movies have no progress row: watched is [Status.FINISHED].
 */
data class Progress(
    val itemId: Long,
    val season: Int? = null,
    val episode: Int? = null,
    val page: Int? = null,
    val percent: Int? = null,
    val milestoneNote: String? = null,
    val updatedAt: Instant,
    /** A game with no end to work towards (live service, fighting, sports): it has no [percent]. */
    val endless: Boolean = false
)

data class TvEpisode(
    val itemId: Long,
    val season: Int,
    val episode: Int,
    val title: String?,
    val airDate: LocalDate?,
    val watched: Boolean
)

/** An episode as a data source describes it, before it is attached to a library item. */
data class EpisodeMetadata(
    val season: Int,
    val episode: Int,
    val title: String?,
    val airDate: LocalDate?,
    /** TMDB path of the episode's still. Shown on request, never stored. */
    val stillPath: String? = null
)

/** A season's size, from the show's details. Season 0 (specials) is left out. */
data class SeasonInfo(val season: Int, val episodeCount: Int, val airDate: LocalDate?)
