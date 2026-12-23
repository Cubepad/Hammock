package app.hammock.domain.rules

import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.Status

/** Something of yours that matches a search. [note] is the bit of your note that does, when nothing else did. */
data class LibraryMatch(val item: MediaItem, val note: String? = null)

/** Finds things in your own library by title, by who made them, or by what you wrote about them. */
object LibraryRules {
    private const val SAME = 6
    private const val BEGINS = 5
    private const val TITLE = 4
    private const val MAKER = 3
    private const val EITHER = 2
    private const val INSIDE = 1
    private const val NOTE = 0

    /** Shorter searches would match the middle of far too many words. */
    private const val INSIDE_FROM = 3
    private const val LEAD_IN = 24

    /**
     * Best matches first, then what you're in the middle of. Every word has to match the start of a
     * word, so "lord ri" finds "The Lord of the Rings", and "dune villeneuve" finds his.
     */
    fun search(items: List<MediaItem>, query: String): List<LibraryMatch> {
        val wanted = ShareRules.normalize(query)
        if (wanted.isEmpty()) return emptyList()
        val words = wanted.split(' ').filter(String::isNotEmpty)
        return items
            .mapNotNull { item -> score(item, wanted, words)?.let { item to it } }
            .sortedWith(
                compareByDescending<Pair<MediaItem, Int>> { it.second }
                    .thenByDescending { it.first.status == Status.IN_PROGRESS }
                    .thenBy { it.first.title }
            )
            .map { (item, score) ->
                LibraryMatch(
                    item,
                    if (score ==
                        NOTE
                    ) {
                        snippet(item.note.orEmpty(), words)
                    } else {
                        null
                    }
                )
            }
    }

    private fun score(item: MediaItem, wanted: String, words: List<String>): Int? {
        val title = ShareRules.normalize(item.title)
        val maker = ShareRules.normalize(item.subtitle.orEmpty())
        return when {
            title == wanted -> SAME
            title.startsWith(wanted) -> BEGINS
            hasAll(title, words) -> TITLE
            hasAll(maker, words) -> MAKER
            hasAll("$title $maker", words) -> EITHER
            wanted.length >= INSIDE_FROM && wanted in title -> INSIDE
            item.note != null && hasAll(ShareRules.normalize(item.note), words) -> NOTE
            else -> null
        }
    }

    private fun hasAll(text: String, words: List<String>) = words.all { " $text".contains(" $it") }

    /** The note from a little before the first word that matched, on one line. */
    internal fun snippet(note: String, words: List<String>): String {
        val line = note.replace(Regex("\\s+"), " ").trim()
        val at = words.map { line.indexOf(it, ignoreCase = true) }.filter { it >= 0 }.minOrNull() ?: 0
        if (at <= LEAD_IN) return line
        val from = line.indexOf(' ', at - LEAD_IN).takeIf { it in 0 until at } ?: (at - 1)
        return "…" + line.substring(from + 1)
    }
}
