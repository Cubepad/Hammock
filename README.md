# Hammock

Keep track of the movies, TV shows, games and books you want to get to in your downtime.

![Three phones showing Hammock: a movie's page, the home screen, and the games shelf](docs/images/hammock-hero.png)

Hammock is a native Android app built with Kotlin, Jetpack Compose and Material 3 Expressive. It runs entirely on your phone: there's no server, no account and no sync. Your library lives in a local database, and the app talks directly to three public data sources to find titles.

## What it does

**Keep track**

- **Home** shows what you're in the middle of, with one tap to log the next episode, pages read or hours played. It also has **Tonight**, which picks something that fits the time you have, your lists, and what's popular this week.
- **Shelves** for movies, TV, games and books, each split into what you're on now, what's up next and what you've finished. Titles you want that aren't out yet show a countdown ("Out in 3 days", "Out Mar 11").
- **Item pages** show the poster, details, status, progress (episodes, pages or hours), a rating and a note. TV shows have a full episode list, by season.
- **Lists** are your own collections, across all four media types.
- **The Now widget** puts what you're in the middle of on your home screen, with a button to log the next episode, pages or progress without opening the app.

**Find something new**

- **More like this** suggests similar titles at the end of movie, show and game pages, with one tap to save.
- **Studio pages**: tap the studio or network on a movie or show to see everything else they've made.
- **TMDB scores** on movies and shows.

**Look ahead, and back**

- **Coming up** is a release calendar. It shows titles you want that aren't out yet and new episodes of shows you follow, with posters on their release days.
- **Release alerts** (optional, off by default) send a weekly notification for followed movies and games that come out, and for shows that get new episodes.
- **History** lists what you finished, a year at a time, with that year's stats: pages read, episodes, average rating, your best weekly streak, a month-by-month chart and highlights.
- **Year in review** turns your year into a few pages to swipe through, ending with a card you can share.

![Three phones showing Hammock: the release calendar, the start of the year in review with posters in a hammock, and the History stats](docs/images/hammock-features.png)

**Make it yours**

- Light and dark themes, or follow the system. Movie, show, game and book pages take their colours from the poster.
- **Export and import** keep a backup of your library as a file.

![Three phones showing Hammock in the dark theme: a show's page, the home screen, and the games shelf](docs/images/hammock-dark.png)

## Data sources

| Media | Source |
| --- | --- |
| Movies and TV | [TMDB](https://www.themoviedb.org/) |
| Games | [IGDB](https://www.igdb.com/) (through a Twitch developer app) |
| Books | [Open Library](https://openlibrary.org/) |

This product uses the TMDB API but is not endorsed or certified by TMDB.

Hammock stores IDs and image paths, never the images or full URLs. Your data is sent nowhere except these three APIs.

## Getting started

### Requirements

- Android Studio with the Android SDK, including platform `android-37.1` (Compose 1.13 needs compile SDK 37.1).
- Gradle runs on the JDK toolchain set in `gradle/gradle-daemon-jvm.properties`. Android Studio's bundled JBR works.
- A device or emulator running Android 13 (API 33) or later.

### API keys

At build time, keys are read from `local.properties` into `BuildConfig`. That file is git-ignored, so start from the template:

```powershell
Copy-Item local.properties.example local.properties
```

| Key | Where to get it |
| --- | --- |
| `tmdb.readAccessToken` | Create a free TMDB account, then go to Settings > API and request a key. Copy the **API Read Access Token** (the long v4 token), not the short v3 key. |
| `igdb.clientId`, `igdb.clientSecret` | At <https://dev.twitch.tv/console/apps>, register an application (OAuth redirect `http://localhost`, client type "Confidential"). Copy the Client ID and generate a Client Secret. |
| `openLibrary.contactEmail` | Optional. Open Library asks for a contact address in the User-Agent. |

> Anything compiled into an APK can be extracted from it. That's fine for a personal build, but don't publish an APK built with your own keys.

### Build and run

```powershell
.\gradlew :app:installDebug
```

### Checks

Lint and unit tests:

```powershell
.\gradlew :app:ktlintCheck :app:testDebugUnitTest
```

`.\gradlew :app:ktlintFormat` fixes most style problems automatically.

## Project layout

```
app/src/main/java/app/hammock/
  data/        Room database, DataStore, the three API clients, repositories, release alerts
  di/          Hilt modules
  domain/      Models and pure rules (progress, release countdowns, Tonight)
  ui/          Compose screens, one package per screen, shared components, theme
  ui/widget/   Glance home screen widget
docs/
  images/      The pictures in this README
  milestones/  Build reports for each milestone and polish round
  screenshots/ Screenshots from each milestone
```

## Tech

Kotlin, Jetpack Compose, Material 3 Expressive, Hilt, Room, DataStore, Retrofit with kotlinx.serialization, Coil 3, WorkManager and Glance.

## Credits

- The posters and covers in the pictures above belong to their owners and come from TMDB, IGDB and Open Library. The library shown is a sample.
- Fonts: [Figtree](https://fonts.google.com/specimen/Figtree) and [DM Sans](https://fonts.google.com/specimen/DM+Sans), both under the SIL Open Font License 1.1.
- Every library and font licence is in `app/src/main/res/raw`, and the app shows them under Settings > Open-source licences.

## Licence

Not chosen yet. Until a licence is added, all rights are reserved.
