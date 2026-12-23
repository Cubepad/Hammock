# Polish and redesign pass

A pass on how Hammock looks and moves, after "it doesn't look or feel polished" and "settings menu isn't good". The sunset sky, fonts, accent colour and floating icon bar are unchanged. No new libraries and no Room changes.

## What changed

### Navigation and back gesture
- **Moving between tabs (and back from a tab to Home)** is now a quick fade-through: no card, corners, shadow or dim. The predictive-back card is only used for real pages.
- **Back on a page** (item, list, History, Settings, About, Licences): the page shrinks to 0.9 with 28 dp corners that appear at once, moves a little toward your finger, and casts a lighter shadow (8 dp, was 24 dp). The screen below brightens as you swipe.
- **Opening a page** slides it in from the right on a shared axis. Before, it used the same scale-in as a tab switch.
- **Lists on tab screens** fade out behind the floating bar instead of running into it.

### Shared pieces
- **Page header** (Settings, History, Lists, About, Licences): the back button has its own row, and the large title sits under it on the same left edge. As you scroll, the large title folds away and a small title fades in next to the back button. This removes the large gap under the header.
- **Tab header**: the buttons now line up with the title instead of with the title and summary together.
- **Scrolling under the header**: once the header has collapsed, content fades into the sky instead of being cut off at a hard edge.
- **New empty state**: the type's icon sits on a sunset disc in front of two faint poster outlines, with a title, one line and one button. It uses the theme's colours.
- **Book tint**: moved from lavender into the sunset range (light `#FADADD`/`#6E2840`, dark `#4A1F2C`/`#F5BCC9`), as approved in the plan.

### Settings
- **Layout**: grouped rows, each with an icon on a tinted disc, a one-line summary, and a switch or chevron.
- **Theme**: three small sky previews (System is half light, half dark), with an outline and a tick on the one in use.
- **About Hammock** is now its own page: the app's mark and version, then each data source with its link. The TMDB logo and the exact attribution sentence are there.
- **Version**: a small "Hammock 1.0" line at the end of Settings.
- **Icons**: palette, bell, upload, download, info and article come from Material Icons (Apache 2.0, taken from the Android Studio install). The licences entry now reads "Material Symbols and Material Icons".

### Item page
- **Top bar**: it turns solid and takes the title exactly when the hero title reaches it. The hero title fades and lifts on its way there, so the two never overlap.
- **Hero**: year, length and up to two genres sit as pills under the title.
- **One action row**: a big button for the next step, with the status beside it as a button that opens the four statuses.
  - Next steps: "Mark as watched", "Start reading", "Watched S2 · E2", "Mark as played".
  - This replaces the four-way status card and the separate "Mark as watched" button.
- **Description**: moved up under the actions, cut to 4 lines with More/Less, plus "Details from …".
- **Progress and Rating**: sections with a heading rather than identical boxed cards. The episode button that duplicated the top action is gone.
- **Lists and Note**: two grouped rows. The Note row opens a bottom sheet editor.
- **Unsaved titles**: the title page shares the same top bar, hero and description.

### Shelves
- **Empty shelf**: the new empty state with a "Search {type}" button, which focuses the search field. Under it, a **Popular this week** row with one-tap add.
- **Shelf with fewer than 4 items**: the popular row shows under your items too. It comes from the same popular endpoints Home already uses. If it fails, the row is left out.

### Home, Lists, History, Search
- **Continue card**: title, progress and the step button are grouped and centred next to the poster, with no dead gap.
- **Lists**: with fewer than 4 lists, a dashed "New list" tile sits in the grid, so one list never stands alone. From 4 lists up, the floating button comes back.
- **History**: uses the new empty state.
- **Search hint** on Home is "Search everything", so it fits on one line.
- **Search before you type**:
  - It shows your recent searches. Tap one to run it again, or Clear to remove them all.
  - A search is saved when it leads somewhere: you open, save or file a title from it. Up to 8 are kept, newest first, with no repeats.
  - They're stored on the phone in the settings DataStore (`recent_searches`) and never sent anywhere.

## Left out of the plan
- **Last export date in the Export summary**: not done. It needs a settings-model change, and the shorter summary already reads well.
- **"New list" tile on Home's lists row**: not done. Home has no create-list action, so it would need new plumbing. The Lists screen has the tile.
- **Type chips and a popular strip on the idle search screen**: not done. Home already shows popular titles, and the shelves now do too.

## Checks
- **Build:** ktlint passed; debug and release builds succeeded.
- **Unit tests:** 162 passed, 0 failed. That includes 5 new tests for the recent-searches rules (newest first, no repeats ignoring case and spaces, at most 8, blank searches ignored, saving and loading).
  - The status test now goes through "Start reading", then "Mark as read", then the status menu.
  - The tint contrast test checks the new book colours.
