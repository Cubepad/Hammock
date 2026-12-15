package app.hammock.domain.rules

import app.hammock.domain.model.ListEntry
import app.hammock.domain.model.ListSort
import app.hammock.domain.model.ListViewSettings

object ListFilters {
    /**
     * Applies [settings] to [entries]. Empty type and status sets mean "any". A runtime limit keeps only
     * items with a known runtime under the limit (books and games have none). Genres match case-insensitively.
     */
    fun apply(entries: List<ListEntry>, settings: ListViewSettings): List<ListEntry> = entries
        .asSequence()
        .filter { settings.types.isEmpty() || it.item.type in settings.types }
        .filter { settings.statuses.isEmpty() || it.item.status in settings.statuses }
        .filter { e ->
            settings.runtime?.let { e.item.runtimeMinutes != null && e.item.runtimeMinutes < it.maxMinutes }
                ?: true
        }
        .filter { e -> settings.genre?.let { g -> e.item.genres.any { it.equals(g, ignoreCase = true) } } ?: true }
        .toList()
        .let { sort(it, settings.sort) }

    fun sort(entries: List<ListEntry>, sort: ListSort): List<ListEntry> = when (sort) {
        ListSort.MANUAL -> entries.sortedBy { it.position }

        ListSort.DATE_ADDED -> entries.sortedByDescending { it.addedToListAt }

        ListSort.TITLE -> entries.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.item.title })

        // Unknown years and unrated items go last.
        ListSort.YEAR -> entries.sortedWith(
            compareByDescending<ListEntry> {
                it.item.year ?: Int.MIN_VALUE
            }.thenBy { it.item.title }
        )

        ListSort.RATING -> entries.sortedWith(
            compareByDescending<ListEntry> {
                it.item.rating ?: 0
            }.thenBy { it.item.title }
        )
    }

    /** Genres present in [entries], most common first, for the filter sheet. Spellings differing in case count as one. */
    fun availableGenres(entries: List<ListEntry>): List<String> = entries
        .flatMap { it.item.genres }
        .groupBy { it.lowercase() }
        .values
        .sortedWith(compareByDescending<List<String>> { it.size }.thenBy { it.first().lowercase() })
        .map { it.first() }
}
