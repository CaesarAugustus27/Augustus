# Augustus

<div align="center">

**A desktop catalogue of manga, novels, games and books, with a browser extension that feeds it**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose Multiplatform](https://img.shields.io/badge/Compose-Multiplatform-4285F4?logo=jetpackcompose&logoColor=white)](https://www.jetbrains.com/lp/compose-multiplatform/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-18+-4169E1?logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Octavius for PostgreSQL](https://img.shields.io/maven-central/v/io.github.octavius-framework/driver.svg?label=Octavius%20for%20PostgreSQL&color=orange)](https://github.com/Octavius-Framework/octavius-postgresql)
[![KDoc](https://img.shields.io/badge/KDoc-Documentation-blue)](https://caesaraugustus27.github.io/Augustus/)
</div>

---

## Overview

Augustus is a Kotlin Multiplatform desktop application that keeps a catalogue in a local PostgreSQL database. Each kind
of media is a feature module with its own tab, database schema, forms and reports:

| Module                | Contents                                                        |
|-----------------------|-----------------------------------------------------------------|
| `feature-asian-media` | Manga, manhwa, manhua and novels                                |
| `feature-games`       | Games, with series, categories, play time and ratings           |
| `feature-books`       | Books and authors                                               |
| `feature-sandbox`     | Every form control and report column, with no tables of its own |
| `feature-spotify`     | Copies of the Spotify trash and Liked Songs, with statistics    |

A [browser extension](#browser-extension) adds series from NovelUpdates and MangaUpdates, and repeats in the catalogue
what you do on NovelUpdates, SteamDB and in the Steam store. A [Spicetify extension](#spotify-extension) skips the songs
and artists you never want Spotify to play, and keeps a copy of them and of your Liked Songs.

The application is built on these parts:

| Part                                                                                 | What it does                                                      |
|--------------------------------------------------------------------------------------|-------------------------------------------------------------------|
| [Form Engine](form-engine/)                                                          | Forms from a schema of controls                                   |
| [Report Engine](report-engine/)                                                      | Tables with filters, sorting and saved layouts from a SQL query   |
| [Octavius for PostgreSQL](https://github.com/Octavius-Framework/octavius-postgresql) | External library: wire-protocol driver, SQL client and migrator   |
| [Octavius I18n](https://github.com/Octavius-Framework/octavius-i18n)                 | External Gradle plugin: typed translation objects from JSON files |

Also used: Compose Multiplatform with Material 3, HikariCP, Koin, Ktor and kotlinx-serialization.

## Getting started

You need:

- Windows, because the app replaces the window title bar through `user32.dll`
- JDK 25
- PostgreSQL 18 or newer, because the driver refuses older servers at login
- a database named `augustus`, with the `pg_trgm` extension available, because a migration creates it

```bash
./gradlew :desktop-app:run
```

The connection is configured in `%APPDATA%\Augustus\settings.json`. By default it uses
`jdbc:octavius://localhost:5432/augustus` and the user `postgres`.

Any failure while connecting or migrating opens the same window with connection settings and a retry button. The cause is
in the console and in `desktop-app/logs/octavius.log`, and for `Augustus.exe` in `%LOCALAPPDATA%\Augustus\logs`.

Other commands:

```bash
./gradlew :form-engine:core:desktopTest :form-engine:database:desktopTest # tests
./gradlew :desktop-app:createDistributable                                # Augustus.exe with its own Java
./gradlew dokkaGenerateHtml                                               # KDoc, into build/dokka/html
```

`createDistributable` writes `desktop-app/build/compose/binaries/main/app/Augustus/`. The folder runs from anywhere and needs
no installation. A rebuild replaces all of it, which is why the exe keeps its logs outside.

## Project layout

```
Augustus/
├── desktop-app/             # Entry point: settings, migrations, main window
│
├── form-engine/             # Forms
│   ├── core/                # Schema, state, controls, validation, actions
│   └── database/            # Forms backed by PostgreSQL: loading, plans, DatabaseControl
├── report-engine/           # Tables
├── ui-core/                 # Theme, dialogs, snackbars, shared components
├── navigation/              # Tabs and screen stacks
│
├── feature-asian-media/
├── feature-books/
├── feature-games/
├── feature-sandbox/
├── feature-spotify/         # Trash and Liked Songs copies, statistics, Spicetify extension (jsMain)
├── feature-contract/        # FeatureModule and ApiModule interfaces
│
├── api-server/              # Embedded Ktor server for the extension
├── shared-contract/         # Code shared by the application and the extension
└── browser-extension/
```

### Features

At startup `desktop-app` scans the classpath for `object`s under `org.octavius` that implement `FeatureModule`. Each one
supplies a tab, API routes, screens that can be opened from outside, and a database schema. `settings.gradle.kts`
includes every `feature-*` directory that has a `build.gradle.kts`, and `desktop-app` depends on all of them, so a new
feature is a new directory and nothing else changes.

### Database

SQL is written by hand with the Octavius client. Each feature with tables has its own schema, migration sequence and
history table. Migrations are SQL files in `src/desktopMain/resources/db/migration/<schema>/`, named
`V<yyyy.MM.dd.HH.mm>__<description>.sql`, and they run at startup: `public` first, then the feature schemas in feature
order.

### Translations

Each module has `i18n/{en,pl}.json` in its resources and a generated typed object: `BooksTr.Form.titlePl()` reads the key
`form.titlePl`. The active language is global and comes from the application settings.

## Browser extension

`browser-extension/` is a Manifest V3 Chrome extension written in Kotlin/JS. It reads pages on the sites below and talks to
the running application at `http://localhost:8080`. The application does all the writing to the database. The extension
sends nothing to the sites it reads. On SteamDB it also adds game descriptions from the Steam store.

| Site                       | What you do                           | What happens in Augustus                                  |
|----------------------------|---------------------------------------|-----------------------------------------------------------|
| NovelUpdates, MangaUpdates | Open the popup on a series page       | The series is checked, and can be added, linked or opened |
| NovelUpdates               | Move a series to another reading list | The status of the series changes                          |
| SteamDB                    | Click "Ignore" on a game              | The status of the game becomes Trash                      |
| Steam store                | Ignore a game as "not interested"     | The status of the game becomes Trash                      |

### Install

```bash
./gradlew :browser-extension:assembleBrowserExtension
```

Open `chrome://extensions`, turn on developer mode, choose "Load unpacked" and pick `browser-extension/build/extension/`.
After a rebuild, reload the extension on that page. The application has to be running for changes to reach the database.

### Popup

Clicking the extension's icon on a series page reads the titles, the publication type, the original language and the
site's id of the series. Titles in non-Latin scripts are dropped. The application looks for the series by that id, then by
trigram similarity of the titles, and the popup offers one of these:

| Found                 | Buttons                                |
|-----------------------|----------------------------------------|
| A series with this id | Open in Augustus                       |
| A similar title       | Link to that title, Add as a new title |
| Nothing               | Add to Augustus                        |

Adding and linking store the site's id, so the next check recognises the series, and open the title's form in the
application. Linking also appends the new titles and adds a publication of this type if the title has none. The popup
follows the browser's language.

### NovelUpdates reading lists

The service worker watches requests to `updatelist.php` with `act=move`, so a move counts wherever it was clicked: in the
series finder, on a series page or on a reading list. The content script describes the series from the page, and the
application decides:

1. The series id is known: the status changes.
2. Exactly one title has this name, it has no NovelUpdates id yet, and the match is on its main title or its language
   agrees: the id is linked and the status changes.
3. No title has this name: a new title is created with a publication and the id.
4. Anything else is ambiguous: nothing is saved, and the message lists the candidates.

Names are compared without regard to case. NovelUpdates has only novels, so only light, web and published novel
publications change status, and a title with only a manga gets a new publication.

A new publication takes its type from the page. A row in the series finder doesn't show it, so when a finder page loads,
the content script asks the finder twice more: with the page's own filters, narrowed to light novels or to published
novels and to the last release dates on the page. A row found there has that type, and the other rows are web novels.
When the type stays unknown (a reading list row, a finder row without releases, a failed request), the publication is
a web novel, and the message about it is yellow.

`novelUpdatesListStatuses` in `AsianMediaApi` maps list ids to statuses, and a list missing from it saves nothing. List ids
are separate for each NovelUpdates account.

### Steam ignores

On SteamDB this needs the [SteamDB extension](https://github.com/SteamDatabase/BrowserExtension), whose "Ignore" button
appears on game pages and in the tooltip over games on lists. The content script listens for that extension's reply and
acts on a successful ignore, with the name shown on the page. In the Steam store the service worker watches the ignore
request itself, and the name comes from the Steam store API. Only the reason "not interested" counts there: an ignore
for "played elsewhere" and undoing an ignore send nothing. The application then decides:

1. The appid is known: the status changes.
2. Exactly one game has this name: the appid is linked and the status changes. A game can have several appids.
3. Several games have this name: nothing is saved, and the message lists the candidates.
4. Exactly one game has this name once the edition is left out, and it is already in Trash: the appid is linked.
5. Anything else: a new game is created with the appid.

Names are compared by letters and digits alone, without regard to case, because Steam adds ™, ® and emoji. These are also
removed from the name of a new game. The status is always Trash, and the game's play time and ratings are deleted.

Leaving the edition out drops endings such as "Remastered", "Director's Cut" or "Game of the Year Edition" and reads
Roman numerals as digits, so "Baldur's Gate II: Enhanced Edition" matches "Baldur's Gate 2". A remake or a VR version
counts as a separate game. A game outside Trash is never matched this way, so ignoring its remaster keeps its play time
and ratings. The rule is the function `games.name_without_edition`.

Duplicates the rule misses are merged by hand: select them in the games report, click "Merge" and choose the game that
stays. The others are deleted. Their appids and categories are added to the game that stays. The series, play time,
ratings and characters move only where that game has none. A game in Trash or waiting to be played takes the status of a
duplicate that got further.

The game also gets categories from Steam. With each ignore the extension sends the game's content descriptors and five
strongest tags from the Steam store, and the Steam section of the category form says which descriptors and tags give
that category. Tags are compared by their Polish name, without regard to case. A category the game already has stays,
and descriptors and tags that no category lists are dropped. The message lists the categories added. When the Steam
store doesn't answer, an ignore on SteamDB goes out without categories.

### SteamDB descriptions

In tables of games on SteamDB, such as the sales, each game gets its short description and five strongest tags from the
Steam store under its name. The description is in Polish, or in English when the game has none in Polish, and the tags
are in Polish. The extension asks the Steam store API for up to 100 games at a time, without an API key and without the
application. The description sits next to the link with the name, so an ignore still reads the same name. A failed
download shows one red message per page.

### Messages and the queue

Each repeated change shows a message in the corner of the page: green for 3 seconds when it was saved, red for 10 seconds
when it was not.

When the application is not running, the change waits in `chrome.storage.local` and goes out with the next change or the
next start of the service worker. A change the application answers with an error status is reported once and not sent
again. A series or game the content script can't find on the page is reported and never sent.

### Parts

| Module           | Role                                                                                                              |
|------------------|-------------------------------------------------------------------------------------------------------------------|
| `popup`          | Compose UI of the popup and the HTTP client for the `check`, `add`, `link`, `open` routes                         |
| `content-script` | Runs on the sites: parses pages, listens to SteamDB, adds descriptions, shows messages                            |
| `background`     | Service worker: watches NovelUpdates and Steam store requests, holds the queue, sends changes, asks the Steam API |
| `chrome-api`     | `external` declarations for the Chrome APIs in use                                                                |

`feature-asian-media` and `feature-games` also have a `js` target: `commonMain` holds the DTOs shared with the application
and `jsMain` holds the page parsers, and in `feature-games` also the reader of the Steam store API. The routes are
defined in `AsianMediaApi` and `GamesApi`:

| Route                                          | Called by  | Effect                                       |
|------------------------------------------------|------------|----------------------------------------------|
| `POST /api/asian-media/check`                  | popup      | Looks for a series by id or similar title    |
| `POST /api/asian-media/add`                    | popup      | Adds a title and opens its form              |
| `POST /api/asian-media/link`                   | popup      | Links a series to a title and opens its form |
| `POST /api/asian-media/open`                   | popup      | Opens a title's form                         |
| `POST /api/asian-media/novelupdates/list-move` | background | Repeats a reading list move                  |
| `POST /api/games/steam/ignore`                 | background | Repeats an ignored game                      |

## Spotify extension

`augustus.js` is a Spicetify extension that skips the songs and artists you put in its trash and keeps copies of the
trash and of your Liked Songs in Augustus. It is written in Kotlin/JS, in `feature-spotify/src/jsMain`, and shares the
API's data classes with the application. The trash's idea, storage keys and storage format come from Spicetify's
[Trashbin](https://github.com/spicetify/cli/blob/main/Extensions/trashbin.js), so a trash that Trashbin left behind
keeps working.

```bash
./gradlew :feature-spotify:installSpicetifyExtension
```

builds it, copies it to `%APPDATA%\spicetify\Extensions` and runs `spicetify apply`, which restarts Spotify. The
extension has to be enabled once with `spicetify config extensions augustus.js`.

The extension's labels and messages are in Spotify's language when it is Polish, and in English otherwise. "Put in the
trash" is in the context menu of songs and artists, in a button next to the heart in every tracklist row, and in the
player bar for the song that is playing.
A song in the trash, or by an artist in the trash, is skipped when it starts and when it goes to the trash while
playing. Going back to it with the previous button plays it. A run of such songs is skipped in one jump, not one song
at a time. When only songs from the trash are left until the end of the playlist or album, playback pauses; with
repeat on, it pauses only when the whole playlist is in the trash. The settings, under "Trash" in the profile menu,
turn the player bar button on and off and show the size of the trash.

The trash itself stays in Spotify's local storage, as bare URIs, because the extension has to skip a song at once, with
or without the application. The copy in Augustus works like this:

- After every change, and 5 seconds after Spotify starts, the extension sends the whole trash. The application only adds
  to its copy, so losing the local storage, for example by reinstalling Spotify, leaves the copy as it was.
- Only "Take out of the trash" deletes from the copy. A removal made while the application is down
  waits in local storage and goes out before the next sync.
- For entries the copy has no description of, the extension asks Spotify, with the same GraphQL queries the client
  uses, and sends the title, album and artists of each song and the name of each artist.
- "Restore from Augustus" in the settings adds back everything the copy has and local storage lacks.

The extension also copies Liked Songs. They live on Spotify's servers, so this copy is a mirror: 5 seconds after Spotify
starts and after every change, made on any device, the extension sends the whole list with the date each song was
liked and its title, album and artists. The application adds the new songs and deletes the ones you unliked. Local
files are left out.

The Spotify tab in the application only shows the copies: their sizes, Liked Songs by the year they were liked, the trash
by week, the albums with the most songs in the trash, and a report of artists with their liked and trashed songs.

| Route                              | Effect                                                       |
|------------------------------------|--------------------------------------------------------------|
| `GET /api/spotify/trash`           | URIs of everything in the trash                              |
| `POST /api/spotify/trash/sync`     | Adds missing entries, returns the URIs without a description |
| `POST /api/spotify/trash/describe` | Saves titles, albums and artists                             |
| `POST /api/spotify/trash/remove`   | Removes entries taken out of the trash                       |
| `POST /api/spotify/liked/sync`     | Mirrors Liked Songs                                          |
