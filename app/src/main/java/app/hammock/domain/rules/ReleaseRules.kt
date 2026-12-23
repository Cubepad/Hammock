package app.hammock.domain.rules

import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Status
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The most recent episode of a show that has aired, as TMDB reports it. */
data class AiredEpisode(val season: Int, val episode: Int, val airDate: LocalDate)

/** How far off a release is, for "Out tomorrow", "Out in 5 days" or "Out Mar 20". */
sealed interface Countdown {
    data object Tomorrow : Countdown

    data class Days(val days: Int) : Countdown

    /** Further off: shown as a date. [soon] is within about half a year, where the year goes unsaid. */
    data class On(val date: LocalDate, val soon: Boolean) : Countdown
}

/** Something worth telling the user about in the weekly release alert. */
data class ReleaseAlert(val itemId: Long, val title: String, val type: MediaType, val kind: Kind) {
    sealed interface Kind {
        /** A movie or game whose release date has just passed. */
        data object OutNow : Kind

        /** The first episode of a new season (season 2 onwards) has aired. */
        data class NewSeason(val season: Int) : Kind

        /** A new episode of a season already under way has aired. */
        data class NewEpisode(val season: Int, val episode: Int) : Kind
    }
}

/**
 * Decides what the weekly release check reports. Everything is measured against a window:
 * releases dated after the previous check ([since], exclusive) and up to [today] (inclusive), so
 * nothing is announced twice and nothing in the future is announced early.
 */
object ReleaseRules {
    /** How far back the very first check looks. */
    const val FIRST_CHECK_DAYS = 7L

    /** Start of the window: the last check, or a week ago the first time. */
    fun since(lastCheck: LocalDate?, today: LocalDate): LocalDate =
        lastCheck?.takeIf { !it.isAfter(today) } ?: today.minusDays(FIRST_CHECK_DAYS)

    /**
     * Movies and games are watched for release while they are wanted or under way; shows also
     * after you finish them, because a finished show can come back. Books are not checked.
     */
    fun isTracked(item: MediaItem): Boolean = when (item.type) {
        MediaType.MOVIE, MediaType.GAME -> item.status == Status.WANT || item.status == Status.IN_PROGRESS
        MediaType.TV -> item.status != Status.DROPPED
        MediaType.BOOK -> false
    }

    /** Does a movie or game need fresh details before the check? Only if its date is unknown or near. */
    fun needsDateRefresh(item: MediaItem, today: LocalDate): Boolean {
        val date = item.releaseDate ?: return true
        return !date.isBefore(today.minusDays(FIRST_CHECK_DAYS)) && !date.isAfter(today.plusDays(DATE_HORIZON_DAYS))
    }

    /** A movie or game whose release date falls in the window. */
    fun dated(item: MediaItem, since: LocalDate, today: LocalDate): ReleaseAlert? {
        if (item.type != MediaType.MOVIE && item.type != MediaType.GAME) return null
        val date = item.releaseDate ?: return null
        if (!inWindow(date, since, today)) return null
        return ReleaseAlert(item.id, item.title, item.type, ReleaseAlert.Kind.OutNow)
    }

    /** A show whose latest aired episode falls in the window: a premiere, a new season or a new episode. */
    fun aired(item: MediaItem, latest: AiredEpisode?, since: LocalDate, today: LocalDate): ReleaseAlert? {
        if (item.type != MediaType.TV || latest == null) return null
        if (!inWindow(latest.airDate, since, today)) return null
        val kind = when {
            latest.episode == 1 && latest.season > 1 -> ReleaseAlert.Kind.NewSeason(latest.season)
            latest.season == 1 && latest.episode == 1 -> ReleaseAlert.Kind.OutNow
            else -> ReleaseAlert.Kind.NewEpisode(latest.season, latest.episode)
        }
        return ReleaseAlert(item.id, item.title, item.type, kind)
    }

    /** Out already (or no date known), so it can be watched, read or played now. */
    fun isOut(releaseDate: LocalDate?, today: LocalDate): Boolean = releaseDate == null || !releaseDate.isAfter(today)

    /** How long until [releaseDate], or null once it's out. */
    fun countdown(releaseDate: LocalDate?, today: LocalDate): Countdown? {
        val date = releaseDate ?: return null
        val days = ChronoUnit.DAYS.between(today, date)
        return when {
            days <= 0 -> null
            days == 1L -> Countdown.Tomorrow
            days < COUNTDOWN_DAYS -> Countdown.Days(days.toInt())
            else -> Countdown.On(date, soon = days < SOON_DAYS)
        }
    }

    /** Came out in the last few weeks, today included: worth saying "Out now". */
    fun justReleased(releaseDate: LocalDate?, today: LocalDate): Boolean =
        releaseDate != null && ChronoUnit.DAYS.between(releaseDate, today) in 0..JUST_RELEASED_DAYS

    private fun inWindow(date: LocalDate, since: LocalDate, today: LocalDate) =
        date.isAfter(since) && !date.isAfter(today)

    /** Dates this far ahead are fetched again in case they moved into the window. */
    private const val DATE_HORIZON_DAYS = 14L

    /** Under two weeks away, a release counts down in days. */
    private const val COUNTDOWN_DAYS = 14L

    /** How long after its release something still counts as new. */
    private const val JUST_RELEASED_DAYS = 30L

    /** Within this many days, the date leaves out its year. */
    private const val SOON_DAYS = 180L
}
