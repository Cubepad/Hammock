package app.hammock.domain.rules

import app.hammock.domain.model.MediaKey
import app.hammock.domain.model.MediaMetadata

object SeriesRules {
    /** What to watch after [current]: the next movie in its series that isn't in [finished] yet. */
    fun next(series: List<MediaMetadata>, current: MediaKey, finished: Set<MediaKey>): MediaMetadata? {
        val at = series.indexOfFirst { it.key == current }
        if (at < 0) return null
        return series.drop(at + 1).firstOrNull { it.key !in finished }
    }
}
