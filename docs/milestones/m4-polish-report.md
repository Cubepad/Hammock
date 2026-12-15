# Milestone 4 polish: sunset theme and motion

This pass came between M4 and M5, at your request, and covers only the look and feel.

## What changed

### Sunset theme
- The colour scheme moved from Tangerine to **sunset**: a deep sunset orange (`#B33F0C`) leads, followed by a
  coral rose and a dusk violet. Surfaces are warm and peach-tinted.
  - The light background changed from `#FAF8F5` to `#FFF6EF`.
  - The dark background changed from `#121010` to a dusk `#1A110F`.
  - The window colours that show before Compose draws were updated to match.
- **The sunset sky** is Hammock's signature. Every shelf and list page has a sky gradient at the top: rose high
  up, apricot towards the horizon. In dark mode it is dusk violet into ember.
  - A sun breathes softly in the sky.
  - Two slow waves move along the horizon.
  - The sun **sinks behind the waves as you scroll**.
- All text pairs pass 4.5:1, including text on the sky. A new test checks this.

### Motion
- **Posters "develop" as they load.** Each one starts grey and slightly zoomed in, then colour floods in as it
  settles. While a poster loads, a soft sheen sweeps across a placeholder tinted for its media type. Posters
  already in memory appear at once.
- **Shared poster transitions.** Tapping a poster on a shelf or in a list flies it into the detail page, and it
  flies back when you return.
- **Spring page transitions**: pages scale and fade in with a spring.
- **Springy press.** Poster cards, list cards and the "Continue" card sink slightly under your finger and spring
  back.
- **Cascades.** Sections, grids and detail cards rise in one after another.
- **Detail-page counters.** Episode and page numbers roll up or down like a counter. Progress bars glide to
  their new value. Stars pop in one after another.
- **Shelf header.** It shrinks smoothly as you scroll. The type badge pops in with a spin when a tab opens.
- **Empty states.** The cookie-shaped badge turns slowly.
- When "Remove animations" is on in Android's settings, all of this is skipped.

### Navigation bar
- A floating, **icon-only** pill. The labels are gone; TalkBack still reads each tab's name and announces it as a
  tab.
- A sunset-gradient indicator **stretches** towards the tab you pick: its leading edge springs faster than its
  trailing edge. The new icon bounces in with a little twist.
- It slides away on secondary pages. Content scrolls behind it, and the snackbar sits above it.

### Shelves
- **"Continue watching / reading / playing" hero card** for the latest thing in progress:
  - the item's own poster, blurred and slowly drifting, fills the background;
  - the sharp poster, title, progress and a wavy bar in sunset orange sit on top.
- Other items in progress are under "Also watching".
- **Up next** is a larger carousel. The big item shows its title on a soft scrim.
- Section headings use the emphasized type with a count pill. They are no longer boxed in cards.
- The search field floats on the sky with a soft shadow.

### Item detail (poster colours kept)
- The poster is now the backdrop: blurred, behind the page, and moving at half the scroll speed.
- The sharp poster floats with a glow in the poster's own colour. It tips back in 3D as you scroll away.
- The page now **glides** from Hammock's colours into the poster's colours instead of snapping.
- The title is centred and large. Year and length sit in pills.
- The back and menu buttons float on round backings. When the hero scrolls off, a solid bar with the title fades
  in.

### Lists
- The Lists page and each list detail page have the sky behind their large app bars, and it sets as the bar
  collapses.
- List cards are springy and cascade in.
- List detail's toolbar uses the vibrant (orange) style.
- Row thumbnails are larger and fly to the detail page.

## Files
- **New:** `ui/motion/Motion.kt`, `ui/components/SunsetSky.kt` and `ui/navigation/FloatingNavBar.kt`.
- **Changed:**
  - Theme: `Color.kt`, `Tokens.kt`, `Theme.kt`, `colors.xml` (day and night).
  - Components: `PosterImage`, `PosterCard`, `ListCard`, `MessageState`, `SearchContent`.
  - Screens and app shell: `ShelfScreen`, `ItemDetailScreen`, `PosterColorScheme`, `ListsScreen`,
    `ListDetailScreen`, `HammockNavHost`.
  - `strings.xml`.
