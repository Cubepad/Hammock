package app.hammock.data.remote.igdb

import app.hammock.data.remote.epochSecondsToDate
import app.hammock.data.remote.nullIfBlank
import app.hammock.domain.model.GamePlatform
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.rules.SearchRules

fun IgdbGameDto.toMetadata(): MediaMetadata? {
    val title = name.nullIfBlank() ?: return null
    val date = epochSecondsToDate(firstReleaseDate)
    val studio = involvedCompanies.firstOrNull { it.developer }?.company?.name.nullIfBlank()
        ?: involvedCompanies.firstNotNullOfOrNull { it.company?.name.nullIfBlank() }
    return MediaMetadata(
        type = MediaType.GAME,
        source = Source.IGDB,
        externalId = id.toString(),
        title = title,
        subtitle = studio,
        year = date?.year,
        imageRef = cover?.imageId.nullIfBlank(),
        overview = summary.nullIfBlank(),
        genres = genres.mapNotNull { it.name.nullIfBlank() },
        releaseDate = date,
        platforms = GamePlatform.entries.filterTo(mutableSetOf()) { p -> p.igdbIds.any { it in platforms } },
        fame = maxOf(
            SearchRules.fame(ratingCount.toDouble(), WELL_KNOWN_RATINGS),
            SearchRules.fame(hypes.toDouble(), WELL_KNOWN_HYPES)
        )
    )
}

/** IGDB's platform ids. Xbox and mobile each cover two that people think of as one. */
val GamePlatform.igdbIds: List<Long>
    get() = when (this) {
        GamePlatform.PC -> listOf(6)
        GamePlatform.PS5 -> listOf(167)
        GamePlatform.XBOX -> listOf(169, 49)
        GamePlatform.SWITCH_2 -> listOf(508)
        GamePlatform.SWITCH -> listOf(130)
        GamePlatform.PS4 -> listOf(48)
        GamePlatform.MOBILE -> listOf(39, 34)
    }

/**
 * How long the game takes with some extras, or the story alone when that's all there is. Games
 * that never end have reports that contradict each other (a "quick" run longer than a normal
 * one), so those count as unknown.
 */
fun IgdbTimeToBeatDto.toMinutes(): Int? {
    val quick = hastily?.takeIf { it > 0 }
    val normal = normally?.takeIf { it > 0 }
    if (quick != null && normal != null && quick > normal) return null
    return (normal ?: quick)?.let { (it / SECONDS_PER_MINUTE).toInt() }?.takeIf { it > 0 }
}

private const val WELL_KNOWN_RATINGS = 1_000.0
private const val WELL_KNOWN_HYPES = 300.0
private const val SECONDS_PER_MINUTE = 60
