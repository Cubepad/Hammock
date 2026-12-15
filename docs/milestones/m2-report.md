# Milestone 2 report: Data layer

## Milestone 1 decisions applied

- minSdk stays 33; background stays `#FAF8F5`.
- Light `onSurfaceVariant` is now `#675E57` (4.70:1 on surfaceContainerHighest). The contrast test checks that pair again.
- Package and application ID renamed from `com.example.hammock` to `app.hammock`.
- Test libraries added: kotlinx-coroutines-test, Turbine, OkHttp MockWebServer, Robolectric, AndroidX Test core.

## What was built

**Domain (`domain/model`, `domain/rules`)**: `MediaType`, `Status`, `Source`, `MediaItem`, `MediaMetadata`
(source data with no user state), `Progress`, `TvEpisode`, `MediaList`, `MediaListSummary`, and `ProgressRules`
(next episode, clamping, status-date transitions, rating range).

**Room (`data/local`)**: `MediaItemEntity` (one table for all types), `ListEntity`, `ListItemCrossRef`,
`ProgressEntity`, `TvEpisodeEntity`, type converters (Instant, LocalDate, genre list), four DAOs exposing `Flow`,
`HammockDatabase` v1 with the schema exported to `app/schemas/.../1.json`. Foreign keys cascade, so removing an item
removes its list memberships, progress and episodes. No destructive migration.

**Network (`data/remote`)**: one Retrofit client per source with its DTOs and mappers to domain models:
- TMDB: `search/multi`, `movie/{id}`, `tv/{id}`, `tv/{id}/season/{n}`, with the v4 token as a Bearer header.
- IGDB: `POST games` with an Apicalypse body (user text is sanitised), `Client-ID` and `Bearer` headers, and requests
  spaced at least 250 ms apart (4 per second).
- Twitch token flow: `IgdbTokenProvider` stores the token and its expiry in DataStore, and fetches a new one only when
  none is stored, it has expired, or IGDB answers 401 (then it retries once). Concurrent callers share one fetch.
- Open Library: `search.json` with the exact field list and `works/{id}.json`, sending
  `User-Agent: Hammock/<version> (Android; personal media tracker; <contact email>)`.
- `NetworkResult`: Success, NetworkError, NotFound, RateLimited, AuthError. Missing keys return AuthError without
  calling the API. No logging interceptor (headers carry secrets); `ApiCredentials.toString()` masks values.
- `ImageUrls` builds poster URLs at display time (TMDB w342/w780, IGDB t_cover_big/t_720p, Open Library M/L by
  cover id, or by ISBN when a book has no cover id).

**Repositories (`data/repository`)**:
- `MediaRepository`: parallel search across the sources that serve the selected types, merged results, per-source
  failures reported alongside (one failing source doesn't hide the others), session search cache (successful results
  only), library keys for the "already added" checkmark, add (with details when online, search data when offline),
  status/rating/note, remove with full undo, 7-day metadata refresh that keeps user fields.
- `ListRepository`: lists with item counts and up to four posters, a default "Want to" list created on first add
  (can't be deleted), create/rename/delete/reorder, add/remove/move items, set an item's lists.
- `ProgressRepository`: TV season sync from TMDB (keeps watched flags), +1 episode across seasons, toggle and
  "watched through", page and percent (clamped), game milestone note, movie watched. Any progress moves a
  "Want to" item to In progress.

**Hilt**: `DataModule` (Room, Clock, auth DataStore, token store, default list name from strings.xml),
`DataSourceModule`, `NetworkModule`. `INTERNET` permission added.

## Tests

`ktlintCheck`, `testDebugUnitTest`, `assembleDebug` and `assembleRelease` (R8) all pass. **72 unit tests, 0 failures.**

| Suite | Covers |
| --- | --- |
| `MappersTest` (8) | TMDB, IGDB, Open Library DTO to model, blank dates, both Open Library description shapes, Apicalypse escaping, image URLs |
| `ApiClientsTest` (14) | MockWebServer: paths, query params, Bearer/Client-ID/User-Agent headers, HTTP 401/404/429/500, bad JSON, server down, missing keys, token fetched once, expired token refreshed, 401 refresh-and-retry, gives up after a second 401, wrong Twitch credentials |
| `MinIntervalInterceptorTest` (2) | IGDB 4-per-second spacing |
| `ProgressRulesTest` (11) | next episode, specials, clamping, status dates, rating range |
| `DaoTest` (7) | Robolectric in-memory Room: converters, unique key, Flow updates, stale query, list counts, poster order, reorder, cascades, watched-through |
| `RepositoriesTest` (24) | search merging, caching, partial failures; add, default list, offline add, list membership, remove/undo, refresh; TV/book/game/movie progress |
| Theme tests (6) | from Milestone 1 |

Tests found one bug, now fixed: re-syncing a season could mark an episode the user had unchecked as watched again.

A live check confirmed Open Library's search and work responses still match the DTOs, and TMDB and IGDB answer 401
without keys (handled as AuthError). Tests never call the real APIs.

## Screenshots

None: this milestone has no new screens.

## Assumptions and things skipped

- Retrofit 3 with its built-in kotlinx.serialization converter (no Ktor).
- Data-model additions to the prompt's schema (pre-release, so no migration needed):
  `MediaItemEntity.releaseDate` (release alerts need a full date, not just the year), `ListEntity.isDefault`
  (identifies the "Want to" list), `ListItemCrossRef.position` and `addedAt` (manual reorder and poster order),
  `ProgressEntity.milestoneNote` (game milestones).
- TV progress stores the last watched episode; season 0 (specials) is excluded from progress.
- Movie "watched" is the Finished status, so movies have no progress row.
- IGDB queries also request `involved_companies` so the studio can be the subtitle.
- Open Library book genres are the first four subjects of the work.
- Leaving Finished clears the finish date; the rating is kept but only shown and editable when Finished.
- Not yet verified on a device with real keys: the data layer isn't wired to any screen until Milestone 3.
  The release build minifies, but serialization under R8 gets its real check once screens call the APIs.

## Open questions

1. Do you have the TMDB token and Twitch (IGDB) client ID and secret yet? Milestone 3 is where I'd test against the
   real APIs; put them in `local.properties` (see `local.properties.example`).
2. Milestone 3 needs icons for media types, search, add and the checkmark. I propose copying the few Material Symbols
   I need into `res/drawable` as vector drawables (Apache 2.0, no new library). OK?
