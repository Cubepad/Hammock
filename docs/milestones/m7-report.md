# Milestone 7 report: release alerts, the widget, and a cleaner look

## First, something that went wrong

While I was restarting the emulator, it loaded an old snapshot from 26 November. That reverted its storage and
wiped the test library you had built up. I had also deleted the export file I made while testing M6, so there
was no copy to restore from.

I rebuilt a test library through search: 13 titles across movies, TV, books and games. From now on I always
start the emulator with `-no-snapshot-load`. Nothing outside the emulator was affected.

## Predictive back, redone

The old version showed the page behind at 60% opacity and slightly shrunk, which looked like a dark hole. The
leaving page had no edge, and on item pages a seam showed under the poster backdrop. Now:

- **The page you're leaving** shrinks to 86% and drifts a little toward the edge you swipe from. It quickly
  rounds to 32 dp corners and casts a shadow, so it reads as a card lifting off.
- **The page behind** stays full size and fully drawn from the first frame. A light dim (18% in light mode,
  45% in dark) lifts as you swipe.
- **Cancelling** puts everything back. **Letting go** finishes the back with no jump.
- **The seam:** item pages are fixed. The blurred poster now ends a little above the bottom of its fade, so no
  edge shows while the page is scaled.

Screenshots:

- `predictive_back_detail_light.png` and `predictive_back_detail_early_light.png`: an item page mid-gesture.
- `predictive_back_settings_dark.png`: Settings mid-gesture, in dark mode.

## A single look

- **One accent, one way.** The selected tab in the floating bar and the search button were a two-colour
  gradient; everything else uses solid tangerine. They are solid now too.
- **Item pages are one colour family.** The poster used to colour only the buttons, on a peach page. Now the
  page background, cards and text come from the poster's palette as well (`PosterColorScheme.kt`). The page no
  longer clashes with its own accents, and the contrast test still passes for every sample poster.
- **The type chip on item pages** ("Movie", "TV") now uses the poster palette. It used to be a fixed pink that
  clashed with green or blue posters.
- **Episode rows are simpler.**
  - Tap an episode to tick it off. Press and hold to mark everything up to it.
  - The extra "watched through" button on every row is gone. A short hint above the list explains the
    gesture, and screen readers announce the long-press action.
  - Air dates now read like "12 Jan 2025" in your locale, instead of 2025-01-12.
- **Season buttons** use the neutral tonal style, so the only strong colour is the season you're on.
- **New app icon.** A white hammock hung between two points, on a tangerine-to-ember gradient
  (`launcher_icon.png`). The same shape is the themed icon and the notification icon. It replaces the default
  Android robot.

## Release alerts

What happens when you turn on **Release alerts** in Settings:

1. Hammock asks for notification permission, as before.
2. It schedules a check that runs once a week, only with a network and a battery that is not low.

The check looks at everything that came out since the previous check. The first check looks back one week.

| What | When it's checked | What you get |
|---|---|---|
| Movies and games | Want or In progress | "Dune: Part Three is out now" once the release date has passed |
| TV shows | Any status except Dropped (a finished show can come back) | "Severance: season 3 has started", "The Bear: S4 · E3 is out", or "out now" for a premiere |
| Books | Not checked | No release data worth alerting on |

How the check works:

- **Requests.** Shows ask TMDB for their latest aired episode. That same answer refreshes the show's details,
  so episode counts stay current. Movies and games are only fetched again when their date is unknown or within
  two weeks; otherwise the saved date is used.
- **The notification.** Everything found goes into one notification. A single release opens that item. Several
  are listed in one expandable notification that opens Home.
- **Failures.** If a show can't be reached, the check tries again up to three times (with back-off) before
  posting what it found. Nothing is reported twice.
- **Turning alerts off** cancels the weekly check.
- **Where state is kept.** The last-check date lives in the settings DataStore. The database schema is
  unchanged, so no migration is needed.

New files:

