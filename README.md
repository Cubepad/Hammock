# Hammock

Keep track of the movies, TV shows, games and books you want to get to in your downtime.

![Three phones showing Hammock: a movie's page, the home screen, and the games shelf](docs/images/hammock-hero.png)

Save something when you hear about it, pick up where you left off, and look back on what you finished. Hammock is an Android app that keeps your library on your phone, with no account to create.

## What you can do

**Keep track**

- **Pick up where you left off.** Home shows what you're in the middle of, with one tap to log the next episode, pages read or hours played.
- **Decide what's next.** Tonight picks something from your library that fits the time you have.
- **Keep everything on its shelf.** Movies, TV, games and books are each split into what you're on now, what's up next and what you've finished.
- **Add your own details.** Rate anything, write a note, and tick off TV episodes season by season.
- **Know when a show is back.** One you finished returns to Home when its new season starts.
- **Sort what's waiting** by shortest, newest or longest waiting.
- **Make lists** that mix movies, shows, games and books.
- **Use the widget** to log progress from your home screen without opening the app.

**Find something new**

- **Share to Hammock.** See a trailer or an article in another app, tap Share, and Hammock looks for the title. It reads only what was shared and never opens the link.
- See what's popular this week.
- Get similar titles at the end of movie, show and game pages, and save them with one tap.
- Tap a studio or network to see what else they've made.
- Check TMDB scores on movies and shows.

**Look ahead, and back**

- **Coming up** is a calendar of titles you want that aren't out yet and new episodes of shows you follow.
- **Release alerts** send you a weekly notification about new releases and episodes. They're off until you turn them on.
- **History** shows what you finished each year, with stats like pages read, episodes watched and your best weekly streak.
- **Year in review** turns your year into a few pages to swipe through, ending with a card you can share.

![Three phones showing Hammock: the release calendar, the start of the year in review with posters in a hammock, and the History stats](docs/images/hammock-features.png)

**Make it yours**

- Choose light or dark, or follow your phone's setting.
- Movie, show, game and book pages take their colours from the poster.

![Three phones showing Hammock in the dark theme: a show's page, the home screen, and the games shelf](docs/images/hammock-dark.png)

## Your data

- **Your library stays on your phone.** Hammock has no account and no server of its own. If Android backup is turned on, your phone may also save a copy to your Google account.
- **It goes online to look things up.** Searches, details and pictures come from TMDB, IGDB and Open Library. Your ratings and notes aren't sent to them.
- **You can keep your own copy.** Export your library, and any colour themes you made, to a file in Settings, and import it again later or on another phone. Importing replaces your whole library at the time, and can't be undone.

## Installing

Hammock needs Android 13 or later. There's no ready-made download yet, so for now you install it from the source code with your own free API keys. These let the app search for titles.

### 1. Get the project

Install [Android Studio](https://developer.android.com/studio), choose **Clone Repository** and enter `https://github.com/Cubepad/Hammock.git`.

### 2. Get your keys

| For | Where to get it |
| --- | --- |
| Movies and TV | Create a free [TMDB](https://www.themoviedb.org/) account, then go to [Settings > API](https://www.themoviedb.org/settings/api) and request a key. Copy the **API Read Access Token** (the long one), not the short API key. |
| Games | Register an application in the [Twitch developer console](https://dev.twitch.tv/console/apps), with `http://localhost` as the OAuth redirect URL and "Confidential" as the client type. Copy the Client ID and create a Client Secret. |
| Books | No key needed. |

You can skip a key if you don't need it. Search for that type just won't work until you add one.

### 3. Add your keys

Open the file called `local.properties` in the project's main folder. Android Studio creates it for you. Add these lines with your own values:

```properties
tmdb.readAccessToken=YOUR_TMDB_READ_ACCESS_TOKEN
igdb.clientId=YOUR_TWITCH_CLIENT_ID
igdb.clientSecret=YOUR_TWITCH_CLIENT_SECRET
```

Open Library also asks apps for a contact email. To include yours with book searches, add `openLibrary.contactEmail=you@example.com`. It's optional.

### 4. Run it

Connect your phone with USB debugging turned on, then press **Run**.

## Where the information comes from

| Media | Source |
| --- | --- |
| Movies and TV | [TMDB](https://www.themoviedb.org/) |
| Games | [IGDB](https://www.igdb.com/) |
| Books | [Open Library](https://openlibrary.org/) |

This product uses the TMDB API but is not endorsed or certified by TMDB.

## For developers

Hammock is built with Kotlin, Jetpack Compose, Material 3 Expressive, Hilt, Room, DataStore, Retrofit with kotlinx.serialization, Coil 3, WorkManager and Glance. It needs the `android-37.1` SDK platform.

Install it on a connected device from the command line:

```
./gradlew :app:installDebug
```

Run lint and the unit tests:

```
./gradlew :app:ktlintCheck :app:testDebugUnitTest
```

`./gradlew :app:ktlintFormat` fixes most style problems automatically.

The code is in `app/src/main/java/app/hammock/`:

```
data/        Database, preferences, the three API clients, repositories, release alerts
di/          Hilt modules
domain/      Models and rules (progress, release countdowns, Tonight)
ui/          Compose screens, one package per screen, shared components, theme
ui/widget/   Home screen widget
```

## Credits and licence

- The posters and covers in the pictures above belong to their owners and come from TMDB, IGDB and Open Library. The library shown is a sample.
- Hammock uses the fonts [Figtree](https://fonts.google.com/specimen/Figtree) and [DM Sans](https://fonts.google.com/specimen/DM+Sans), both under the SIL Open Font License 1.1. The app lists every library and font licence under Settings > Open-source licences.
- Hammock doesn't have an open-source licence. All rights are reserved.
