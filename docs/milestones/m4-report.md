# Milestone 4 report: Lists, item detail and the Expressive redesign

## What was built

### App shell: the whole app is organised by media type
- A bottom **navigation bar** (Material 3 Expressive `ShortNavigationBar`) with four tabs in this order:
  **Movies, TV shows, Games, Books**. The selected tab shows a filled icon, the others an outlined one.
- Each tab keeps its own back stack, scroll position and search text. Tapping the tab you're already on scrolls
  back to the top.
- Lists, list detail and item detail are secondary pages. They have no bottom bar and use a back arrow plus a
  floating toolbar or FAB, as the Expressive guidelines advise.
- One app-wide snackbar. Removing an item from its detail page shows "Removed …" with **Undo**, which puts back
  the item, its lists, its progress and its episodes.

### Shelves (one per tab), replacing the old search screen
- **Hero header**:
  - the type's icon in its own Expressive shape (movies a 9-sided cookie, TV a rounded square, books an arch,
    games a four-leaf clover);
  - the title in the emphasized headline style;
  - an "N saved · N on the go" summary;
  - a button that opens Lists.
- **Search** for that type only (for example "Search TV shows"). The Games tab only asks IGDB, the Books tab only
  asks Open Library, and Movies and TV only ask TMDB. Results, adding and the list picker all work as in M3.
- **Grouped sections**, each on its own surface:
  - **Watching / Reading / Playing**: posters with progress text ("S1 · E2", "Page 120 of 387", "40%") and a
    wavy progress bar.
  - **Up next**: a multi-browse carousel of what you want to get to.
  - **Recently finished**: posters with your star rating.
- A calm empty state for each type.

### Lists
- **Lists screen**:
  - a large flexible top app bar with the count;
  - a grid of list cards, each with up to 4 overlapping posters (newest in front) and the default list marked
    with a bookmark;
  - a "New list" floating action button.
- **List detail**:
  - **Grid** view (adaptive poster grid) or **rows** view (thumbnail, title, year · status, type chip).
  - A **floating toolbar** at the bottom with three buttons:
    - layout (grid or rows);
    - **Filter**, which turns filled and shows a count badge while filters are on;
    - **Sort**: your order, recently added, title A–Z, newest release, highest rated.
  - **Filter sheet** with four filters:
    - type and status (several at once);
    - runtime: any, under 1 h, under 2 h or under 3 h, as a connected button group;
    - genre: genres in this list, most common first.
  - The header says "Showing 2 of 3" while filters hide items. If nothing matches, a message offers to clear the
    filters.
  - **Drag to reorder**, using Reorderable:
    - in grid view, long-press a poster;
    - in rows view, drag the handle.
    - It only works in "your order" with no filters, so the order you see is the order saved.
    - A dragged poster grows slightly.
  - Each list remembers its own filter, sort and layout in DataStore.
  - The overflow menu can rename the list or delete it. The default list can't be deleted. Deleting a list keeps
    its items in the library.

### Item detail
- **Colours come from the poster.** The small cached poster is read, MaterialKolor picks a seed colour from it
  and builds a TonalSpot scheme for light or dark mode, and the page is themed with it. The background, surface
  and main text colours stay Hammock's. Until the poster loads, or if it has none, the page uses Tangerine.
- **Hero card** in the poster's container colour:
  - poster;
  - type chip;
  - title in emphasized headline style;
  - studio, author or network;
  - year · runtime, episode count or page count.
- **Status** as a connected button group with words for each type: Want · Watching/Reading/Playing ·
  Watched/Read/Played · Dropped.
- **Progress** depends on the type:
  - **TV**:
    - episodes are fetched from TMDB the first time the page opens, with a retry if that fails;
    - "N of M episodes watched" with a wavy bar;
    - a big "Watched S1 · E2" button for the next episode;
    - season toggles;
    - an episode list with checkboxes and a "watched up to here" button; the next episode is highlighted.
  - **Books**: −/+ page buttons around a large page number (tap it to type a page), and a wavy bar.
  - **Games**: a 0–100 % slider in 5 % steps, and a "Where you are" note.
  - **Movies**: one "Mark as watched" button.
- **Rating** (1–5 stars, tap the same star again to clear) appears once the item is finished.
- **Lists** the item is in, with Edit lists (the same sheet as search).
- **Note**, saved automatically 0.6 s after you stop typing.
- **About**: genres, overview and which source the details came from.
- Overflow menu: **Refresh details** or **Remove from library**. Stale details (older than 7 days) refresh when
  the page opens.

### Other changes
- `inversePrimary` was added to both schemes: `#FFB693` in light and `#9A3412` in dark.
- New libraries, which you approved: **MaterialKolor 5.0.1** (Apache 2.0) and **Reorderable 3.1.0** (Apache 2.0).
- 27 more Material Symbols Rounded icons, including filled versions of the four tab icons.
- "TV" became "TV shows" wherever the plural is shown.

## Bugs found and fixed while checking
- **Tabs didn't switch.** All four tabs shared one route class, so Navigation treated them as the same screen.
  Each tab now has its own route.
- **The shelf header sat under the status bar.** The app-level Scaffold was taking the top inset away from the
  screens. It now only reserves room for the navigation bar.