- **On the emulator (dark mode):**
  - Back from a tab is a plain crossfade. Back from an item page is the card.
  - The item page's top bar takes the title with no overlap.
  - Settings, About, the empty Games shelf (with Popular this week), the sparse Movies shelf and the idle search all look right.
- **Not checked yet:**
  - light mode;
  - a 200% font pass;
  - the a11y script;
  - the Lists and History screens on the device.

  The emulator's graphics driver crashed twice during this pass, so these were left for the next session.

## Round 2 (13 Dec 2026)

### Fixes
- **Empty screens:** the two grey rectangles behind the empty-state icon are gone. The icon now sits on a soft halo in the theme colour. An empty list's card shows a bookmark on a tinted panel instead of a blank poster outline.
- **Wallpaper colours:** when it's on, the sky at the top of each page takes its colours from the wallpaper palette too, so the header matches the rest of the app. When it's off, the sunset is unchanged.
- **Spacing:** the item page's year, length and genre pills now have a gap between rows.
- **Predictive back on pages:**
  - The page stays fully visible for the whole drag and only fades in the last moment, when you let go.
  - The page underneath slides in slightly as you drag, instead of sitting still.
  - Scaling follows a softer curve.
- **Tapping the tab you're on:** closes search and scrolls back to the top of that tab. Before, it left you in search.
- **Recent searches:** trailing punctuation is trimmed, so "avatar." and "avatar" count as the same search.

### New
- **Mark a whole season:** a "Mark season watched" button above the episode list, which becomes "Untick season" once the season is done.
- **Episode stills:** an image button beside it shows each episode's still from TMDB. The list stays text-only by default. The choice is kept in settings (`episode_stills`). Stills are fetched on request and kept in memory only, not stored.
- **Undo:** the snackbar after an action now has Undo, for:
  - Next episode, +pages and +% (Home and shelves);
  - status changes;
  - watched episodes, "watched up to here" and whole seasons;
  - saving to lists;
  - adding from search, where the snackbar also offers Lists to file the new title.

  Undo puts back the item's status, dates, progress and episode ticks as they were. There's no database schema change.

### Checks
- ktlint passed; debug and release builds succeeded; 162 unit tests passed.
- On the emulator (dark mode), these were checked: the episode list with and without stills, marking a season and undoing it, the back gesture mid-drag, wallpaper colours in the sky, the empty list card, and tapping the current tab while searching.
- **Not checked:** light mode for the new pieces, and undo for list changes on the device.

## Round 3: Keepsakes (13 Dec 2026)

Picked from three identity directions. Each saved title is drawn as the object it is, and finishing it prints a dated stamp. Discovery (popular, search) stays as plain posters: a title becomes a keepsake once it's yours. Colours, fonts, the sky and the nav bar are unchanged. Everything lives in `ui/components/Keepsakes.kt`.

- **Movies are tickets:** the poster, a dashed tear line with a notch bitten out of each side, and a stub with the title and the year, or the stamp ("Seen Dec 13"). On the item page, the hero is the ticket, with "Admit one" until you've seen it.
- **Shows are box sets:** the poster in a frame with the episode strip along the bottom, one block per episode (up to 12 blocks; longer shows share them out). On the item page, the episode strip replaces the wavy bar: watched episodes filled, the next one outlined.
- **Books have pages:** the cover with a spine crease and the page block showing at its edge. A book you're reading has a ribbon standing out of the top, on Home's Now card and on its page.
- **Finished books stand on a shelf:** on the Books shelf, Finished is a row of spines in each cover's colour, thicker for longer books, with the title up the spine.
- **Games sit in cases:** a hinged case tinted from the cover, with a header band carrying the game mark.
- **The stamp:** "Seen", "Watched", "Read" or "Played" with the finish date, in the accent colour, on the stub or on the cover.

### Checks
- ktlint passed; debug and release builds succeeded; 162 unit tests passed. The empty-shelf test now waits for the shelf to load (it failed once under a busy run).
- On the emulator (dark mode), these were checked:
  - the Movies, TV and Games shelves;
  - the movie ticket and game case item pages;
  - the stamp on a ticket and on the Finished row (Sonic 4 was marked watched, then set back to Want; its dates are empty again, as before);
  - the Lanterns episode strip.
- Books, checked with a temporary Atomic Habits that was removed afterwards:
  - the cover with its page edge;
  - the ribbon on Home's Now card and on the item page (the ribbon, page edge and crease now grow with the book's size);
  - the "Read Dec 13" stamp;
  - the spine on the Finished shelf.
