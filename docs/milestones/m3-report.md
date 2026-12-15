# Milestone 3 report: Search and add

## What was built

- **Search screen** (`ui/search`), opened as the start screen until Home exists in Milestone 5:
  - One search field (auto-focused, clear button, the keyboard's Search key and scrolling both put the keyboard away).
  - Filter row: All, Movies, TV, Books, Games, as Expressive toggle buttons that change shape when selected.
  - Results from TMDB, Open Library and IGDB grouped by media type, with group headers when more than one type is
    shown. Groups follow where each type first appears, so TMDB's ranking decides whether TV or movies lead.
  - Each row: poster thumbnail, title (2 lines), year and author/studio/network, media-type chip, a **+** button
    (one tap adds to "Want to"), and a **⋮** button for choosing lists. Long-pressing the row also opens the lists.
    Items already saved show a checkmark instead of +.
  - "Added to Want to" snackbar with a **Lists** action.
  - Calm states: invitation before typing, loading indicator, "Nothing found for …", "You're offline" with
    Try again, and an inline notice per failing source (offline, busy/rate-limited, key missing or wrong) with
    Try again. One source failing never hides the others.
- **List picker sheet**: tick any lists, create a new list in place, Save. For a new item at least one list is needed.
- **Search ViewModel**: 300 ms debounce, minimum 2 characters, stale searches cancelled when you keep typing or
  change filter, only the sources for the selected filter are asked, session cache from Milestone 2.
- **PosterImage** (`ui/components`): fixed 2:3 frame (3:4 for games), 14 dp poster corner, `surfaceContainerHigh`
  placeholder with the media-type icon while loading or when there's no image, title as content description,
  crossfade off when animations are off. Sizes match the display: TMDB w185 for row thumbnails, w342 for grids,
  w780 for detail.
- **MediaTypeChip** and media-type icon/label helpers.
- **Coil** shares the app's OkHttp client and keeps posters in a disk cache (2 % of free space).
- **Icons**: 15 Material Symbols Rounded vector drawables; their Apache 2.0 licence is saved in `res/raw`
  for the licences screen.
- **Navigation**: type-safe Navigation Compose host with the search route.

## Checked on the emulator with your keys

- Searched "dune", "zelda" and "severance": TMDB, IGDB and Open Library all return results with posters.
- Add, the checkmark, the snackbar and the list sheet work.
- Airplane mode shows the offline state; turning it off and pressing Try again recovers.
- The **R8-minified release build** (signed with the debug key only for this test) searches all three sources,
  so serialization and Retrofit survive minification.
- 200 % font size: text wraps without clipping; the filter row scrolls sideways.

## Fixes found while testing

- Open Library sends a blank image for missing covers; URLs now ask for a 404 (`?default=false`) so the
  placeholder shows.
- Switching filters now scrolls the list back to the top.
- Groups were in a fixed order, which buried the TV show below nine obscure movies for "severance".

## Tests

`ktlintCheck`, `testDebugUnitTest`, `assembleDebug` and `assembleRelease` pass. **84 unit tests, 0 failures.**
New in this milestone:
- `SearchViewModelTest` (9): short queries stay idle, 300 ms debounce gives one request, filters, group order,
  add marks the row and announces it, partial failure notice, offline and retry, no matches, list picker.
- `SearchScreenTest` (3, Compose UI on Robolectric with the real ViewModel, in-memory Room and fake APIs):
  type and tap + saves the item and shows the checkmark and snackbar; the Books filter hides movies; the ⋮ button
  opens the list sheet.

## Screenshots

`docs/screenshots/m3/`: light and dark for idle, results, list sheet and offline, plus `light-5-font-200.png`.
The floating bar with emoji and mic icons in some shots is the emulator's keyboard toolbar, not the app.

## Assumptions and things skipped

- Search is the start screen for now; Back from it leaves the app. Home becomes the start screen in Milestone 5.
- Tapping a row that is already saved opens its lists; in Milestone 4 it will open the detail screen.
- `openLibrary.contactEmail` isn't set in your `local.properties`, so the Open Library User-Agent carries only the
  app name. I didn't add your email myself; add one if you want Open Library to be able to contact you.
- The library is still empty-state only outside search; there's no screen to see saved items until Milestone 4.

## Open questions

1. **Snackbar action colour.** The "Lists" action uses `inversePrimary`, which the prompt's colour table doesn't
   set, so it falls back to Material's default lavender (visible in the offline screenshot). I suggest adding
   `inversePrimary` = `#FFB693` (light, 7.8:1 on the snackbar) and `#9A3412` (dark, 5.6:1), tangerine tones.
   OK to add, or keep the default?
