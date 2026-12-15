package app.hammock.domain.model

// These enums are stored by name in Room and in exported JSON, so never rename an entry.

/** The four kinds of things Hammock tracks. */
enum class MediaType { MOVIE, TV, BOOK, GAME }

/** Where the user is with an item. */
enum class Status { WANT, IN_PROGRESS, FINISHED, DROPPED }

/** The API an item's metadata comes from. */
enum class Source { TMDB, IGDB, OPEN_LIBRARY }
