package app.hammock.data.remote.tmdb

import app.hammock.data.remote.nullIfBlank
import app.hammock.data.remote.parseIsoDate
import app.hammock.domain.model.EpisodeMetadata
import app.hammock.domain.model.Maker
import app.hammock.domain.model.MakerKind
import app.hammock.domain.model.MakerWorks
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.SeasonInfo
import app.hammock.domain.model.Source
import app.hammock.domain.model.TitleExtras
import app.hammock.domain.rules.AiredEpisode
import app.hammock.domain.rules.SearchRules
import kotlin.math.roundToInt

/** Movies and TV shows only; people and results without a title are dropped. */
fun TmdbMultiResultDto.toMetadata(): MediaMetadata? {
    val type = when (mediaType) {
        "movie" -> MediaType.MOVIE
        "tv" -> MediaType.TV
        else -> return null
    }
    val title = (if (type == MediaType.MOVIE) title else name).nullIfBlank() ?: return null
    val date = parseIsoDate(if (type == MediaType.MOVIE) releaseDate else firstAirDate)
    return MediaMetadata(
        type = type,
        source = Source.TMDB,
        externalId = id.toString(),
        title = title,
        year = date?.year,
        imageRef = posterPath.nullIfBlank(),
        overview = overview.nullIfBlank(),
        releaseDate = date,
        score = score(voteAverage, voteCount),
        fame = maxOf(
            SearchRules.fame(voteCount.toDouble(), WELL_KNOWN_VOTES),
            SearchRules.fame(popularity, WELL_KNOWN_POPULARITY)
        )
    )
}

private const val WELL_KNOWN_VOTES = 10_000.0
private const val WELL_KNOWN_POPULARITY = 200.0

/** The audience score, once enough people have voted for an average to mean something. */
internal fun score(average: Double?, votes: Int): Double? = average?.takeIf { it > 0 && votes >= MIN_VOTES }

private const val MIN_VOTES = 10

fun TmdbMovieDto.toMetadata(): MediaMetadata {
    val date = parseIsoDate(releaseDate)
    return MediaMetadata(
        type = MediaType.MOVIE,
        source = Source.TMDB,
        externalId = id.toString(),
        title = title.nullIfBlank() ?: id.toString(),
        subtitle = productionCompanies.firstNotNullOfOrNull { it.name.nullIfBlank() },
        year = date?.year,
        imageRef = posterPath.nullIfBlank(),
        overview = overview.nullIfBlank(),
        genres = genres.mapNotNull { it.name.nullIfBlank() },
        runtimeMinutes = runtime?.takeIf { it > 0 },
        releaseDate = date,
        score = score(voteAverage, voteCount)
    )
}

/** Show details plus what progress tracking and release alerts need. */
data class TvShowDetails(
    val metadata: MediaMetadata,
    val seasons: List<SeasonInfo>,
    val nextEpisodeAirDate: java.time.LocalDate?,
    val inProduction: Boolean,
    /** The latest episode that has aired; release alerts compare its date with the last check. */
    val lastAired: AiredEpisode? = null
)

fun TmdbTvDto.toDetails(): TvShowDetails {
    val date = parseIsoDate(firstAirDate)
    val runtime = episodeRunTime.filter { it > 0 }.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
        ?: lastEpisodeToAir?.runtime?.takeIf { it > 0 }
    val metadata = MediaMetadata(
        type = MediaType.TV,
        source = Source.TMDB,
        externalId = id.toString(),
        title = name.nullIfBlank() ?: id.toString(),
        subtitle = networks.firstNotNullOfOrNull { it.name.nullIfBlank() },
        year = date?.year,
        imageRef = posterPath.nullIfBlank(),
        overview = overview.nullIfBlank(),
        genres = genres.mapNotNull { it.name.nullIfBlank() },
        runtimeMinutes = runtime,
        totalUnits = numberOfEpisodes?.takeIf { it > 0 },
        releaseDate = date,
        score = score(voteAverage, voteCount)
    )
    return TvShowDetails(
        metadata = metadata,
        seasons = seasons.filter { it.seasonNumber > 0 }
            .map { SeasonInfo(it.seasonNumber, it.episodeCount, parseIsoDate(it.airDate)) },
        nextEpisodeAirDate = parseIsoDate(nextEpisodeToAir?.airDate),
        inProduction = status !in setOf("Ended", "Canceled"),
        lastAired = lastEpisodeToAir?.let { last ->
            parseIsoDate(last.airDate)?.takeIf { last.seasonNumber > 0 && last.episodeNumber > 0 }
                ?.let { AiredEpisode(last.seasonNumber, last.episodeNumber, it) }
        }
    )
}

fun TmdbMovieDto.toExtras() = TitleExtras(
    score(voteAverage, voteCount),
    recommendations.toTitles(),
    listOfNotNull(productionCompanies.toMaker(MakerKind.STUDIO))
)

/** The movies of a series in release order. Ones with no date yet are left out: they can't be placed. */
fun TmdbCollectionDto.toSeries(): List<MediaMetadata> = parts
    .mapNotNull { it.copy(mediaType = "movie").toMetadata() }
    .filter { it.releaseDate != null }
    .sortedBy { it.releaseDate }

/** A show has its network, which the page already names, and the studio behind it. */
fun TmdbTvDto.toExtras(): TitleExtras {
    val network = networks.toMaker(MakerKind.NETWORK)
    val studio = productionCompanies.toMaker(MakerKind.STUDIO)
    // HBO, say, can be both. The studio has its movies as well, so one link is enough.
    val same = network != null && network.name.equals(studio?.name, ignoreCase = true)
    return TitleExtras(
        score(voteAverage, voteCount),
        recommendations.toTitles(),
        listOfNotNull(network.takeUnless { same }, studio)
    )
}

/** The first one with a name, which is the one the item's subtitle uses. */
private fun List<TmdbNamedDto>.toMaker(kind: MakerKind): Maker? = firstNotNullOfOrNull { dto ->
    dto.name.nullIfBlank()?.takeIf { dto.id > 0 }?.let { Maker(dto.id, it, kind) }
}

/** /discover results don't say what they are, so the caller does. */
fun TmdbPageDto<TmdbMultiResultDto>.toWorks(kind: String) = MakerWorks(
    titles = results.mapNotNull { it.copy(mediaType = kind).toMetadata() },
    total = totalResults,
    page = page,
    hasMore = page < minOf(totalPages, MAX_PAGES)
)

/** TMDB refuses pages past this. */
private const val MAX_PAGES = 500

private fun TmdbPageDto<TmdbMultiResultDto>?.toTitles() = this?.results.orEmpty().mapNotNull { it.toMetadata() }

fun TmdbSeasonDto.toEpisodes(): List<EpisodeMetadata> = episodes.map {
    EpisodeMetadata(
        season = it.seasonNumber,
        episode = it.episodeNumber,
        title = it.name.nullIfBlank(),
        airDate = parseIsoDate(it.airDate),
        stillPath = it.stillPath.nullIfBlank()
    )
}
