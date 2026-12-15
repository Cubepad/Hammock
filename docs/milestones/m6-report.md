# Milestone 6 report: History, Settings, and the fixes from your review

## Fixes from your review

### Tapping a title only opens its page
- **Pick for me**: the pick card's button is now **Open**. It opens the item's page and changes nothing. The
  old **Start** button, which moved the pick to In progress, is gone.
- **Search results, Popular and shelf search**: tapping a title you don't have yet opens a new **title page**.
  It used to add the title. Tapping a title you already have opens its item page, as before.
  - The title page shows the poster, type, title, studio or author, year and length, then **Save it**
    (**Add to Want to**, or **Lists** to choose lists), then About (genres and overview, loaded from the source).
  - Once you save it, the page becomes the item's own page, and Back skips the title page.
  - If details can't load, the page keeps what it already knows and says why ("You're offline", and so on).
- **Adding in one tap still works**, through the small **+** on each Popular poster and on each search row. A long
  press still picks lists.

### Bigger poster on the item page
The hero poster on item and title pages grew from 188 to 220 dp wide. The backdrop behind it grew from 520 to 560 dp to match.

### Dark mode: the sky blends into the page
- The sunset gradient used to stop in a hard line at the bottom of the header.
- It now runs on 96 dp past the header and eases into the page colour over 12 smooth steps, so there is no edge.
  This applies on every screen and in both themes.

### Predictive back works again
- **Cause**: the shared poster animation between a list and the item page. During the back gesture the poster
  was drawn outside the page and left ghost frames over the screen behind. On top of that, the default predictive
  animation shrank the page to 70%.
- **Fix**:
  - I removed the shared poster animation, because it can't follow a gesture you can cancel halfway.
  - Pages now follow your finger: they shrink to 86%, drift away from the edge you swipe from and round their
    corners to 32 dp, while the page behind fades up.
  - Cancelling the swipe puts the page back. Letting go finishes the back.
  - Checked on the device: `predictive_back_mid.png` is mid-gesture.

### No icons beside the tab headings
The Movies, TV shows, Games and Books headings no longer have a type icon. The bar below already shows the type.

### One consistent look
- **Grouped rows.** Lists of rows now look the same everywhere:
  - rows sit 2 dp apart in one block;
  - the block keeps the 24 dp card corners at the top and bottom;
  - the corners between rows are a tight 6 dp.

  This covers the Tonight suggestions, search results ("More results"), a list's rows view, History, Settings and
  Licences. A dragged row lifts out of the group with full corners.
- **New Kit pieces**:
  - `groupedShape(index, count)` and `GroupedColumn`;
  - `ListRow`, a plain row with a title, a line under it and an optional end. With `checked` set, the whole row is
    one switch for TalkBack.
- **Choice groups** (time budget, Popular type, filter runtime, status, theme) use one container colour, a step
  above both the page and cards. Unselected choices now stay visible on a card.
- **Home header**: History and Settings buttons. Lists stays reachable from **See all** on Home and from every
  shelf header. With three buttons, the greeting got cut off.

## Milestone 6: what was built

### History (`ui/history`, `domain/rules/HistoryRules.kt`)
Open it from the clock button on Home.
- **The year card**:
  - the year, with arrows to the years before and after (only years with something finished; an arrow is greyed
    out at either end);
  - the year's total in large numerals;
  - a tile for each type with its count. Types you finished nothing in are muted.
  - Stepping years slides the totals in from the side you moved towards.
