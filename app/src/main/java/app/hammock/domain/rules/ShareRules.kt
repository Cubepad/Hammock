package app.hammock.domain.rules

import app.hammock.domain.model.MediaKey
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import java.net.URI
import java.net.URLDecoder
import java.text.Normalizer

/**
 * What another app's share seems to be about.
 * @property candidates titles to try, the likeliest first. Empty when the share never named anything.
 * @property guessed the first of them is a name picked out of a headline, which could as well be a person.
 * @property link the exact title, when the share was a TMDB or Open Library link.
 */
data class SharedTitle(
    val candidates: List<String>,
    val link: MediaKey? = null,
    val type: MediaType? = null,
    val year: Int? = null,
    val guessed: Boolean = false
)

/**
 * Finds the title inside a share. Apps wrap it in all sorts of things: 'Watch "Dune: Part Three |
 * Official Trailer" on YouTube', "Hades II on Steam", or just a link. Only the shared text and the
 * words in the link itself are read; the link is never opened.
 */
object ShareRules {
    const val MAX_CANDIDATES = 5

    /** The [score] of a title by the very same name. */
    const val SAME = 3
    private const val MAX_TEXT = 2_000
    private const val MAX_TITLE = 80
    private const val HEADLINE_WORDS = 5
    private const val MAX_SLUG_WORDS = 9

    fun read(text: String?, subject: String? = null): SharedTitle {
        val sources = listOfNotNull(subject, text).map { it.take(MAX_TEXT) }
        val url = sources.asReversed().firstNotNullOfOrNull { URL.find(it)?.value }?.let(::trimLink)
        val site = url?.let(::site)
        val words = sources.map { unwrap(it.replace(URL, " ")) }.filter { it.isNotBlank() }
        val all = words.joinToString("\n")
        val type = site?.type ?: typeIn(all)
        val quoted = words.flatMap { quoted(it) }
        val names = words.flatMap { segments(it) }.flatMap(::names).filter(::isTitle)
        val found = quoted + names + words.flatMap { segments(it) } + listOfNotNull(site?.slug)
        // "Trailer Park Boys" reads like a description, so it only counts when nothing better turned up.
        val titles = found.filter(::isTitle).ifEmpty { words.flatMap(::lookalikes).filter(::isTitle) }
        val candidates = titles.flatMap { variants(it, type) }
            .filter(::isTitle)
            .distinctBy(::normalize)
            .take(MAX_CANDIDATES)
        return SharedTitle(
            candidates,
            site?.key,
            type,
            YEAR.find(all)?.groupValues?.get(1)?.toInt(),
            names.isNotEmpty() && quoted.isEmpty()
        )
    }

    /** How well [title] answers [candidate]: [SAME], 2 when one begins with the other, otherwise 1. */
    fun score(title: String, candidate: String): Int {
        val a = normalize(title)
        val b = normalize(candidate)
        return when {
            a == b -> SAME
            a.startsWith("$b ") || b.startsWith("$a ") -> BEGINS
            else -> 1
        }
    }

    /**
     * Search results with the shared title first: the same name, then the kind of thing the share
     * was about, then the year it gave. Ties keep the order the sources returned them in.
     */
    fun <T> rank(rows: List<T>, query: String, shared: SharedTitle, metadata: (T) -> MediaMetadata): List<T> =
        rows.sortedWith(
            compareByDescending<T> { score(metadata(it).title, query) }
                .thenByDescending { shared.type != null && metadata(it).type == shared.type }
                .thenByDescending { shared.year != null && metadata(it).year == shared.year }
        )

    /** Case, accents and punctuation removed, so "Pokémon: Z-A" and "pokemon z a" are the same. */
    fun normalize(title: String): String = Normalizer.normalize(title, Normalizer.Form.NFD)
        .replace(ACCENTS, "")
        .lowercase()
        .replace("&", " and ")
        .replace(APOSTROPHES, "")
        .replace(NOT_WORD, " ")
        .trim()

    // region Text

    /** Takes off the sentence an app wraps around the title. */
    private fun unwrap(text: String): String {
        val clean = text.replace(INVISIBLE, "").replace(HASHTAG, " ").trim()
        return WRAPPERS.firstNotNullOfOrNull { it.matchEntire(clean) }?.groupValues?.get(1)?.trim() ?: clean
    }