- No new libraries and no database changes.

## Tests: 103 passing
- New: `ColorContrastTest.textOnSunsetSkyMeetsContrast`.
- Poster-derived schemes are still checked for 10 seed colours. Lint and the debug build are clean.

Screenshots in light and dark are in `docs/screenshots/m4-polish/`.

## Round 2 (after feedback)
This round replaces parts of the pass above: the sun, the waves, the breathing sky and every rotation are gone.

- **Sky:** a still gradient with a straight edge: no sun, no curves, no movement.
- **Header and nav:** the type badge no longer spins, and the nav icons no longer twist. They keep their bounce.
- **Poster colours on detail pages are now instant.**
  - Fix: posters work out their seed colour as soon as they appear in any list, from a 48×72 copy of the image
    that's already loaded. The seed is kept in memory for the session (`PosterSeeds`), so the page opens
    already in the poster's colours.
  - Why it was slow: the old code started from a fresh download, quantised the full image, then played a long
    blend. There was also a bug: a page whose item loaded a frame late kept its empty first value, so it never
    took the cached colour.
  - On the emulator, a reopened page is fully in the poster's colours 350 ms after the tap.
  - A seed that still has to be worked out blends in over 220 ms.
- **Search bar:** a taller pill (60 dp) below the sky.
  - The search badge has a sunset gradient.
  - On focus, the outline turns primary and the shadow lifts.
  - The clear button pops in, and a Cancel button slides in beside the bar.
- **Continue card:** a pager of everything in progress, replacing the single card and the "Also watching" row.
  - Swiping between cards: neighbours peek in smaller and dimmer, with page dots below.
  - The card's look:
    - the shade takes a hint of the poster's colour;
    - a soft glow sits behind the poster, with a thin light border;
    - the label is a chip, and the progress line shows percent.
  - The backdrop no longer drifts.
  - A one-tap button moves progress on: *Next episode* (TV), *10 pages* (books) or *5%* (games). Movies have no
    button; the card just opens the page.
- **Search results:**
  - a result count;
  - a large **Top result** card (blurred poster tinted to its colour, two lines of overview, a white "Want to"
    button);
  - "More results" as soft cards with 72 dp posters, year in the accent colour and two lines of overview;
  - the add button pops into a tick when saved;
  - results press-shrink and cascade in;
  - grey skeleton cards with a sweeping sheen replace the spinner while the first answer loads.

**Files:**
- New: `ui/components/PosterSeeds.kt`.
- Changed: `SunsetSky`, `PosterImage`, `PosterColorScheme`, `MessageState`, `FloatingNavBar`, `ShelfScreen`,
  `ShelfViewModel` (`quickStep`), `ProgressRepository` (`stepPercent`, which mirrors `stepPage`),
  `SearchContent`, `strings.xml`.
- No new libraries and no database changes.

**Tests:** 103 passing. Lint, the debug build and the release build are clean. Screenshots: `v2-*.png` in
`docs/screenshots/m4-polish/`. In the search shots, the floating bar with emoji and mic icons is the emulator's
keyboard toolbar, not part of Hammock.

**Assumptions:**
- The quick-step sizes (1 episode, 10 pages, 5%) are my choice.
- Movies get no quick step, because "watched" would move the film off the shelf.

## Round 3: one design language
**Feedback:** the UI felt disjointed, like separate components with no shared vision, and some spacing was off.

**What was wrong:**
- **Five hues competing.** Orange buttons; pink tonal buttons and pills; blue, lavender and mint media-type colours.
- **No single card shape.** Cards used 24 dp, 32 dp or a dark blurred style seemingly at random. One shelf mixed three poster treatments (carousel, poster tiles, Continue card).
- **Headers differed on every screen.** The shelf had its own header, Lists used a stock app bar, the detail page used floating buttons. The same action button was styled three ways.
- **Labels and spacing.** There were all-caps eyebrow chips, and one-off sizes (3, 6, 10, 14 dp) scattered through the code.

**The system** (`ui/components/Kit.kt`, documented at the top of the file):
- **Paper and cards.**
  - Content sits on the warm background or on one card style: card colour, 24 dp corners, 16 dp inside, no shadow.
  - Rows of media use one row card. Posters have 12 dp corners everywhere.
