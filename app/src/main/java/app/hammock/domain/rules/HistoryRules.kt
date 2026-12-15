package app.hammock.domain.rules

import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** A finished item and the day it was finished, in the user's time zone. */
data class HistoryEntry(val item: MediaItem, val finishedOn: LocalDate)

/** One month of a year's history, newest first. */
data class HistoryMonth(val month: YearMonth, val entries: List<HistoryEntry>)

/** How much was finished in [year], in total and for each media type (zero included). */
data class YearSummary(val year: Int, val total: Int, val byType: Map<MediaType, Int>)

/**
 * One year of history: [years] are the years with anything finished, newest first, and [year] is
 * the one shown.
 */
data class History(val years: List<Int>, val year: Int, val summary: YearSummary, val months: List<HistoryMonth>) {
    val previousYear: Int? get() = years.firstOrNull { it < year }
    val nextYear: Int? get() = years.lastOrNull { it > year }
}

object HistoryRules {
    /**
     * Builds the history shown for [selectedYear], or the latest year with a finish when that is
     * null or has nothing in it. Items without a finish date are left out; with nothing finished
     * at all, the history is this year's, empty.
     */
    fun build(finished: List<MediaItem>, zone: ZoneId, selectedYear: Int?, today: LocalDate): History {
        val entries = finished
            .mapNotNull { item -> item.finishedAt?.let { HistoryEntry(item, it.atZone(zone).toLocalDate()) } }
            .sortedWith(compareByDescending<HistoryEntry> { it.item.finishedAt }.thenBy { it.item.title })
        val years = entries.map { it.finishedOn.year }.distinct().ifEmpty { listOf(today.year) }
        val year = selectedYear?.takeIf { it in years } ?: years.first()
        val inYear = entries.filter { it.finishedOn.year == year }
        val counts = inYear.groupingBy { it.item.type }.eachCount()
        return History(
            years = years,
            year = year,
            summary = YearSummary(
                year = year,
                total = inYear.size,
                byType = MediaType.entries.associateWith { counts[it] ?: 0 }
            ),
            months = inYear
                .groupBy { YearMonth.from(it.finishedOn) }
                .map { (month, list) -> HistoryMonth(month, list) }
        )
    }
}
