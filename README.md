# Hypixel Atlas

A client-side Minecraft Forge 1.8.9 Hypixel stats lookup mod with OneConfig settings.

## Features

- `/hstats` opens the lookup window.
- `/hstats <player>` prints general profile stats in chat.
- `/hstats <player> bedwars|bw|skywars|sw|duels` prints the selected game stats in chat.
- Tab completion suggests online tablist players and saved history/favorites, then suggests game modes after a player name.
- The lookup screen shows current tablist players as quick-access buttons; profiles are only looked up when you click a name.
- OneConfig includes an **OPEN ATLAS** button and a configurable **Open Atlas GUI**
  keybind, unbound by default.
- OneConfig also lets you bind a blank-by-default target lookup key, choose left or right click, and optionally look up the player you are aiming at with a key press.
- Separate General, BedWars, SkyWars, Duels, and More Modes tabs with compact, clickable stats.
- BedWars, SkyWars, and Duels use compact performance tables that hide unplayed modes by default.
- More Modes is marked **BETA** and provides a selectable grid, compact summary stats, and inferred mode/class tables when the API returns repeated metrics; remaining submode stats stay in compact groups.
- Hypixel profile details, network level progress, key game stats, and calculated ratios.
- Mode commands print quick performance summaries instead of long raw stat dumps; the general lookup includes clickable mode suggestions.
- Local lookup history and favorites; selecting a saved player reuses cached profile stats.
- A **REFRESH** button bypasses the profile cache and fetches current stats from Hypixel.
- Click any displayed stat row to put a formatted stat line into the chat input. It is not sent until you press Enter.
- OneConfig settings for the Hypixel API key, history size, and copied-line format.
- Network calls run asynchronously; the Minecraft client remains responsive.

## Inspecting a complete player response

Open [tools/hypixel-player-response.html](tools/hypixel-player-response.html) in a browser to request and inspect the complete Hypixel player JSON response. Enter a Hypixel API key and a Minecraft username, or provide a UUID directly. The key is sent only to Hypixel in an `API-Key` header and is not saved by the page. Username-only lookups send the public username to api.minetools.eu to resolve its UUID; providing the UUID skips that service. The response can be copied or downloaded as JSON. Do not share your API key.

## Setup

1. Install Minecraft Forge 1.8.9 and OneConfig.
2. In the Hypixel developer dashboard, create a "Development key." These expire every 3 days.
3. Open OneConfig, find **Hypixel Atlas**, and enter the key in **Hypixel API key**. The key is stored locally in OneConfig's config file; do not share that file.
4. Run `/hstats` in-game, enter a player name, and choose **LOOK UP**.

History, favorites, and up to 50 cached player profiles are stored locally in `config/hypixelatlas-data.json`. The cache contains public profile stats, not your API key.

## Build

Use Java 8 (the included wrapper downloads Gradle 2.14.1, required by the ForgeGradle 2.1 toolchain):

```text
gradlew.bat setupDecompWorkspace
gradlew.bat build
```

The mod jar is created in `build/libs/`.
