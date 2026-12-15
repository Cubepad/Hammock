package app.hammock.data.remote

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeParseException

/** Parses "YYYY-MM-DD"; blank or malformed dates (common in TMDB) become null. */
internal fun parseIsoDate(value: String?): LocalDate? {
    if (value.isNullOrBlank()) return null
    return try {
        LocalDate.parse(value.take(10))
    } catch (e: DateTimeParseException) {
        null
    }
}

internal fun epochSecondsToDate(seconds: Long?): LocalDate? =
    seconds?.let { Instant.ofEpochSecond(it).atZone(ZoneOffset.UTC).toLocalDate() }

internal fun String?.nullIfBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
