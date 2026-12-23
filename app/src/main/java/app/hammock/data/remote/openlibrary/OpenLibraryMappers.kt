package app.hammock.data.remote.openlibrary

import app.hammock.data.remote.ImageUrls
import app.hammock.data.remote.nullIfBlank
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.rules.SearchRules
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

private const val MAX_GENRES = 4
private const val WELL_KNOWN_READERS = 3_000.0
private val YEAR_PATTERN = Regex("[0-9]{4}")

/** "/works/OL45883W" -> "OL45883W". */
internal fun workId(key: String): String = key.substringAfterLast('/')

fun OpenLibraryDocDto.toMetadata(): MediaMetadata? {
    val title = title.nullIfBlank() ?: return null
    val image = coverId?.toString() ?: isbn.firstOrNull()?.let { ImageUrls.ISBN_PREFIX + it }
    return MediaMetadata(
        type = MediaType.BOOK,
        source = Source.OPEN_LIBRARY,
        externalId = workId(key),
        title = title,
        subtitle = authorName.take(2).joinToString(", ").nullIfBlank(),
        year = firstPublishYear,
        imageRef = image,
        totalUnits = numberOfPagesMedian?.takeIf { it > 0 },
        fame = SearchRules.fame(readers.toDouble(), WELL_KNOWN_READERS)
    )
}

/**
 * Work details have no author names or page count; the caller merges these onto what it already has.
 * Subjects become genres (the first few, which tend to be the broadest).
 */
fun OpenLibraryWorkDto.toMetadata(): MediaMetadata = MediaMetadata(
    type = MediaType.BOOK,
    source = Source.OPEN_LIBRARY,
    externalId = workId(key),
    title = title.nullIfBlank() ?: workId(key),
    year = firstPublishDate?.let { YEAR_PATTERN.find(it)?.value?.toIntOrNull() },
    imageRef = covers.firstOrNull { it > 0 }?.toString(),
    overview = descriptionText(),
    genres = subjects.mapNotNull { it.nullIfBlank() }.take(MAX_GENRES)
)

private fun OpenLibraryWorkDto.descriptionText(): String? = when (val d = description) {
    is JsonPrimitive -> d.contentOrNull
    is JsonObject -> d["value"]?.jsonPrimitive?.contentOrNull
    else -> null
}.nullIfBlank()