- **Not checked on the device:** light mode and a 200% font size.

## Round 4: Discs, finishing and "what's left" (13 Dec 2026)

- **Games are discs in their sleeves** (replaces the hinged case). The cover is the sleeve. A disc tinted from the cover peeks out of its open edge, with grooves, a sheen and a centre hole, and the sleeve's shadow falls across it. When you start playing, the disc springs further out. On the item page the sleeve has the cover's glow.
- **Choose a status when you add.** Hold + (on Popular tiles, search results and a title's page) and pick Want, Watching/Reading/Playing or Seen/Read/Played. Movies offer Want and Watched. Anything other than Want is set straight away, so Seen is stamped with today's date. A title's page also has an "Already started or finished?" link. A plain tap still adds as Want.
- **The finish moment.** Marking a title finished presses the stamp onto the cover: it starts large and see-through, then springs into place with a small confirm vibration. After that a sheet asks "Stamped. How was it?", with stars and "Finished on": Today, Yesterday or Pick a date (future days are greyed out). Moving the date back moves the start date with it when needed.
- **Tap the stamp** to open the same sheet ("Your stamp") and change the date or the stars.
- **Home Now:** the first title keeps the big card. The rest are compact rows, each with a progress line and its own + step button. The Shows and Books shelves use the same stack.
- **What's left:** cards and rows say "6 episodes left, about 5 h 45 min" or "120 pages to go". Tonight's picks give the whole run of a show on its own line ("181 episodes, about 69 h"). Times under an hour are rounded to 5 minutes, then to a quarter hour, and to the hour from 10 hours up.
- **Smaller fixes:** the stamp on a book's, show's or game's page now hangs over the cover's bottom-left corner instead of covering the art. Lists are easier to reach: Home's "Your lists" sits above Tonight, ends with an "All lists" tile and shows as soon as you've saved anything. Each shelf header has a labelled "Lists" pill instead of a bare icon.

### Checks
- ktlint passed, the debug build succeeded, and all unit tests passed, including new tests for adding as finished, moving the finish date (never into the future) and the time rounding.
- On the emulator, in dark mode:
  - Phantom Blade Zero: the sleeve and disc, the disc sliding out on "Start playing", and the stamp pressing on when marked played. In the sheet, Today, Yesterday (Dec 12) and Pick a date (Dec 8) were each tried. Tapping the stamp reopened the sheet. The game was then set back to Want, which clears its dates.
  - Dune: Part Three was added as Watched by holding + on Home ("Added as Watched"), then removed with Undo.
  - Home Now with its big card and compact rows, and the "left" lines.
  - Your lists with its All lists tile, and the Games shelf's Lists pill.
- **Not checked on the device:** light mode and a 200% font size.

## Round 5: Small fixes (13 Dec 2026)

- **Square corners on the search skeleton:** the moving shine was painted over the whole block, corners and gaps included. It now lands only on the grey shapes, so their rounded corners show.
- **Stamp cut off while scrolling a title's page:** fading the cover as it scrolls away cropped anything hanging past its edge, which cut the corner stamp and the glow. The fade now applies to each part separately, so nothing is cropped. The same fix applies to the rise-in animation on cards, whose shadows and stamps were briefly cropped too.
- **Snackbars can be dismissed:** tap one, or flick it sideways or down. Its Undo and Lists buttons still work.
- **Stamp on a shelf tile was cut off** ("WATCHED DEC"). On a narrow tile the date now drops under the word, never splits, and stays inside the frame.
- **Caught-up shows did nothing on +:** when every episode is watched, the card says "All caught up" and the button becomes a check that marks the show watched, with Undo. A book on its last page ("On the last page") and a game at 100% get the same treatment.
- **Hard edge under the header after going back:** the list kept its scroll position but the header came back unfolded, so content was cut off square at its edge. The header now keeps how far it was folded, on every screen that has one.
- **Counts with zeros:** shelves no longer say "0 on the go" (just "4 saved"), an empty shelf shows no count, and Home leaves out whichever of "on the go" and "waiting" is zero.
- **Dark theme preview:** the swatches have a hairline edge, so the dark one's corners don't disappear into the card.

### Checks
- On the emulator, in dark mode, these were checked:
  - Loki's page mid-scroll, with the stamp whole;
  - Loki's two-line stamp on the TV shelf;
  - Lanterns showing "All caught up" with a check;
  - adding Dune and tapping the snackbar away, then removing Dune and swiping that snackbar away (Dune is back out of the library).

## Round 6: episode list and release dates

**Episode list** (`ui/detail/ItemDetailScreen.kt`)
- The episodes are now one rounded, grouped list, like Settings, instead of loose rows.
- A season header shows "Season 7 · 7 of 26 watched", with the stills switch and a "Tick all" / "Untick all" text button beside it.
- Each row has the episode number on a soft disc, or a 104 dp still with the number in its corner. Then comes the title, up to two lines, the air date, and a round tick ring at the end that fills in the accent and pops a check.
- The next episode is tinted, says "Up next" in the accent, and its still gets an accent ring.
- Watched stills dim to 55%, so the episodes still ahead stand out.
- Episodes that haven't aired yet are dimmed and read "Airs Dec 20, 2026".
- Untitled episodes read "Episode 10".
- Finished seasons get a tick on their season chip.
- TalkBack reads each row as one checkbox, with its label, its date and a long-press action.

**Release dates on Want items**
- `ReleaseRules.countdown` gives "Out tomorrow", "Out in N days" (under two weeks away), "Out Mar 11" (within about six months) or "Out Mar 2027" (further off). The month and day order follows the locale.
- Want tiles on the shelves show it as their caption.
- The item page shows "Out Mar 11, 2027" as an accent pill with a clock icon, in place of the year.
- Tonight's picks and "Pick for me" now skip anything not out yet. `TonightRules` takes `today`.
- New tests: the countdown boundaries, and the Tonight release filter. 168 tests pass.

## Round 7: one back animation and a softer sky

**Back from a page** (`ui/navigation/HammockNavHost.kt`)
- *Cause of the "sometimes a fade":* a slow edge swipe ran the predictive-back card, but a quick flick, the back arrow or the back button ran the ordinary pop, which was a slide and a fade. Both now use the same `backExit()` / `backEnter()`. The page lifts into a rounded card, shrinks to 90%, drifts towards the finger and fades out over the last 110 ms. Meanwhile the page underneath slides out from 8% to the left and brightens.
- *Smoother curve:* the old curve did almost all of its shrinking in the first few millimetres of the swipe. The new decelerate curve, (0.2, 0, 0.2, 1), keeps the card moving with the finger for the whole drag. The 36 ms fade, which read as a pop, is now 110 ms.
- *Dim under the card:* the dim only showed during a swipe, because on a plain pop the stack had already changed when the screen below drew. A destination listener now remembers that a page was just left.
- *Nav bar:* it waits 200 ms before sliding back in, so it no longer lands on top of the shrinking card.

**Sunset sky** (`ui/components/SunsetSky.kt`, `Kit.kt`)
- *The harsh change:* the sky ran straight to a sharp peak at the horizon, then dropped to the background in about 350 px. That read as a band.
- *Smooth joins:* the gradient is now 48 stops, with each stretch eased (smoothstep), so no two bands meet at a corner.
- *Longer fade:* the sky runs 176 dp past the header instead of 96 dp, so the fade into the page is gentler.

## Round 8: widget, yearly stats and the release calendar (14 Dec 2026)

**Now widget** (`ui/widget/NowWidget.kt`)
- Items sit in frosted, grouped rows on the sunset sky, with large outer corners and small inner ones, like the app's lists.
- Every item has a round step button that runs the same quick step as the Continue cards: next episode, +10 pages or +5%. It turns into a tick once that step finishes the item. Tapping anywhere else opens the item.
- The widget sizes itself exactly (`SizeMode.Exact`): as many rows as the height fits, up to three. Below 220 dp wide, it shows the poster on its own with the step button in the corner.
- The empty state uses the app's sunset disc and two lines. The widget picker's preview shows the new rows.

**History stats** (`domain/rules/HistoryRules.kt`, `ui/history/HistoryStats.kt`)
- *The year:*
  - The total counts up.
  - A pill compares it with the year before, for example "4 more than 2025", when there is history for that year.
  - Swiping the year card changes the year.
- *Stat tiles:* pages read, episodes watched, average rating and best streak (weeks in a row with a finish). Tap a tile to see a fact about it, such as pages a day, how tall the stack of books would be, or when the streak ran.
- *Month by month:* twelve bars that grow on a spring. Tap one to see that month's count and scroll to its titles. Months still to come are faint.
- *Highlights:* a row you can swipe: top rated, quickest finish, longest book, the author or studio you came back to most, and your top genre.
- *Limits:*
  - Everything is worked out from what you finished that calendar year, so it starts over each January.
  - Pages and episodes count a whole book or show on the day it was finished, since the library doesn't log daily progress.
  - There are no watching hours, as asked.

**Coming up** (`domain/rules/UpcomingRules.kt`, `ui/calendar/`)
- A month grid where release days show the poster of what comes out, with "+2" when more come out the same day. Today is ringed, and days that have passed are faint.
- Below the grid, the month's releases day by day, with "Today", "Tomorrow" or "In 5 days" on the next fortnight. Tap a day to jump to it. Use the arrows or swipe to change month.
- *What it shows:* titles you want or are in the middle of that aren't out yet, and new episodes of shows you haven't dropped. A premiere shows once, not also as episode 1. Episodes come from a new `TvEpisodeDao.observeAiringFrom` query. This isn't a schema change.
- *Where to find it:* the calendar button in Home's header.

**Tests:** 177 pass, 9 of them new:
- `YearStatsTest`: totals, months, highlights, the year-before comparison, days counted, streaks;
- `UpcomingRulesTest`: days and months, premieres shown once, an empty calendar.

## Round 9: system back, a softer dark sky and the Home header (14 Dec 2026)

- **Back is now the system's own.** All custom transitions are gone from the NavHost: the enter, exit and pop transitions, the predictive-back card, the dim, the rounded corners and the shadow. Navigation Compose's defaults run instead, and the system drives them during the back gesture, as Google's predictive back guide recommends. The two `BackHandler`s, which close search, are only enabled while search is open.
- **Dark sky:** the sunset keys are much dimmer (`#241529`, `#34192A`, `#41201F`), so the glow sits close to the `#1A110F` background and fades without a band. With wallpaper colours on, the dark sky is blended halfway towards the background. Light mode is unchanged. The widget's night sky matches.
- **Home header:**
  - a 16 dp gap between the greeting and the buttons;
  - the summary line folds away as you scroll, instead of only fading, so the collapsed greeting sits centred on the buttons;
  - the title shrinks to 80% instead of 70%;
  - the title's line height is trimmed so its letters centre on the buttons.

## Round 10: predictive back, fixed properly (14 Dec 2026)

**What was wrong.** Round 9 left Navigation Compose's own defaults in place. The 2.10.2 source has two problems:
- `predictivePopExitTransition` is only `scaleOut(targetScale = 0.7f)`, with no fade. During a swipe the page shrank as a square-cornered, fully opaque block. On release it kept shrinking, then disappeared in a single frame when the transition ended. With animations slowed 6×, the frames showed the page at about 75% in one capture and gone in the next.
- Taps on back, the back arrow and forward moves were a 700 ms crossfade.

The floating bar, which sits outside the NavHost, also slid in over the leaving page as soon as you let go.

**Fix.** NavHost now gets Google's motion spec for predictive back on full-screen surfaces, from the "Predictive back" design guide on developer.android.com, through its own transition parameters:
- the leaving screen scales from 100% to 90% and fades out by 35% of the gesture;
- the arriving screen fades in from 35% and settles from 110% to 100%;
- scale follows the system back curve, (0.1, 0.1, 0, 1).

NavHost still seeks the transition with the system gesture. Letting go plays the rest, and cancelling plays it backwards. The back arrow and button play the same motion, and going forward is its mirror image. The floating bar and its scrim fade in with the arriving screen, after the leaving one has gone. Reduce motion keeps plain fades. No custom back handling was added: the only `BackHandler`s are still the two that close search.

**Checked on the emulator, with animations slowed 6×:**
- mid-swipe;
- release: no frame where the page pops out;
- cancel: the page returns intact;
- the back arrow.

## Round 11: tabs as peers, rounded pages (14 Dec 2026)

- **Tabs crossfade.** Switching tabs, or going back from a tab to Home, is a 220 ms crossfade with no scaling. The tab on top fades over the other, which stays solid, so the screen doesn't darken halfway.
- **Pages have rounded corners while they animate.** The radius is the display's own (28 dp at least), from the first frame of the gesture.
- **List entrances play once.** They used to replay on every return, so a back swipe or tab switch showed items still sliding in. They now play on the first visit to a page, and on the tab the app opens on, but never during a tab switch.

Checked on the emulator with animations slowed 10x: tab taps, back from a tab to Home, back from an item to the tab it was opened from, and back from Home, which shows the system's own back-to-home preview.

## Round 12: the widget in the app's fonts (14 Dec 2026)

- The home screen draws widgets itself and doesn't load an app's font files, so the Now widget showed the system font. `WidgetText` now draws the words in DM Sans (headings) and Figtree (the rest), and sends them as tinted pictures. They still follow light and dark mode and the system font size, and TalkBack still reads them.
- The fade behind the text on the small widget is darker, so a poster's own logo doesn't fight the title.
- The widget picker's preview still shows its "Now" title in the system font.

## Round 13: new app icon (15 Dec 2026)

- **The icon is now a hammock strung in front of a sunset.** The sky, sun and sea are the background layer; the hammock, its ropes and their soft shadow are the foreground layer. The layers are 432 px PNGs, because Android vectors can't blur a shadow.
- **Themed icons have their own drawing:** the half sun and the hammock in one colour.
- **The status bar icon matches.**
- The old fallback WebPs are gone. Android 13, the oldest version supported, always uses the adaptive icon.
- Replaced in Round 16.

## Round 14: year in review, More like this, TMDB scores (15 Dec 2026)

- **Year in review.** History shows a "Your 2026 in review" card once a year has at least 3 finished titles.
  - Up to 7 pages: posters dropping into a hammock that sags as each lands, the total by type, the busiest month, hours and pages, favourites, top genre and author and best streak, then the card to share. Pages with nothing to show are left out.
  - Swipe, tap the sides or use Next. Nothing moves on by itself.
  - The share card is a 1080 x 1350 PNG, always in the light sunset. It is written to the app's cache and handed to Android's share sheet, so nothing leaves the phone until the user picks an app.
- **More like this.** A row at the end of movie, show and game pages, with one tap to save and press and hold for other choices. It uses TMDB's recommendations (its "similar" list was close to random when checked) and IGDB's similar games. Books have no row.
- **TMDB scores.** Movies and shows show "8.4/10 on TMDB" on their page and a smaller score on poster tiles. Titles with fewer than 10 votes show none. Scores and similar titles are kept in memory for 6 hours, not in the database, so they need a connection and there is no schema change.

**Fixed on the way:**
- A crash when opening a page. The page's corner radius could round to just below zero at the end of the opening animation, which Compose rejects. It had been possible since Round 11.
- The "Added to Want to" message touched both edges of the screen.

**Checked on the emulator** with a pretend year of 10 titles: every review page in dark and light mode, and at 1.5x text with animations off; the share sheet and the saved picture; a movie, a show and a game page; saving from the row. Once, a similar game's page opened already scrolled down; five further tries opened at the top, and the cause is unknown.

**Tests:** 193 pass, 16 of them new.

## Round 15: movies and shows told apart, studio pages (15 Dec 2026)

- **A movie and a show can share a TMDB number.** The library's unique key is now source, number and type; before, the second of such a pair couldn't be saved. This is the first database migration (version 1 to 2). It only swaps one index and touches no rows. The backup format is unchanged.
- **Studio pages.** The studio on a movie's page, and the network and studio on a show's page, are links to everything of theirs on TMDB, most popular first.
  - A studio with both has a Movies / TV shows switch and opens on the kind you came from. A network has shows only.
  - More load while scrolling. Titles in the library are ticked; the rest have the usual one-tap add.
  - Only the first studio TMDB lists is linked, which isn't always the best-known one (The Matrix gives Village Roadshow Pictures).
  - The links need a connection; offline the name stays plain text.
- With larger system text the posters get wider, so long words in titles don't split.

**Checked on the emulator:** the upgrade, over a real library: all 255 rows in the five tables were identical before and after. Studio and network pages in light mode; a studio page in dark mode, at 1.5x text and offline; opening a title from a studio page and going back. Adding from a studio page and Try again after going back online were not tapped through; they use the same code as Home and have unit tests.

**Tests:** 202 pass, 9 of them new, including one that builds a version 1 database and upgrades it.

## Round 16: a simpler app icon (22 Dec 2026)

- **The icon is now a sun settling behind three hanging folds of cloth.** The old scene had too many parts to read when small, and a hammock seen from the side left the top and bottom of the icon empty. The folds fill it, and still sag like a hammock.
- The foreground layer is a 432 px PNG, because Android vectors can't blur a shadow. The background layer is one colour.
- **Themed icons** use the same picture in four shades of the launcher's colour, without the glow.
- **The About page and the year in review share card** show the real icon, drawn from the launcher's own layers (`AppLogo`).
- **Notifications** use a solid version with two folds, because the status bar allows only one colour.
- The source artwork is in `design/fabric-icon`; the old icon's is gone.

## Round 17: small refinements

- **Search bar:** the X sits inside the bar and closes the search. The separate Cancel button is gone.
- **Page titles** start on the same edge as the content below them, on tabs and on pages with a back button.
- **Floating bar:** the fade behind it is now solid, so nothing shows around or below it.
- **Finished shows:** something with nothing left to watch, read or play goes after the rest on Home, the shelves and the widget, and its button says "Finish".
- **Long titles:** the big card grows for a two-line title. Before, the button was squashed from 40 dp to 10 dp.
- **Posters fading in** redraw only the picture, without recomposing the tile on every frame.
- **Smaller touches:** titles on a shelf say "Out now" for 30 days after release, a finished show no longer also says 100%, the add and list buttons in search have more room between them, and the Books title lines up with the other tabs.
- **Sorting** for Home and the shelves runs off the main thread.

Checks: 205 tests passed (3 new), with ktlint and the debug build. Seen on the emulator in dark and light.

## Round 18: game lengths, series, endless games

- **Game lengths:** game pages show about how long a game takes, from IGDB's `game_time_to_beats` (the normal run, or the story alone). Contradictory reports, like Fortnite's, count as unknown. Games in progress show about how much is left, Tonight shows the length, and with a time chosen its shortest games come first. Stored in the existing `runtimeMinutes`, so there is no migration. Games saved earlier pick it up when opened, or at their weekly refresh.
- **Next in the series:** finishing a movie offers the next one in its TMDB collection that you haven't finished, in the finish sheet and on its page. Undated movies are left out.
- **Games that never end:** "Track how far you are" on a game's page turns off its percent, bar and +5% step on Home, the shelf and the widget. The "Where you are" note, or "Playing", takes the percent's place. Stored as -1 minus the percent, so turning it on again returns to the old value and backups carry it. No migration.

Checks: 217 tests pass (12 new), with ktlint and the debug and benchmark builds. Seen on the emulator in dark. The startup profile was made again, with the release calendar added to its journey: median cold start 229 ms against 256 ms with the old one (12 starts each), which is within the spread between runs, so no real change.

## Round 19: share to Hammock, returning shows, sorting, shortcuts

- **Share to Hammock:** Hammock is in the share sheet for text and links, and in the menu for selected text ("Find in Hammock"). `ShareRules` finds the title in what other apps send: YouTube trailer names, page titles, headlines, and the words in a link's own address. Each likely title is searched until one comes back by the same name, which goes first.
  - A TMDB or Open Library link opens that exact title. If no guess is sure, the others are offered as buttons; if a link names nothing, the page asks for the title.
  - The shared link is never opened, so nothing is sent anywhere but the usual three sources. That also means a bare YouTube or IMDb link can't be recognised. IMDb numbers aren't looked up, because IMDb data is off limits.
  - Back returns to the app the share came from.
- **Returning shows:** a finished show with episodes that aired after you finished it is back on Home, the TV shelf and the widget as "New season · S2" (or "New episodes"). Its + starts it again, with Undo. It works from saved episodes, so there is no migration. When Home opens, shows you're watching or have finished are checked for new episodes, at most once a day each and 15 at a time.
- **Sorting Up next:** recently added (as before), waiting longest, shortest, or newest release, remembered for each shelf. "Shortest" shows each length, and looks up lengths for games saved before Round 18.
- **App icon shortcuts:** Search, and Pick for me, which makes a pick and scrolls to it.

Checks: 251 tests pass (34 new), with ktlint and the debug and benchmark builds. Seen on the emulator in dark: shares from YouTube, Steam, Goodreads and article text, adding and undoing, rotation, selected text, a returning show, sorting, and both shortcuts. Shares were sent as test messages rather than from the real apps, and light mode was not looked at.

## Round 20: game search by console

- **Console buttons** under the search bar on the Games shelf: PC, PS5, Xbox, Switch 2, Switch, PS4 and Mobile. Pick one or several; a game on any of them counts. IGDB does the narrowing (`where platforms = (...)`), so a filtered search still brings back full results. Xbox covers One and Series X|S; Mobile covers iOS and Android.
- **Each game in search says what it's on**, on Home too. Older consoles aren't named.
- The choice stays until the app closes. Platforms aren't saved with a game, so there is no migration.

## Round 21: the right title first

- **Home's search mixes its results.** They were listed by source: movies and shows, then books, then games. Now `SearchRules` scores each by how closely the title matches (or its author or studio) and how well known it is, so "elden ring" starts with the game and "dune" with the 2021 film. Anything that matches comes before anything that doesn't.
- How well known comes from TMDB votes and popularity, IGDB ratings and pre-release follows, and Open Library readers, each on its own scale. It is only used for ordering, and never saved.
- The search on each shelf keeps its source's own order. Sharing to Hammock gets the new order too.

## Round 22: the widget redesigned

- **The Continue card on the home screen.** Each card is the whole poster on its own blurred colours, with white words, the wavy line and a white step button. The old sky, frosted rows and flat bar are gone; the sky stays for the empty widget.
- **It says what's next.** Shows name the episode the button will mark ("S2 · E1", with its name, or when it airs) instead of the last one watched. Books show the page and games the percent, with what's left.
- **A layout for each size:** a strip for one row (new: the widget couldn't be one row tall before), poster and number side by side at 2 × 2, the poster on top at 2 × 3, the full card at 4 × 2, and at 4 × 3 the next one or two things underneath.
- **Quick taps:** the widget follows the library while it is awake, so each tap draws its own result.
- `WidgetWords` picks the words, `WidgetArt` draws the background, crop and line. White text keeps at least 5 to 1 contrast on any poster. Text follows the system font size up to 130%, since a card can't grow. No migration and no new library.

Checks: 271 tests pass (11 new), with ktlint and the debug build. Seen on the emulator at 2 × 1, 2 × 2, 2 × 3, 3 × 2, 4 × 1, 4 × 2 and 4 × 3, in light and dark, with large text, with one to three items and empty. Not seen: books, landscape, and other launchers.

## Round 23: a lighter bottom edge

- The solid block behind the floating bar is gone, on every tab, so posters and cards show around it as they scroll past. The list itself melts away from the middle of the bar to the edge of the screen, the way it already did under the header (`SkyScaffold`'s `bottomFade`). This undoes the solid fade from Round 17 and the lighter one before it. Lists still end above the bar, so the last item can be reached.
- Header buttons (Home's three, back buttons, Lists) are a see-through cream in dark mode instead of the card brown, which was as dark as the sky behind them. Light mode is unchanged.

## Round 24: two fixes on Home

- **Pick for me** plays its shuffle once per press. It used to replay whenever its card was drawn again: after switching tabs, opening a title, or scrolling away and back.
- **Your lists:** the "All lists" circle at the end of the row, which did the same as "See all", is now the dashed "New list" card from the Lists page, the same size as the lists beside it. With one list, the two share the width evenly. A new list opens straight away. Empty lists now show too, so a list you just made doesn't go missing.
- **Posters on a list card** close up to fit a narrow card, so the last one no longer runs into its edge.

## Round 25: the Lists page

- **New list** is the same size as the list cards beside it.
- **Hold a list** to rename it, move it earlier or later, or delete it. Deleting asks first and leaves the items in the library. "Want to" can be renamed and moved but not deleted, because new things are saved there. The order is the one Home uses too.

## Round 26: bold titles in the folded header

- The small title beside the back button is as bold as the large one it replaces (700, was 500), and a touch bigger (24 sp, was 22). The bar on a title's own page matches it.

## Round 27: colour themes

- **Settings, Colour theme.** Under System, Light and Dark there is now a grid of themes: Hammock's own sunset (still the default, unchanged), eight ready-made ones, the wallpaper's colours, and the user's own. It replaces the old "Wallpaper colours" switch; anyone who had that on keeps wallpaper colours.
- **Create a theme.** Three sliders (colour, vibrancy, accent), a dice button that rolls a theme and glides the sliders to it, and a small Hammock Home in light and dark as the preview. The name follows the colour until it is typed over. A custom theme can be changed or deleted by holding it, or with the pencil while it is in use.
- **How it works.** A theme is three numbers (`ThemeRecipe`). `recipeColors` turns them into a full light or dark scheme, sky and media chips, at fixed tones so text stays readable. Themes are saved with the other settings on the phone; no database change and no new library.
- **Not themed:** notifications, the app icon and the year-in-review share picture keep Hammock's own colours. (The widget and the library backup followed in Round 28.)
- **Checks.** `ColorContrastTest` covers every ready-made theme and 216 made-up ones, in light and dark, on cards, chips and sky. Saving, changing, deleting, damaged data and the old wallpaper switch have tests too.

## Round 28: your own library in search, hold menus, themes in the export

- **Search finds your own titles.** An "In your library" section comes first, at every letter and without a connection. It matches titles, authors, studios and networks, and notes (the row quotes the note). Online results follow, without repeating those titles. With a console filter on, only online results show, because the library doesn't store which consoles a game is on.
- **Hold a title for quick actions.** On Home, the shelves, lists, History and your own search results: start, finish, move back to Want to, drop, save to lists or remove. Each one offers Undo. In a list's own order, a hold still picks a poster up to move it; letting go without moving it opens the menu.
- **Themes in the library export.** The file now carries the themes you made and the one in use. Importing adds them and never replaces a theme already there; it only changes the app's colours if they are still Hammock's own. Older files import as before, and the file version is unchanged because the new parts are optional.
- **The widget follows the colour theme**, in light and dark: its empty state, the words on its button, and cards with no poster colour.
- **Checks.** New tests cover the library matching, search offline and before the online search runs, the hold menu and its Undo, and themes through export and import.