- `domain/rules/ReleaseRules.kt`: what counts and when.
- `data/alerts/ReleaseChecker.kt`, `ReleaseAlertWorker.kt`, `ReleaseAlertScheduler.kt` and
  `ReleaseNotifier.kt`.
- `res/drawable/ic_notification.xml`.

WorkManager now starts through `HammockApplication` (Hilt workers) instead of at app startup.

On the emulator:

- Turning alerts on ran the check at once. It succeeded in under a second, then was booked again for seven
  days with both constraints (checked with `dumpsys jobscheduler`).
- No notification appeared. Nothing in the test library came out or aired between 1 and 8 December, so that
  was the right outcome. The unit tests cover each kind of alert.

## The widget

The widget is called **Now** and shows what you're in the middle of, newest first, like Home. After your first
look ("pretty bad"), I redesigned it around the app's own signature.

- **Small (2×2)**: the poster fills the whole tile. A dark fade at the bottom carries the title (up to two
  lines), where you are ("S1 · E2", "Page 5 of 163", "60%") and a thick rounded progress bar. If the poster
  can't load, the tile falls back to the sunset sky.
- **Medium (resize it wider)**: up to three items on the sunset sky, the same rose-to-page gradient as the
  app's headers, in light and dark. A bold "Now" heading has a tangerine count badge. Each row has a bigger
  portrait poster and a thick rounded bar instead of Glance's hairline indicator.
- **Tapping an item** opens its page, with Home behind it for back. Tapping the empty state opens Hammock.
- **Updates.** It redraws within a second when progress, status or a poster changes, with quick taps grouped
  into one redraw. It also redraws once a day.
- **Picker preview.** The widget picker shows a sky-coloured preview. The first version failed with "Couldn't
  add widget" because it used views that home screen layouts don't allow; that is fixed.

New files: `ui/widget/NowWidget.kt` and `NowWidgetUpdater.kt`, `res/xml/now_widget_info.xml`,
`res/layout/now_widget_preview.xml`, `res/drawable/widget_sky.xml` (plus a night version) and
`widget_poster_fade.xml`.

Shared logic:

- `onTheGo()` now decides what is "on the go" for both Home and the widget.
- `progressText()` gives the widget the same labels as the app.

## Tests and builds

- **Unit tests:** 157 pass, 0 fail. There are 9 new tests:
  - `ReleaseRulesTest` (5): the window, what is tracked, date releases, premieres versus new seasons versus new
    episodes, and when dates are fetched again.
  - `ReleaseCheckerTest` (4): nothing while alerts are off; a movie and a new season are reported once and the
    window moves on; finished movies and dropped shows are ignored; an unreachable show keeps the window open
    until the last try.
- **Other checks:** `ColorContrastTest` passes with the poster-palette pages. ktlint is clean. The debug and
  release (R8) builds succeed.

## Screenshots (`docs/screenshots/m7/`)

- `widget_light.png`, `widget_dark.png` (small and medium together), `widget_picker.png`
- `settings_release_alerts_light.png`, `settings_release_alerts_dark.png`
- `predictive_back_detail_light.png`, `predictive_back_detail_early_light.png`, `predictive_back_settings_dark.png`
- `launcher_icon.png`

## Assumptions

- **Finished shows stay tracked** so you hear when a new season starts. Dropped shows and finished movies and
  games do not.
- **A premiere** (season 1, episode 1) of a show you want reads as "out now". A new season reads as "season N
  has started".
- **The first check runs as soon as you turn alerts on** and looks back one week.
- **Widget posters** load through the app's image cache, so they usually come from disk. When they aren't
  cached, they are fetched from the same TMDB, IGDB and Open Library image hosts the app already uses.
- **Emulator permission.** To test, I granted the debug build notification permission on the emulator with
  `pm grant`, instead of tapping the system dialog.

## Your answers

- The weekly check stays.
- Books stay unchecked.
- Up to three widget items is right.