    private fun quoted(text: String): List<String> =
        QUOTED.findAll(text).map { m -> m.groupValues.drop(1).first(String::isNotEmpty) }.flatMap(::segments).toList()

    /**
     * The parts of a page or video title. A dash can belong to the title ("Mission: Impossible – The
     * Final Reckoning"), so what is left on both sides of one is tried whole first, then in parts.
     */
    private fun segments(text: String): List<String> = text.split(SEPARATORS).flatMap { part ->
        val sides = part.split(DASHES).map(::clean).filter(::isTitle)
        if (sides.size > 1) listOf(sides.joinToString(" - ")) + sides else sides
    }

    /** The names in a headline: "Why everyone is talking about Severance". A title itself has none. */
    private fun names(segment: String): List<String> {
        val words = segment.split(' ')
        val isHeadline = words.size >= HEADLINE_WORDS && words.count { it.length > 3 && it[0].isLowerCase() } >= 2
        if (!isHeadline) return emptyList()
        return NAME.findAll(segment)
            // The first word of a sentence has a capital either way.
            .filter { it.range.first > 0 || ' ' in it.value }
            .map { it.value.trimEnd(':').replace(POSSESSIVE, "") }
            .toList()
    }

    /** Parts that open like a description but go on to say something: "Trailer Park Boys". */
    private fun lookalikes(text: String): List<String> = text.split(SEPARATORS)
        .map { it.replace(BRACKETS, " ").replace(SPACES, " ").trim(*EDGES) }
        .filterNot(ONLY_NOISE::matches)

    private fun isTitle(text: String): Boolean {
        val plain = normalize(text)
        return text.length in 2..MAX_TITLE && plain.isNotEmpty() && plain !in NOT_TITLES
    }

    /** Cuts "Official Trailer", "Season 2", "(2026)" and the like off the end or the start of a title. */
    private fun clean(segment: String): String {
        var s = segment.replace(BRACKETS, " ").replace(SPACES, " ").trim(*EDGES)
        s = LEADING_NOISE.replace(s, "").trim(*EDGES)
        NOISE.find(s)?.let { s = s.substring(0, it.range.first) }
        return ON_SITE.replace(s, "").trim(*EDGES)
    }

    /**
     * A title as shared, and without the parts that may or may not belong to it. The full one goes
     * first ("Marvel's Spider-Man", "Stand by Me"), except for a book, where "by" is the author.
     */
    private fun variants(title: String, type: MediaType?): List<String> {
        val noStudio = STUDIO.replace(title, "")
        val noAuthor = BY.replace(title, "")
        return if (type == MediaType.BOOK) listOf(noAuthor, title) else listOf(title, noStudio, noAuthor)
    }

    private fun typeIn(text: String): MediaType? = TYPE_WORDS.firstOrNull { (words, _) -> words.containsMatchIn(text) }
        ?.second

    // endregion

    // region Links

    /** Drops the punctuation of the sentence around a link, but not the bracket in /wiki/Dune_(novel). */
    private fun trimLink(url: String): String {
        val end = url.trimEnd('.', ',', '!', '"', '”')
        return if (end.endsWith(')') && '(' !in end) end.dropLast(1) else end
    }

    private class Site(val type: MediaType?, val slug: String?, val key: MediaKey?)

    /** What a link says by itself: the kind of thing its site is about, and the title in its address. */
    private fun site(url: String): Site? {
        val uri = runCatching { URI(url.substringBefore('#').substringBefore('?')) }.getOrNull() ?: return null
        val host = uri.host?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: return null
        val path = uri.rawPath.orEmpty().split('/').filter(String::isNotEmpty)
        val key = exact(host, path)
        val type = key?.type ?: SITE_TYPES.entries.firstOrNull { host == it.key || host.endsWith(".${it.key}") }?.value
        return Site(type, if (OPAQUE.any { host == it || host.endsWith(".$it") }) null else slug(path), key)
    }

    private fun exact(host: String, path: List<String>): MediaKey? = when (host) {
        "themoviedb.org" -> {
            // Links can carry a language first: /en-US/movie/693134-dune-part-two
            val at = path.indexOfFirst { it == "movie" || it == "tv" }
            val id = path.getOrNull(at + 1)?.takeWhile(Char::isDigit)?.takeIf { at >= 0 && it.isNotEmpty() }
            id?.let { MediaKey(if (path[at] == "tv") MediaType.TV else MediaType.MOVIE, Source.TMDB, it) }
        }

        "openlibrary.org" -> path.getOrNull(1)
            ?.takeIf { path[0] == "works" && OPEN_LIBRARY_WORK.matches(it) }
            ?.let { MediaKey(MediaType.BOOK, Source.OPEN_LIBRARY, it) }

        else -> null
    }