- **One feature card per screen.**
  - Only the most important item gets the poster-backed card: blurred poster, shade tinted to the poster, 32 dp corners, white text, one white pill button.
  - That's the Continue cards on a shelf and the Top result in search.
- **Accent.**
  - Orange marks actions, selection and progress.
  - Information is a neutral sand pill: counts, years, lengths, genres, "In your library".
  - The sunset gradient appears in exactly three places: the sky, the selected tab and the search badge.
- **Colours.**
  - The four media-type colours now come from the sky: rose (movies), amber (TV), dusk violet (books), coral (games).
  - Material's tonal slot moved from pink to warm sand, so tonal buttons match.
- **Headings.**
  - One screen header for shelves, Lists and list pages: a badge or back button, a large title and a summary, round buttons at the end. It collapses the same way on every screen.
  - Section headings sit on the page, and cards name themselves with a smaller title.
  - Sentence case only; the all-caps eyebrows are gone.
- **Header buttons.** One round button style on every screen (back, lists, more), including over the detail poster.
- **Spacing.**
  - Four named distances: 20 dp to the screen edge, 32 dp between sections, 12 dp between cards and under headings, 16 dp inside cards.
  - The one-off sizes are gone.

**Screen by screen:**
- **Shelves:** "Continue watching" is a section heading above the pager. Up next and Recently finished use the same poster tile (the carousel is gone, so the shelf shows one poster treatment).
- **Search:** "Top result" and "More results" are section headings. Rows are the shared row card with sand add buttons. Notices are plain cards. The skeleton matches the real layout.
- **Detail:**
  - Status is now a card like Progress, Rating, Lists, Note and About, and all of them share the card style and 12 dp gaps.
  - Facts and genres are neutral pills, and the subtitle is quiet text instead of accent colour.
  - The top buttons use the shared round style.
- **Lists and list detail:**
  - Both use the shared sky header with a round back button, replacing the stock app bar.
  - List detail's toolbar now looks like the nav bar (a card-coloured pill) rather than a solid orange bar.
  - List rows use the shared row card.

**Files:**
- New: `ui/components/Kit.kt`.
- Changed: `Tokens.kt`, `Color.kt`, `Theme.kt`, `ShelfScreen.kt`, `SearchContent.kt`, `ItemDetailScreen.kt`, `ListsScreen.kt`, `ListDetailScreen.kt`, `ListCard.kt`, `MessageState.kt`, `SunsetSky.kt` (unused `SkyBackdrop` removed), and `TokensTest` (new token values).
- No new libraries and no database changes.

**Tests:** 103 passing, and lint and the debug build are clean. `ColorContrastTest` covers the new media-type colours and the retoned sand container.

**Fixes after checking on the device:**
- **Section headings with a count.** "Continue watching" was cut short when a count pill followed it. The heading now takes all the space the count leaves.
- **Feature cards.** They're 196 dp tall, sized to the poster, which removes an empty gap above the button.
- **Detail page.**
  - The Lists card uses the shared pills and a tonal "Edit lists" button, replacing outlined chips.
  - Once scrolled, the top bar uses the page's own warm background, replacing a cool grey strip.
- **Shared cards now set the content colour for what's inside**, as Material's Surface did. Before this, the episode "watched up to here" double-ticks were near-black on dark cards.
- **List grid.** Posters are cropped to the same 2:3, so rows of mixed types line up. Game covers keep their own 3:4 shape elsewhere.
- **List toolbar.** It gets the nav bar's shadow, so the two floating pills match.

**Screenshots:** `docs/screenshots/m4-polish/v3-*.png` covers every screen in light and dark: the four shelves, search, the detail page (top and cards), Lists, and a list as a grid and as rows. `v3-movies-empty-light.png` shows the empty state. In the search shots, the floating bar with emoji and mic icons is the emulator's keyboard toolbar, not part of Hammock.

## Noted for Milestone 5
- **Home** becomes the first tab, so the bar will have five tabs: Home, Movies, TV shows, Games, Books. Home
  summarises what you're into right now plus popular titles.
- Popular titles would come from TMDB, IGDB and Open Library endpoints, called directly from the phone like
  everything else.
