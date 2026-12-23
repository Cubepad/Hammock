package app.hammock.domain.rules

import app.hammock.domain.model.MediaMetadata
import kotlin.math.log10

/** Puts results from different sources in one order: the title people most likely mean comes first. */
object SearchRules {
    private const val SAME = 1.0
    private const val BEGINS = 0.6
    private const val MAKER = 0.5
    private const val CONTAINS = 0.4

    /** What the source's own order adds at most: enough to settle a tie, or a search with a typo in it. */
    private const val POSITION = 0.3

    /**
     * Sources pad their answers with famous things that have little to do with the search. This keeps
     * those after anything that matches.
     */
    private const val UNMATCHED_FAME = 0.1

    private val ARTICLE = Regex("^(?:the|a|an) (?=.)")

    /**
     * Each of [bySource] is one source's results in its own order. How closely a title matches and
     * how well known it is count about the same, so a famous sequel comes before an obscure
     * namesake, but not before the title itself.
     */
    fun rank(bySource: List<List<MediaMetadata>>, query: String): List<MediaMetadata> {
        val wanted = plain(query)
        return bySource
            .flatMap { found ->
                found.mapIndexed { index, item ->
                    val match = match(item, wanted)
                    val fame = item.fame * if (match > 0) 1.0 else UNMATCHED_FAME
                    item to match + fame + POSITION * (found.size - index) / found.size
                }
            }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    private fun match(item: MediaMetadata, wanted: String): Double {
        val title = plain(item.title)
        return when {
            wanted.isEmpty() -> 0.0
            title == wanted -> SAME
            title.startsWith(wanted) -> BEGINS
            item.subtitle?.let(::plain)?.contains(wanted) == true -> MAKER
            " $title ".contains(" $wanted ") -> CONTAINS
            else -> 0.0
        }
    }

    private fun plain(text: String) = ShareRules.normalize(text).replace(ARTICLE, "")

    /**
     * How well known something with [count] votes, ratings or readers is, from 0 to 1. [wellKnown]
     * is what a household name gets at that source, as each has its own kind of crowd.
     */
    fun fame(count: Double, wellKnown: Double): Double =
        (log10(1 + count.coerceAtLeast(0.0)) / log10(1 + wellKnown)).coerceAtMost(1.0)
}