    /** "/film/dune-part-two/" or "/app/1145350/Hades_II/": the last part of the address that reads as words. */
    private fun slug(path: List<String>): String? = path.asReversed().firstNotNullOfOrNull { part ->
        val decoded = runCatching { URLDecoder.decode(part, "UTF-8") }.getOrDefault(part)
        val words = decoded.replace(SLUG_ID, "").removeSuffix(".html").split('-', '_', ' ').filter(String::isNotEmpty)
        val afterTitlePath = path.getOrNull(path.indexOf(part) - 1) in TITLE_PATHS
        val reads = words.isNotEmpty() && words.all { w -> w.any(Char::isLetter) || w.length <= 4 } &&
            words.any { w -> w.all(Char::isLetter) }
        val enough = words.size in 2..MAX_SLUG_WORDS || (words.size == 1 && afterTitlePath)
        if (reads && enough) clean(words.joinToString(" ")).ifEmpty { null } else null
    }

    // endregion

    private const val BEGINS = 2

    private val URL = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
    private val YEAR = Regex("""[(\[](?:[^()\[\]]*\s)?((?:19|20)\d\d)\b""")
    private val ACCENTS = Regex("""\p{Mn}+""")
    private val APOSTROPHES = Regex("""['’‘`]""")
    private val NOT_WORD = Regex("""[^\p{L}\p{N}]+""")
    private val INVISIBLE = Regex("""[\u200B-\u200F\u202A-\u202E\u2066-\u2069\uFEFF]""")
    private val HASHTAG = Regex("""(?<=^|\s)#[\p{L}\p{N}_]+""")
    private val SPACES = Regex("""\s+""")
    private val BRACKETS = Regex("""\([^)]*\)|\[[^]]*]|【[^】]*】""")
    private val EDGES = charArrayOf(' ', ':', '-', '–', '—', '|', ',', '.', '•', '·', '"', '“', '”', '\n', '\t')
    private val SEPARATORS = Regex("""\s*[|•·\n⧸]+\s*|\s+/+\s+""")
    private val NAME = Regex(
        """(?<![\p{L}\p{N}])\p{Lu}[\p{L}\p{N}'’-]*:?(?:\s+(?:(?:of|the|and|in|to|a|&)\s+){0,2}[\p{Lu}\p{N}][\p{L}\p{N}'’-]*:?)*"""
    )
    private val POSSESSIVE = Regex("""['’]s$""")
    private val DASHES = Regex("""\s+[-–—]+\s+""")
    private val SLUG_ID = Regex("""^\d+[-._]""")
    private val OPEN_LIBRARY_WORK = Regex("""OL\d+W""")

    private val WRAPPERS = listOf(
        Regex("""watch\s+["“](.+)["”]\s+on\s+youtube.*""", IGNORE),
        Regex("""check out\s+["“](.+)["”]\s+on\s+.+""", IGNORE),
        Regex("""(?:check out|i'm reading|take a look at)\s+(?:this\s+\w+\s+on\s+\w+\s*:\s*)(.+)""", IGNORE),
        Regex("""save\s+\d+%\s+on\s+(.+?)(?:\s+on\s+steam)?""", IGNORE)
    )

    /** Text in curly or straight double quotes, or in curly single ones: headlines quote the title. */
    private val QUOTED = Regex("""[“"]([^“”"]{2,$MAX_TITLE})[”"]|‘([^‘’]{2,$MAX_TITLE})’(?!\p{L})""")

    private const val TRAILER_ADJECTIVES =
        """(?:(?:official|final|first|new|teaser|launch|announcement|announce|story|gameplay|reveal|full|exclusive|""" +
            """red band|international|main|release date|cinematic|overview|accolades|character|4k|hd)\s+)*"""
    private const val TRAILER_WORDS =
        """(?:trailers?|teasers?|clips?|featurette|sneak peek|first look|gameplay|walkthrough|tv spot|""" +
            """behind the scenes|ending explained|soundtrack|full movie|reviews?|season\s+\d+|episode\s+\d+|""" +
            """s\d{1,2}\s?e\d{1,3}|in theaters|in cinemas|directed by|streaming\s+\w+\s+\d+|(?:ps5|ps4|xbox) games?)"""

