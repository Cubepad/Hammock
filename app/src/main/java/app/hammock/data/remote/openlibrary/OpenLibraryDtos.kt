package app.hammock.data.remote.openlibrary

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class OpenLibrarySearchDto(val numFound: Int = 0, val docs: List<OpenLibraryDocDto> = emptyList())

@Serializable
data class OpenLibraryTrendingDto(val works: List<OpenLibraryDocDto> = emptyList())

@Serializable
data class OpenLibraryDocDto(
    /** Work key such as "/works/OL45883W". */
    val key: String,
    val title: String? = null,
    @SerialName("author_name") val authorName: List<String> = emptyList(),
    @SerialName("first_publish_year") val firstPublishYear: Int? = null,
    @SerialName("cover_i") val coverId: Long? = null,
    val isbn: List<String> = emptyList(),
    @SerialName("number_of_pages_median") val numberOfPagesMedian: Int? = null,
    /** Readers who have it on a shelf. */
    @SerialName("readinglog_count") val readers: Int = 0
)

@Serializable
data class OpenLibraryWorkDto(
    val key: String,
    val title: String? = null,
    /** Either a plain string or {"type": "/type/text", "value": "..."}. */
    val description: JsonElement? = null,
    val subjects: List<String> = emptyList(),
    val covers: List<Long> = emptyList(),
    @SerialName("first_publish_date") val firstPublishDate: String? = null
)