- **Fast taps on "+1 page" lost pages.** Two quick taps saved page 1 instead of 2. The step is now worked out
  inside the database transaction. A UI test found this.
- **Year captions in the list grid were clipped** by a rounded wrapper. The wrapper was replaced with a
  scale-up while dragging.
- **List card posters were stacked oldest in front.** The newest is now in front.
- **The genre filter showed "Drama" and "drama" separately.** Genres that differ only in case now count as one.

## Files
- **New:**
  - `ui/navigation/HammockNavHost.kt`, rewritten: `HammockApp`, `AppViewModel` and the routes.
  - `ui/shelf/ShelfScreen.kt` and `ShelfViewModel.kt`.
  - `ui/search/SearchContent.kt`.
  - `ui/lists/ListsScreen.kt`, `ListsViewModel.kt`, `ListDetailScreen.kt`, `ListDetailViewModel.kt` and
    `FilterSheet.kt`.
  - `ui/detail/ItemDetailScreen.kt`, `ItemDetailViewModel.kt` and `PosterColorScheme.kt`.
  - `ui/common/AppMessenger.kt`.
  - `ui/components/PosterCard.kt`, `ListCard.kt`, `MessageState.kt`, `MediaTypeBadge.kt`, `ProgressLabels.kt` and
    `NameDialog.kt`. `ListPickerSheet.kt` moved here from `ui/search`.
  - `domain/model/ListViewSettings.kt`, `domain/rules/ListFilters.kt` and
    `data/repository/ListSettingsRepository.kt`.
  - 27 icon drawables.
- **Changed:**
  - `SearchViewModel` and `SearchUiState`: search is now for one type.
  - `ListDao`: list rows with the date added and position, and `observeById`.
  - `MediaItemDao.observeByType` and `TvEpisodeDao.observeWatchedCounts`.
  - The repositories: `observeEntries`, `observeList`, `observeEpisodeCounts`, `observeByType` and `stepPage`.
  - `DataModule`: the list-settings DataStore.
  - `Color.kt` (inversePrimary), `PosterImage`, `strings.xml`, `MainActivity` and the version catalog.
- **Removed:** `ui/search/SearchScreen.kt` and its test, replaced by the shelf.
- **Database:** no schema change. It is still version 1 and needs no migration. Only new queries were added.

## Tests: 102 passing, 0 failing
- New tests:
  - `ListFiltersTest` (7): type, status, runtime and genre filters, all five sorts, when reordering is allowed,
    genre grouping.
  - `ListDetailViewModelTest` (2): filters, sort and order saved per list; rename; deleting closes the screen.
  - `ItemDetailViewModelTest` (5): a show syncs episodes when opened then advances, crossing seasons; sync
    failure is shown; the note saves after the pause; pages and the rating toggle; Remove posts an undoable
    message.
  - `ItemDetailScreenTest` (2, Compose UI): changing status saves it and shows the rating; tapping "+1 page"
    twice saves page 2.
  - `ShelfScreenTest` (2, Compose UI): empty shelf; search and add from the Movies tab finds only movies.
  - `DaoTest` (+2): list rows carry date added and position; watched counts ignore specials.
  - `ColorContrastTest` (+1): poster-derived schemes from 10 seeds (red, yellow, green, blue, purple, brown,
    cyan, near-black, near-white, orange), in light and dark, all pass 4.5:1 for text.
  - inversePrimary on inverseSurface passes too.
- Updated: `SearchViewModelTest` (9) for searching one type.
- ktlint is clean. Debug and release builds succeed.

## Checked on the emulator (Pixel 10a, Android 17) with real data
- Switching between the four tabs, each with its own search.
- Searched "severance" on TV shows and added it. Opening it fetched 19 episodes in 2 seasons from TMDB. The page
  turned blue from the poster. "Watched S1 · E1" moved the status to Watching and the next episode to E2. Back on
  the shelf it showed under Watching with "S1 · E1" and a bar.
- Lists, then the list detail. Tried grid, rows, the Movies filter ("Showing 2 of 3", the filter button filled
  with a badge), and clearing it.
- A movie with a warm poster gave the detail page a brown scheme.
- Remove from library, then Undo on the snackbar: the item came back.
- Screenshots are in `docs/screenshots/m4/`, in light and dark: the shelves, item detail (TV and movie), Lists,
  list grid and rows, the filter sheet, a filtered list, and the undo snackbar.

## Assumptions
- **History and Settings** are in Milestone 6. They will be header actions on the shelves, next to the Lists
  button, because the bar only holds the four types.
- **Home** (Milestone 5) needs a place. With the bar reserved for the four types, I plan to make the shelves the
  home. That would mean folding M5's "next up" and "pick for me" into each shelf rather than adding a separate
  Home tab. See question 1.
- **Status labels** are short ("Want", "Watching") so four fit in one row at normal text size. Lists still say
  "Want to", the list's name.
- **Poster colours** are worked out on the phone from the small poster, which is usually already cached. Nothing
  is sent anywhere and nothing new is stored.

## Open questions
1. **Home in M5:** fold its content into the four shelves (my recommendation, given the bar), or add Home some
   other way, such as a fifth tab or a header button?
2. **Poster colours on detail pages:** keep them (my recommendation), or always use Tangerine?
3. **At 200 % text size** the status labels shorten with "…" on narrow phones. Should they wrap onto two rows
   instead?