- **Finished items**: that year's items, newest first, grouped by month ("December" with a count). Each row shows
  the poster, "Finished Dec 7" (in the phone's date style), your rating if you gave one, the studio or author, and
  a type chip. Tapping a row opens the item.
- **Rules**:
  - Dates are in your time zone, so something finished just before midnight counts on the day you finished it.
  - Items without a finish date are left out.
  - With nothing finished at all, a calm empty state says what will appear.

### Settings (`ui/settings`)
Open it from the gear button on Home.
- **Appearance**:
  - **Theme**: System, Light or Dark. This applies everywhere at once, including the status bar icons, and is
    saved.
  - **Wallpaper colours**: dynamic colour. It is off by default, which keeps the sunset palette.
  - **Starting in dark**: the saved theme is read before the first frame, so a dark choice never flashes light on
    launch.
- **Notifications**: **Release alerts**.
  - Turning it on asks for notification permission first.
  - If you refuse, it stays off, and a snackbar offers **Open settings**.
  - The preference is saved now. The worker that sends the alerts is Milestone 7.
- **Your library**:
  - **Export library** opens the system save dialog with `hammock-YYYY-MM-DD.json` suggested.
  - **Import library** opens the system file picker.
    - The file is read and checked fully first.
    - A dialog then says what's in it ("10 titles and 1 list, exported on Dec 8, 2026") and asks before replacing
      anything.
  - Results show as snackbars ("Library exported", "That file isn't a Hammock export…").
- **About**:
  - Hammock and its version.
  - **Movies and TV from TMDB**: the TMDB logo, then the exact sentence "This product uses the TMDB API but is not
    endorsed or certified by TMDB."
  - **Games from IGDB** and **Books from Open Library**, each opening its site.
  - **Open-source licences**.
- **Licences**:
  - every library in the release build, with its maker and licence;
  - the fonts and icons;
  - tap one to read the full licence in a sheet, reflowed for the phone's width.

### Export and import (`data/backup`)
- **Format**: versioned JSON (`"format": "hammock-backup"`, `"version": 1`) with readable ISO dates. It holds
  every item with its status, dates, rating and note; every list with its order; progress; and TV episodes with
  what's watched.
  - Images are stored as source references, as in the database. Never image data or URLs; the test export from
    the emulator contains no "http".
- **Import checks before anything changes**, and reports each case:
  - not JSON or not a Hammock file → "isn't a Hammock export";
  - from a newer version → "update the app";
  - contradicts itself → "damaged… your library hasn't changed". This covers duplicate ids or titles, ratings
    outside 1–5, entries pointing at missing items, and two default lists.
- **Replace** happens in one database transaction: if anything fails, nothing changes. Afterwards there is always
  a Want to list, and the old lists' view settings are forgotten.
- JSON work runs off the main thread. Files over 16 MB are refused.
- No schema change: the new `BackupDao` only reads and writes the existing tables, so the database is still
  version 1.

## Files
- **New**:
  - History: `domain/rules/HistoryRules.kt`, `ui/history/HistoryViewModel.kt`, `ui/history/HistoryScreen.kt`
  - Settings: `domain/model/AppSettings.kt`, `data/repository/SettingsRepository.kt`,
    `ui/settings/SettingsViewModel.kt`, `ui/settings/SettingsScreen.kt`, `ui/settings/LicencesScreen.kt`
  - Backup: `data/backup/BackupFormat.kt`, `BackupCodec.kt`, `BackupRepository.kt`, `DocumentFiles.kt`;
    `data/local/BackupDao.kt`
  - Title page: `ui/detail/TitleViewModel.kt`, `ui/detail/TitleScreen.kt`
  - Resources: `res/drawable/ic_chevron_left.xml`, `ic_chevron_right.xml` (Material Symbols "expand_more",
    turned); `res/drawable/tmdb_logo.xml`; `res/raw/license_materialkolor_mit.txt`
- **Renamed**: `res/raw/license_material_symbols_apache.txt` → `license_apache_2_0.txt`. It is the shared Apache
  text for every Apache-licensed library.
- **Removed**: `ui/components/MediaTypeBadge.kt`
- **Changed**:
  - `MainActivity` (theme from settings, system bar icons), `AndroidManifest.xml` (`POST_NOTIFICATIONS`)
  - `di/DataModule.kt` (settings DataStore, work dispatcher, `DocumentFiles` binding), `HammockDatabase`
    (`backupDao`)
  - `HammockNavHost` (History, Settings, Licences and Title routes; predictive back; no shared elements),
    `Motion.kt`
  - `Kit.kt` (grouped rows, `ListRow`, sky fade, `ChoiceGroup` colours, `ScreenHeader` without the leading
    badge), `SunsetSky.kt`
  - `HomeScreen`/`HomeViewModel`, `ShelfScreen`, `SearchContent`, `ListDetailScreen`, `FilterSheet`,
    `ItemDetailScreen`, `PosterCard`, `ContinueCards`, `MediaRepository` (`details`), `strings.xml`

## Tests: 148 passing, 0 failing (up from 128)
- **HistoryRulesTest (5)**: newest first, grouped by month; year totals for every type, with undated items left
  out; choosing a year and stepping between years; time zones; nothing finished.
- **HistoryViewModelTest (1)**: finishing items puts them in History, and stepping to last year shows last year's.
- **BackupTest (5)**:
  - export then import gives back exactly the same library (items, lists, order, progress, rating, note);
  - the file is versioned JSON with readable dates and no URLs;
  - a file without a default list still leaves one;
  - non-exports and newer versions are recognised;
  - six kinds of self-contradicting file are refused.
- **SettingsViewModelTest (4)**:
  - theme, wallpaper colours and release alerts are saved;
  - export then import asks first, then replaces;
  - a non-export or unreadable file is refused and nothing changes;
  - cancelling leaves the library alone.
- **TitleViewModelTest (3)**: opens with what it knows, then fills in the details; saving gives the library id;
  failed details say why and keep what's known.
- **LicencesTest (1)**: reflowing a licence keeps its paragraphs.
- **Changed**:
  - `HomeScreenTest`: the pick's **Open** opens the item and changes nothing; tapping a Popular poster opens its
    page; the **+** adds it.
  - `HomeViewModelTest`: a pick never repeats and never changes status.
- `ktlintCheck`, `assembleDebug` and `assembleRelease` (R8) all pass.

## Checked on the emulator (Pixel 10a)
Screenshots are in `docs/screenshots/m6/`.

| Screenshot | Shows |
|---|---|
| `home_light` / `home_dark` | History and Settings buttons; grouped Tonight rows |
| `history_light` / `history_dark` | the year card, totals by type, December's group |
| `settings_light`, `settings_light_2` | Appearance, Notifications, Your library, About |
| `settings_dark`, `settings_dark_2` | Dark chosen in the app while the phone is in light mode |
| `predictive_back_mid` | mid back gesture from History to Home |
| `shelf_dark` | Movies with no icon beside the heading |
| `title_dark` | a Popular title opened by tapping it, with the bigger poster |
| `export_picker`, `import_confirm` | the export save dialog, and the import check before replacing |
| `licences_dark`, `licence_sheet_light` | Licences and one licence's text |
| `about_tmdb_logo` | About with the TMDB logo above its attribution sentence |

- **Export and import.** A real export to Downloads (38 KB, 10 titles, no URLs) read back as far as the confirm
  dialog. I chose **Cancel**, so your emulator library is unchanged, and then deleted the test file. The replace
  itself is covered by the round-trip tests.
- **Theme.** I set it back to **System** afterwards.

## Assumptions
- **The year selects both the totals and the list.** History shows one year at a time, with arrows between
  years, rather than every year in one long list.
- **Release alerts toggle.**
  - It is built now: it asks for the notification permission and saves the preference. Turning it off needs no
    permission.
  - The worker that checks release dates and notifies comes in Milestone 7.
- **Lists left the Home header** to make room for History and Settings. It is still one tap away (**See all**, or
  any shelf header).
- **Import replaces; it doesn't merge.** That is what the spec says, and the dialog states it.
- **The licences screen** groups AndroidX libraries the way they are published. MaterialKolor's MIT notice uses
  the copyright line from its repository ("Copyright (c) 2026 Jordon de Hoog").

## Open questions
1. **Search ranking across sources** (from Milestone 5) is still open.
2. **Popular games** (from Milestone 5): is the IGDB "hypes" ordering good enough?

## The TMDB logo
- **Download**: with your OK, I downloaded TMDB's "Alt short" blue logo (`blue_short-….svg`, 2,065 bytes) from
  themoviedb.org's logos page.
- **Conversion**: I turned it by hand into `res/drawable/tmdb_logo.xml`: the same single path and TMDB's own
  green-to-blue gradient, with nothing redrawn or recoloured. No library was added.
- **Size**: it shows 20 dp tall at the top of the TMDB credit in About, which reads "TMDB logo" to TalkBack.