    /** From here on, a title has turned into a description of the video or page. */
    private val NOISE = Regex("""(?:^|\s)$TRAILER_ADJECTIVES$TRAILER_WORDS(?!\p{L}).*$""", IGNORE)
    private val ONLY_NOISE = Regex("""$TRAILER_ADJECTIVES$TRAILER_WORDS""", IGNORE)
    private val LEADING_NOISE =
        Regex("""^$TRAILER_ADJECTIVES(?:trailer|teaser|first look|review)\s*(?::|for|of|at)\s+""", IGNORE)

    private const val SITES =
        """steam|netflix|prime video|disney\+|disney plus|hulu|hbo max|max|apple tv\+?|apple tv plus|peacock|""" +
            """paramount\+|crunchyroll|goodreads|letterboxd|imdb|youtube|amazon|audible|kindle|playstation|ps5|xbox"""
    private val ON_SITE =
        Regex("""\s+(?:is\s+)?(?:(?:now|only|streaming|available|out now)\s+)*on\s+(?:$SITES)\s*$""", IGNORE)
    private val STUDIO = Regex(
        """^(?:marvel studios|marvel animation|marvel television|marvel|dc studios|dc|disney and pixar|disney|""" +
            """pixar|lucasfilm|sony pictures|warner bros\.?|universal pictures|a24|tom clancy|sid meier)(?:['’]s?)?\s+""",
        IGNORE
    )
    private val BY = Regex("""\s+by\s+.+$""", IGNORE)

    private val NOT_TITLES: Set<String> = (
        SITES.replace("""\+?""", "").replace("""\+""", "").split('|') +
            listOf(
                "official site", "wikipedia", "rotten tomatoes", "metacritic", "ign", "gamespot", "polygon",
                "the verge", "official", "film cast", "film", "movie", "tv series", "trailer", "watch", "home",
                "app store", "google play", "nintendo switch", "nintendo switch 2", "pc", "xbox series x s",
                "coming soon", "roku", "tubi", "fandango", "book", "novel", "paperback", "hardcover",
                "amazon com", "youtube music"
            )
        ).map(::normalize).toSet()

    private val TYPE_WORDS = listOf(
        Regex("""\b(?:ps5|ps4|playstation|xbox|nintendo switch|gameplay|on steam|dlc)\b""", IGNORE) to MediaType.GAME,
        Regex("""\b(?:tv (?:mini )?series|tv show|season \d+|episode \d+|s\d{1,2}\s?e\d{1,3})\b""", IGNORE) to
            MediaType.TV,
        Regex("""\b(?:paperback|hardcover|audiobook|goodreads|a novel)\b""", IGNORE) to MediaType.BOOK,
        Regex("""\b(?:in theaters|in cinemas|directed by|full movie)\b""", IGNORE) to MediaType.MOVIE
    )

    private val SITE_TYPES = mapOf(
        "goodreads.com" to MediaType.BOOK,
        "openlibrary.org" to MediaType.BOOK,
        "thestorygraph.com" to MediaType.BOOK,
        "bookshop.org" to MediaType.BOOK,
        "audible.com" to MediaType.BOOK,
        "steampowered.com" to MediaType.GAME,
        "igdb.com" to MediaType.GAME,
        "store.playstation.com" to MediaType.GAME,
        "xbox.com" to MediaType.GAME,
        "nintendo.com" to MediaType.GAME,
        "gog.com" to MediaType.GAME,
        "epicgames.com" to MediaType.GAME,
        "howlongtobeat.com" to MediaType.GAME,
        "letterboxd.com" to MediaType.MOVIE,
        "tvmaze.com" to MediaType.TV,
        "thetvdb.com" to MediaType.TV
    )

    /** Sites whose links hold codes, which can look like words. */
    private val OPAQUE = setOf(
        "youtube.com", "youtu.be", "tiktok.com", "instagram.com", "facebook.com", "x.com", "twitter.com", "t.co",
        "threads.net", "spotify.com", "a.co", "amzn.to", "share.google", "goo.gl", "bit.ly"
    )

    /** After one of these, even a single word in a link is a title: /film/dune/. */
    private val TITLE_PATHS =
        setOf("film", "movie", "movies", "show", "shows", "series", "games", "game", "wiki", "app", "p")
}

private val IGNORE = RegexOption.IGNORE_CASE
