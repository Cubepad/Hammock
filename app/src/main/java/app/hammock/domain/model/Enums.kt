package app.hammock.domain.model

// These enums are stored by name in Room and in exported JSON, so never rename an entry.

/** The four kinds of things Hammock tracks. */
enum class MediaType { MOVIE, TV, BOOK, GAME }

/** Where the user is with an item. */
enum class Status { WANT, IN_PROGRESS, FINISHED, DROPPED }

/** What a game can be played on, in the order search offers them. */
enum class GamePlatform { PC, PS5, XBOX, SWITCH_2, SWITCH, PS4, MOBILE }

/** The API an item's metadata comes from. */
enum class Source { TMDB, IGDB, OPEN_LIBRARY }
