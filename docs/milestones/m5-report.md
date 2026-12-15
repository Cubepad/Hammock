# Milestone 5 report: Home

## What was built

### Home is the first of five tabs
- The floating, icon-only bar now has five tabs: **Home, Movies, TV shows, Games, Books**. Home uses the Material
  Symbols Rounded "home" icon, outlined when inactive and filled when selected.
- Home is the start screen. Back from any shelf returns to Home.
- Each tab keeps its own state. Tapping Home while you're on it scrolls to the top.

### Home, top to bottom
Built only from the Kit components (sky header, sections, cards, pills, choice groups). No new visual styles.

- **Header**:
  - a greeting that follows the time of day ("Good morning", "Good afternoon", "Good evening", "Still up?");
  - a summary, "5 on the go · 3 waiting";
  - the Lists button.
- **Search across everything.** One field searches TMDB, IGDB and Open Library together. Each result row shows
  its type chip. Adding works as on the shelves: one tap saves to Want to, a long press or ⋮ picks lists.
- **Now**: everything in progress, across all types, newest progress first. It uses the same swipeable feature
  cards as the shelves: poster, where you are, a wavy progress line and the one-tap step (next episode, 10 pages
  or 5%).
- **Tonight**:
  - "How long have you got?" is a connected choice of Any, 1 h, 2 h or 3 h.
  - Up to three Want-to suggestions that fit the time you pick, with their length ("Movie, 2 h 47 min",
    "TV, 51 min episodes").
  - **Pick for me**:
    - A big orange button draws one item at random from everything that fits.
    - The pick card flicks through a few candidates, slowing down, with light haptic ticks. It then lands on the
      pick with a small bounce and a confirm haptic.
    - **Start** moves the pick to In progress, so it joins Now.
    - **Pick again** never repeats the last pick when anything else fits.
    - With reduce motion on, the pick appears at once.
- **Your lists**: list cards with overlapping posters, plus **See all**.
- **Popular this week**:
  - Choose Movies, TV shows, Games or Books.
  - Each poster has an add button in the corner. It shows a spinner while saving, then a tick once the title is
    in your library. Tap to add, or to open the title if you already have it; long-press to pick lists.
  - While loading, poster-shaped placeholders show. If the network is down, a calm notice with **Retry** shows.
- **Empty library**: a welcome ("Your hammock is empty") with a **Search** button that focuses the search field.
  Popular still shows below, so there is always something to add.

### Tonight and "Pick for me" rules (`domain/rules/TonightRules.kt`)
- Only Want-to items are considered.
- **Fits the time**:
  - A movie fits when its runtime is within the time you picked. A movie with no known runtime only fits "Any".
  - A show fits when one episode does. A show with no known episode length is assumed to run 45 minutes.
  - Books and games always fit, because you can stop after a chapter or a level.
- **Suggestions**:
  - Older additions come first.
  - Media types take turns, so you get a mix. The type holding the oldest item goes first.
- **Pick for me**:
  - It draws at random from everything that fits, not just the three suggestions.
  - It avoids the previous pick unless that is the only thing that fits.

### Data: "popular this week" from the same three sources
Each type makes one call, only when you view it. Results are kept for 6 hours in memory. No user data is sent.

| Type | Request |
|---|---|
| Movies | TMDB `GET /3/trending/movie/week` |
| TV | TMDB `GET /3/trending/tv/week` |
| Games | IGDB `POST /v4/games`: games released in the last 120 days, most hyped first, without editions or ports (`version_parent = null`) |
| Books | Open Library `GET /trending/weekly.json`. Its works have the same fields as search results, so the search mapper is reused. |

I checked all three live before building on them.

### Other changes
- **New Kit pieces**:
  - `ScreenSection` (a section heading, its content and the entrance animation), now used by both the shelves and
    Home;
  - `ChoiceGroup`, a connected toggle group.
- **Shared Continue cards.** The pager and card moved from the shelf into `ui/components/ContinueCards.kt`, so
  Home and the shelves share one implementation.
- **Quick step in the repository.** The one-tap step (+1 episode, +10 pages, +5%) is now
  `ProgressRepository.quickStep`.
- **Search for every type.** `SearchViewModel` searches every type when its route has no type (Home), and
  `SearchField` takes a null type. Snackbars and the list picker for search moved into `SearchSupport.kt`, which
  the shelves and Home share.
- **Row text on accent cards.** `MediaRowCard` now takes its text colour from its container, so text on an accent
  card such as the Tonight pick keeps its contrast in dark mode.

