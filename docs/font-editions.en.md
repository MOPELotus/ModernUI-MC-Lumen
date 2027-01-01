[CN](font-editions.md) | [EN](font-editions.en.md)

# Standard and MiSans editions

Download both editions from the [3.13.0.19 release](https://github.com/MOPELotus/ModernUI-MC-Lumen/releases/tag/v3.13.0.19). [CurseForge](https://www.curseforge.com/minecraft/mc-mods/modernui-lumen) carries the standard edition only.

Both editions share the Minecraft adaptations and fixes. Each maintained build target produces standard and MiSans artifacts for Fabric / NeoForge; exact compatibility is defined by the selected branch's metadata.

Minecraft 26.4 and 26.4.1 share the file marked `26.4.1`. Check the [installation table](../README.md#installation) for your game version and loader before choosing a font edition.

| Edition | JAR suffix | In-game name |
| --- | --- | --- |
| Standard | `-universal.jar` | ModernUI Lumen |
| MiSans | `-universal-misans.jar` | ModernUI Lumen (MiSans) |

Full filename: `ModernUI-Lumen-{Loader}-{Minecraft}-{LumenVersion}-universal[-misans].jar`. Both use mod ID `modernui`. Install one at a time and replace the JAR when switching.

Starting with Lumen 3.13.0.11, both editions display color emoji in native TextView and Canvas text.

## Fonts and configuration

Standard uses configurable default fonts with preferred-font selection, fallback and registration lists. MiSans uses a fixed MiSans family set, nine weight presets and a missing-font setup flow. After the user reads the license and chooses to download, it retrieves and verifies four official Xiaomi packages containing 28 font files. It supports retry and restart prompts and can reuse existing fonts.

The editions use separate client settings: `config/ModernUI/client-standard.toml` and `config/ModernUI/client-misans.toml`.

`text.toml`, `common.toml` and bootstrap configuration are shared. Downloaded fonts live in `config/ModernUI/fonts`.

## MiSans presets

MiSans offers nine presets from **100 to 900**, with **400 (Regular)** as the default. The main, Latin and TC families switch together; L3 remains Regular. Preset 600 is Demibold and 700 is Semibold. These are selection presets rather than the font files' original OS/2 weight values.

## Building

Use JDK 25 on `master` and the appropriate toolchain on other branches. Omitting the property builds standard; runtime configuration cannot change the artifact's edition.

```sh
./gradlew clean build -Pfont_variant=standard
# Collect the previous artifacts before cleaning.
./gradlew clean build -Pfont_variant=misans
```

The unified GitHub workflow collects all 36 JARs in `github-release-complete-36`. Normal branch pushes do not publish a Release.
