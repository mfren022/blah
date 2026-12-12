# Trophy Tracker

An Android app for checking your PlayStation trophy progress at a glance. It shows the game you're playing right now, with the trophies you're closest to, and gives you a set of charts about your account.

<p>
  <img src="docs/home_dark.png" width="200" alt="Home: trophy level, the game being played now and its next trophies">
  <img src="docs/game_dark.png" width="200" alt="Game detail: progress, play time and a running total of trophies">
  <img src="docs/stats_dark.png" width="200" alt="Statistics: library tiles, trophies by grade and completion spread">
  <img src="docs/stats_activity_dark.png" width="200" alt="Activity: trophies per month and running total">
</p>
<p>
  <img src="docs/games_dark.png" width="200" alt="Games list with search, sort and filters">
  <img src="docs/home_light.png" width="200" alt="Home screen in the light theme">
</p>

*Screenshots use the built-in demo account. All games in them are made up.*

## What it does

**Home**
- Trophy level, tier and progress to the next level.
- Platinum, gold, silver and bronze counts, total trophies and points.
- **Now playing**, picked in this order:
  1. a game you pinned;
  2. what PSN says you're playing right now;
  3. your last-played game;
  4. the game of your latest trophy.
- For that game: progress ring, grade counts, play time, trophies earned today, and how rare its platinum is.
- **Up next**: trophies you've already started come first (with a progress bar for tracked ones like "collect 10 shards"), then the ones the most players have.
- Latest trophies, recently played games, and pull to refresh.

**Games**
- Search the whole library. Sorting and filters sit in a collapsible panel behind the filter button; a badge shows how many filters are on.
- Sort by recent, progress, A–Z or closest to 100%.
- Filter by in progress, completed or platinum earned, and by platform (PS5, PS4, PS3, Vita).

**Game page**
- Progress, play time, first and latest trophy, and days with trophies.
- Running-total chart and progress for the base game and each add-on.
- Up next, and your rarest trophies.
- The full trophy list, filterable and sortable.
- Tap a trophy for details and a "find a guide" web search.
- Hidden trophies stay concealed unless you choose to reveal them.
- Pin a game so it stays as "now playing".

**Statistics**
- **Library**:
  - trophy and platinum totals, average completion, play time and streaks;
  - trophies by grade and completion spread;
  - platforms and most-played games;
  - a **Most common** / **Rarest** card: the unearned trophies the most players have, and the earned trophies the fewest players have;
  - your platinum collection.
- **Activity**, scoped to the last 30 days, 12 months or all time:
  - trophies per day, month or year, and a running total;
  - grade mix and a calendar heatmap;
  - a day-of-week × hour punch card;
  - a rarity breakdown.
- Tap or drag on any chart for exact values. Every chart has a table view.
- Colours were checked for colour-blind separation and contrast in both themes.

**Trophy lists**

Every list of trophies uses the same row:
- on the left, the grade icon; unearned trophies show it in grey at 60% opacity;
- in the middle, the trophy's name and description (or its game), plus a progress bar for tracked trophies;
- on the right, the share of players who have it.

The grade icons build on each other: bronze is a plain cup, silver adds handles, gold adds a star and plaque, and platinum adds a laurel wreath. Each grade is also drawn a step larger than the one below it.

**Also**
- A home-screen widget showing level, grade counts and the current game, with a refresh button.
- Optional background refresh every 3 hours. It also updates the widget.
- System, light or dark theme.
- A demo mode, so you can look around without signing in.

## Install

1. Get `TrophyTracker-<version>.apk`: open the latest *Trophy Tracker* run under **Actions** and download the `TrophyTracker-apk` artifact. A pushed `trophy-tracker-v*` tag also attaches the APK to a GitHub release. You can also build it yourself, as described below.
2. On your phone, allow installs from the app you'll open it with: browser or Files → *Install unknown apps*.
3. Open the APK and install it. Android 8.0 (API 26) or newer is required.

The APK is signed with a sideload key that's checked into this repo (`app/signing/sideload.keystore`). That's fine for personal installs, but don't publish builds signed with it.

## Signing in

Trophy Tracker reads your account through the same **unofficial** PSN web API the PlayStation App uses. There are two ways to sign in:

- **Sign in with PlayStation**: Sony's own sign-in page opens inside the app. When it finishes, the app exchanges the result for tokens.
- **NPSSO token**: use this if the in-app page won't let you through (captcha or 2-step loops, for example).
  1. Sign in at playstation.com in your phone's browser.
  2. In the same browser, open `https://ca.account.sony.com/api/v1/ssocookie`.
  3. Copy the 64-character `npsso` value and paste it into the app.

Tokens are encrypted with an Android Keystore key and only ever sent to Sony. Signing out deletes them and the cached data.

**Privacy:** your PSN privacy settings matter. If your trophies are hidden from everyone, the API may return nothing.

## How syncing works

1. The first sync downloads your trophy summary, profile, game list and the per-game trophy history needed for the activity charts.
2. After that, only games whose trophy data changed are fetched again.
3. If PSN rate-limits the app, the sync stops early and keeps what it already has.
4. Trophy names, descriptions and icons for a game are loaded when you open it, then cached.

Trophy points use the usual 15 / 30 / 90 / 300 values for bronze / silver / gold / platinum.

## Build

Requirements: JDK 17 and the Android SDK (platform 35). Then run:

```sh
cd TrophyTracker
./gradlew :app:testDebugUnitTest     # unit + screenshot tests
./gradlew :app:assembleRelease       # app/build/outputs/apk/release/app-release.apk
./gradlew :app:recordRoborazziDebug  # re-record app/screenshots/*.png
```

The grade icons are generated by `tools/grade_icons.py`, which writes both the Compose version (`GradeIcon.kt`) and the widget's vector drawables. Change the shapes there and re-run it rather than editing either output by hand.

The tests cover:
- PSN auth and API parsing, run against a mock server with PSN-shaped responses;
- the sync logic and the "now playing" choice;
- the statistics engine;
- Robolectric screenshots of each screen in demo mode.

## Disclaimer

Not affiliated with or endorsed by Sony Interactive Entertainment. "PlayStation" and "PSN" are trademarks of their owners. The API used here is undocumented and could change or be blocked at any time.