## Files
- **New**:
  - `ui/home/HomeScreen.kt`, `ui/home/HomeViewModel.kt`
  - `domain/rules/TonightRules.kt`
  - `ui/components/ContinueCards.kt`
  - `ui/search/SearchSupport.kt`
  - `res/drawable/ic_home.xml`, `res/drawable/ic_home_filled.xml`
- **Changed**:
  - Data: `TmdbApi`/`TmdbDataSource`, `IgdbApi` (queries)/`IgdbDataSource`, `OpenLibraryApi`/`OpenLibraryDtos`/
    `OpenLibraryDataSource`, `MediaRepository` (`popular`), `ProgressRepository` (`quickStep`)
  - Navigation: `HammockNavHost` (Home destination, start screen), `FloatingNavBar` (`TopTab`, five tabs)
  - Shelf: `ShelfScreen`, `ShelfViewModel`
  - Search: `SearchViewModel`, `SearchContent`, `SearchUiState`
  - `Kit.kt`, `strings.xml`
- **Tests**:
  - New: `TonightRulesTest`, `HomeViewModelTest`, `HomeScreenTest`
  - Changed: `ApiClientsTest`, `RepositoriesTest`, `Fixtures`, `TestDoubles`

## Tests: 128 passing, 0 failing (up from 103)
- **TonightRulesTest (10)**:
  - time fit for each type;
  - only Want-to items count;
  - types mix and older additions come first;
  - suggestions respect the time;
  - Pick for me draws from everything that fits, avoids the last pick, is random, and handles one item or none.
- **HomeViewModelTest (7)**:
  - Now across types;
  - Tonight follows the time;
  - pick, pick again (never the same), Start moves the pick to Now;
  - nothing to pick when empty;
  - Popular marks what you own and switches type;
  - an offline Popular shows a notice and Retry works;
  - the quick step from Home.
- **HomeScreenTest (3, Compose)**:
  - the empty Home welcomes you and still shows Popular;
  - Pick for me lands on a pick and Start begins it;
  - tapping a popular title adds it.
- **Data**:
  - the trending/popular request for each API (path, query, IGDB body);
  - the popular cache, type filter and 6-hour expiry;
  - failures are not cached;
  - `quickStep`.
- `ktlintCheck`, `assembleDebug` and `assembleRelease` (R8) all pass.

## Checked on the emulator (Pixel 10a) with real data
Screenshots are in `docs/screenshots/m5/`.

| Screenshot | Shows |
|---|---|
| `home-light` / `home-dark` | header, search, Now |
| `tonight-pick-light` / `tonight-pick-dark` | Tonight with a landed pick |
| `tonight-shuffle-light` | mid-shuffle ("Picking…") |
| `lists-popular-light` / `lists-popular-dark` | Your lists and Popular |
| `popular-games-light`, `popular-books-light` | live IGDB and Open Library rows |
| `search-all-light` / `search-all-dark` | mixed-type search with type chips |
| `movies-five-tabs-light` | a shelf under the five-tab bar |

- I fixed one issue found on the device: the pick card's grey text was too faint on the dark accent card.
- I did not capture the empty Home on the device, because that needs your emulator library wiped. The
  `HomeScreenTest` and the `HomeEmptyPreview` preview cover it.

## Assumptions
- **Popular** came from your earlier request for "popular topics" on Home. The spec's Milestone 5 lists Now,
  Tonight and Your lists. Popular adds three read-only endpoints on the same three APIs.
- **Settings button.** The spec puts a Settings icon on Home. Settings is built in Milestone 6, so the button
  comes then.
- **Books' quick step** stays "+10 pages", as on the shelves. The spec suggests a page-number field; exact pages
  are set on the item's page.
- **Your lists on Home** leaves out empty lists.
- **The time choice and Popular type** are kept while the app runs. They are not saved between launches.

## Open questions
1. **Search ranking across sources.** Results are merged source by source, so in an all-types search TMDB titles
   come first. For example, "hades" tops with an anime rather than the game. Should I rank exact and near-exact
   title matches first, across sources?
2. **Popular games.** The row shows recent releases ordered by IGDB "hypes", which is one request.
   - Hypes count the people who followed a game before its release, so this favours big anticipated launches.
   - IGDB also offers a "PopScore" (`popularity_primitives`), which needs a second request per load.
   - Is the current approach good enough?
3. **Start on the pick.** Is moving the pick straight to In progress right, or would you rather it only opens the
   item's page?
