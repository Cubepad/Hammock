package app.hammock.data.remote

import app.hammock.domain.model.Source

/**
 * Builds image URLs at display time from the stored [imageRef], so sizes can change freely.
 * Room only ever stores the path or id.
 */
object ImageUrls {
    /** THUMB: list rows (about 56 dp wide). GRID: poster grids and cards. DETAIL: the detail header. */
    enum class Size { THUMB, GRID, DETAIL }

    /** Open Library refs without a cover id fall back to the first ISBN, stored with this prefix. */
    const val ISBN_PREFIX = "isbn:"

    /** Without this, Open Library answers a missing cover with a blank image instead of 404. */
    private const val OL_NO_BLANK = "?default=false"

    /** A TMDB episode still, sized for an episode row. */
    fun still(path: String?): String? {
        if (path.isNullOrBlank()) return null
        return "https://image.tmdb.org/t/p/w300${if (path.startsWith("/")) "" else "/"}$path"
    }

    fun poster(source: Source, imageRef: String?, size: Size): String? {
        if (imageRef.isNullOrBlank()) return null
        return when (source) {
            Source.TMDB -> {
                val tmdbSize = when (size) {
                    Size.THUMB -> "w185"
                    Size.GRID -> "w342"
                    Size.DETAIL -> "w780"
                }
                "https://image.tmdb.org/t/p/$tmdbSize${if (imageRef.startsWith("/")) "" else "/"}$imageRef"
            }

            Source.IGDB -> {
                val igdbSize = if (size == Size.DETAIL) "t_720p" else "t_cover_big"
                "https://images.igdb.com/igdb/image/upload/$igdbSize/$imageRef.jpg"
            }

            Source.OPEN_LIBRARY -> {
                val olSize = if (size == Size.DETAIL) "L" else "M"
                if (imageRef.startsWith(ISBN_PREFIX)) {
                    "https://covers.openlibrary.org/b/isbn/${imageRef.removePrefix(
                        ISBN_PREFIX
                    )}-$olSize.jpg$OL_NO_BLANK"
                } else {
                    "https://covers.openlibrary.org/b/id/$imageRef-$olSize.jpg$OL_NO_BLANK"
                }
            }
        }
    }
}
