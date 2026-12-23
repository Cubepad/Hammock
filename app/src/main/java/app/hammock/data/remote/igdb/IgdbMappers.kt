package app.hammock.data.remote.igdb

import app.hammock.data.remote.epochSecondsToDate
import app.hammock.data.remote.nullIfBlank
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source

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
        releaseDate = date
    )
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

private const val SECONDS_PER_MINUTE = 60
