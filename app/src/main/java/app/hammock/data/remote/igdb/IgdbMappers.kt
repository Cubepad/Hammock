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
