package app.hammock.domain.rules

import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.Year
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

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
data class History(
    val years: List<Int>,
    val year: Int,
    val summary: YearSummary,
    val months: List<HistoryMonth>,
    val stats: YearStats = YearStats.EMPTY
) {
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
        val previousTotal = entries.count { it.finishedOn.year == year - 1 }.takeIf { (year - 1) in years }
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
                .map { (month, list) -> HistoryMonth(month, list) },
            stats = stats(inYear, year, zone, today, previousTotal)
        )
    }

    /**
     * A year's numbers and highlights, all worked out from what was finished that year. Pages and
     * episodes count the whole book or show on the day it was finished, since that is the only
     * day the library knows.
     */
    internal fun stats(
        inYear: List<HistoryEntry>,
        year: Int,
        zone: ZoneId,
        today: LocalDate,
        previousTotal: Int?
    ): YearStats {
        val items = inYear.map { it.item }
        val books = items.filter { it.type == MediaType.BOOK }
        val rated = items.mapNotNull { it.rating }
        val perMonth = IntArray(MONTHS).also { months -> inYear.forEach { months[it.finishedOn.monthValue - 1]++ } }
        val busiest = perMonth.indices.maxByOrNull { perMonth[it] }?.takeIf { perMonth[it] > 0 }
        return YearStats(
            pagesRead = books.sumOf { it.totalUnits ?: 0 },
            episodesWatched = items.filter { it.type == MediaType.TV }.sumOf { it.totalUnits ?: 0 },
            perMonth = perMonth.toList(),
            busiestMonth = busiest?.let { Month.of(it + 1) },
            averageRating = rated.takeIf { it.isNotEmpty() }?.average(),
            ratedCount = rated.size,
            topRated = inYear.filter { it.item.rating != null }
                .maxWithOrNull(compareBy<HistoryEntry> { it.item.rating }.thenBy { it.finishedOn })
                ?.item,
            quickest = quickest(inYear, zone),
            longestBook = books.filter { (it.totalUnits ?: 0) > 0 }.maxByOrNull { it.totalUnits ?: 0 },
            topGenre = mostCommon(items.flatMap { it.genres.distinct() }),
            topCreator = mostCommon(items.mapNotNull { it.subtitle?.trim()?.takeIf(String::isNotEmpty) }),
            streak = longestStreak(inYear.map { it.finishedOn }),
            daysCounted = if (year == today.year) today.dayOfYear else Year.of(year).length(),
            previousTotal = previousTotal
        )
    }

    /** The fastest finish from start to end, for things that take more than one sitting. */
    private fun quickest(inYear: List<HistoryEntry>, zone: ZoneId): Quickest? = inYear
        .filter { it.item.type != MediaType.MOVIE }
        .mapNotNull { entry ->
            val started = entry.item.startedAt?.atZone(zone)?.toLocalDate() ?: return@mapNotNull null
            val days = ChronoUnit.DAYS.between(started, entry.finishedOn).toInt()
            if (days < 0) null else Quickest(entry.item, days)
        }
        .minWithOrNull(compareBy<Quickest> { it.days }.thenByDescending { it.item.totalUnits ?: 0 })

    /** The value that comes up most, if it comes up at least twice. Ties go to the first seen. */
    private fun mostCommon(values: List<String>): Tally? = values
        .groupingBy { it }
        .eachCount()
        .entries
        .maxByOrNull { it.value }
        ?.takeIf { it.value >= 2 }
        ?.let { Tally(it.key, it.value) }

    /**
     * The longest run of back-to-back weeks (Monday to Sunday) with at least one finish, and when it
     * ran. Null with nothing finished.
     */
    internal fun longestStreak(days: List<LocalDate>): Streak? {
        val weeks = days
            .map { it.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
            .distinct()
            .sorted()
        if (weeks.isEmpty()) return null
        var best = Streak(weeks.first(), weeks.first().plusDays(6), 1)
        var runStart = weeks.first()
        var run = 1
        for (i in 1 until weeks.size) {
            run = if (weeks[i] == weeks[i - 1].plusWeeks(1)) run + 1 else 1
            if (run == 1) runStart = weeks[i]
            if (run > best.weeks) best = Streak(runStart, weeks[i].plusDays(6), run)
        }
        return best
    }

    private const val MONTHS = 12
}

/** Something and how many times it came up. */
data class Tally(val name: String, val count: Int)

/** An item finished [days] after it was started (0 is the same day). */
data class Quickest(val item: MediaItem, val days: Int)

/** [weeks] weeks in a row with a finish, from the Monday [from] to the Sunday [to]. */
data class Streak(val from: LocalDate, val to: LocalDate, val weeks: Int)

/**
 * The numbers behind the History stats: what was read and watched, how the year went month by
 * month, and its highlights.
 *
 * @property perMonth finishes in each month, January first; always 12 entries.
 * @property daysCounted days of the year so far (the whole year once it's over), for "a day" rates.
 * @property previousTotal how much was finished the year before, when there is history for it.
 */
data class YearStats(
    val pagesRead: Int,
    val episodesWatched: Int,
    val perMonth: List<Int>,
    val busiestMonth: Month?,
    val averageRating: Double?,
    val ratedCount: Int,
    val topRated: MediaItem?,
    val quickest: Quickest?,
    val longestBook: MediaItem?,
    val topGenre: Tally?,
    val topCreator: Tally?,
    val streak: Streak?,
    val daysCounted: Int,
    val previousTotal: Int?
) {
    companion object {
        val EMPTY = YearStats(
            pagesRead = 0, episodesWatched = 0, perMonth = List(12) { 0 }, busiestMonth = null,
            averageRating = null, ratedCount = 0, topRated = null, quickest = null, longestBook = null,
            topGenre = null, topCreator = null, streak = null, daysCounted = 365, previousTotal = null
        )
    }
}
