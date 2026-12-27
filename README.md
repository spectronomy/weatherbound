<p align="center">
  <img src="docs/banner.png" alt="Weatherbound. When it snows on you, it snows on your GUI too." width="100%">
</p>

Weatherbound is a client-side Fabric mod for every Minecraft release from 1.21.1 to 26.4.1. While snow falls on the player, it also falls on every open screen and piles up on windows and buttons. This page is for people who want to build it, read the code or make something that works with it.

There are no releases yet, so for now you build it yourself.

## Build it

You need JDK 25, also for the older versions. Everything else is downloaded by Gradle.

```sh
git clone https://github.com/spectronomy/weatherbound.git
cd weatherbound
./gradlew :26.4.1:build
```

The mod ends up in `build/libs`. To try it right away, start the game with `./gradlew :26.4.1:runClient`, stand in a snowy biome, run `/weather rain` and open your inventory.

Put another version in place of `26.4.1` to build that one, or run `./gradlew build` for all of them. That takes a while the first time.

| Build | Runs on Minecraft |
|---|---|
| `26.4.1` | 26.4 and its updates |
| `26.3` | 26.3 |
| `26.2` | 26.2 |
| `26.1.2` | 26.1 to 26.1.2 |
| `1.21.11` | 1.21.11 |
| `1.21.10` | 1.21.9 and 1.21.10 |
| `1.21.8` | 1.21.6 to 1.21.8 |
| `1.21.5` | 1.21.5 |
| `1.21.4` | 1.21.4 |
| `1.21.3` | 1.21.2 and 1.21.3 |
| `1.21.1` | 1.21.1 |

Players need Fabric Loader 0.20.1 or newer, Fabric API and [YACL](https://modrinth.com/mod/yacl), which draws the settings screen. [Mod Menu](https://modrinth.com/mod/modmenu) opens that screen. The mod also starts without these two, and then the settings are in `config/weatherbound.json`. 1.21.2 needs YACL 3.6.6 and 1.21.9 needs YACL 3.8.0, because newer ones want a Fabric API that these two never got.

## One source for all versions

The code in `src` is written for 26.4.1. [Stonecutter](https://stonecutter.kikugie.dev) turns it into the other versions while building:

- **Different code** sits right where it is needed, between comments like `//? if >=1.21.6 {` and `//?}`.
- **Names that only changed** are listed once in `build.gradle`.
- **Versions of the libraries** are in `versions/<version>/gradle.properties`.

To work on another version, run `./gradlew "Set active project to 1.21.1"`. It rewrites `src` for that version, so your editor understands it. Before you commit, go back with `./gradlew "Reset active project"`.

## How it works

<p align="center">
  <img src="docs/how-it-works.png" alt="Three steps: snow and icicles behind, the vanilla screen, and settled snow in front" width="100%">
</p>

1. **Snow goes behind the window.** `Snowfall.extractBehind` runs once the screen has drawn its background. It draws the falling snow and the icicles, so slots and text stay readable.
2. **The screen draws itself.** The mod doesn't replace or move anything in it. Mixins only note which buttons were really drawn, because other mods can hide them.
3. **Settled snow goes on top.** `Snowfall.extractInFront` finds the windows and buttons and draws a drift on each. The item on the pointer and the tooltips come after that.

How hard it snows is decided in `Weatherbound.tick`, from the weather at the player's eyes. If drawing ever fails, `Snowfall.attempt` logs the error and turns the snow off until the next start, so the game doesn't crash.

### How a drift grows

<p align="center">
  <img src="docs/drift.png" alt="Three steps: a flake lands, its grains roll downhill, and the drift is drawn in strips" width="100%">
</p>

A `SnowPile` keeps one height for every GUI pixel along the top of a window. A flake that lands brings a few grains, each half a pixel high, and every grain rolls downhill until it finds its place. Sweeping, melting and sliding only lower those heights. When a screen closes, `SnowScene` remembers them, so the spot you swept is still bare when you come back.

## Where things are

Everything is in [`src/main/java/com/weatherbound`](src/main/java/com/weatherbound).

| Files | What they do |
|---|---|
| `Weatherbound` | Start, the config file, and how hard it snows right now |
| `Snowfall`, `mixin/` | What happens on an open screen, and the hooks in the game |
| `SnowScene` | One stretch of weather: falling layers, drifts, snowballs, sounds |
| `SnowPile`, `Icicle`, `SnowFox`, `LooseBit` | The snow on one window and everything that lives on it or falls off |
| `SnowPixels`, `ThinnedSnow` | Drawing thousands of pixels as one element, and thinning out the snow texture |
| `Drawing` | The few drawing calls that differ between Minecraft versions |
| `SnowyTooltip`, `Snowball` | Snow on tooltips, and snowballs thrown at the screen |
| `SnowConfig`, `Preset`, `SettingsScreen`, `Preview` | `config/weatherbound.json`, its screen, and the live preview |

## Making your mod work with it

Most screens need nothing:

- **Containers** that extend `AbstractContainerScreen` get a drift along the top of their window.
- **Buttons and sliders** get one if they are vanilla widgets at least 20 pixels high.
- **Other screens** get falling snow behind them if they draw one of the vanilla backgrounds.

To keep snow off a screen, add a part of its class name to `hiddenOn` in `config/weatherbound.json`:

```json
"hiddenOn": ["com.example.MyScreen"]
```

There is no Java API yet. If your mod needs one, open an issue and describe what you want to do.

## Resource packs and translations

The mod has no textures of its own apart from its icon. It uses what the game or a resource pack has:

| From the game | Used for |
|---|---|
| `textures/environment/snow.png` | Falling snow |
| `textures/block/snow.png` | Drifts, loose snow and icicles |
| `block.snow.step`, `block.glass.break` | Sweeping snow, breaking icicles |

The texts are in [`assets/weatherbound/lang`](src/main/resources/assets/weatherbound/lang), in 12 languages. Corrections from native speakers are very welcome.

## Tests

The tests start a real game, make it snow, use screens with mouse and keyboard, and take screenshots along the way:

```sh
./gradlew :26.4.1:runClientGameTest
```

They run on 1.21.4 and newer, because older versions have no Fabric client tests. Set `WEATHER_PART` to run a single part: `first` (screens, sweeping, icicles, fox), `second` (buttons, furnace, blizzard, settings), `languages` or `preview`.

## Bugs and pull requests

For a bug, [open an issue](https://github.com/spectronomy/weatherbound/issues) with your Minecraft and Weatherbound versions, your other mods, and `latest.log` or a screenshot.

Pull requests are welcome. For anything bigger than a fix, open an issue first so we can agree on the idea. Run the tests before you send it, and add one if you change how the snow behaves.

## Credits

Weatherbound is Fosya's idea, and Fosya is its lead developer. It's made at [Spectral Devs](https://modrinth.com/organization/spectral-devs).

## License

[Fosya Light Mod License (FLML) 1.0](LICENSE). The source is public, but the license is not an open-source one. In short:

- **Yes:** play, record, use it in free modpacks, make addons, translations and resource packs, change it for yourself.
- **Ask first:** selling it, uploading it elsewhere, or publishing copies, ports and changed versions.

Minecraft and its textures belong to Mojang and Microsoft. Weatherbound is not an official Minecraft product and is not approved by or associated with Mojang or Microsoft.
