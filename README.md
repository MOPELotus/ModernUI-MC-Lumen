[EN](README.md) | [CN](README.zh-CN.md)

# ModernUI Lumen

ModernUI Lumen is a fork of [Modern UI for Minecraft](https://github.com/BloCamLimb/ModernUI-MC), maintained by **MOPELotus**. The original mod is by **BloCamLimb**.

Modern UI brings its interface framework to Minecraft and provides text layout and rendering for vanilla screens. You can choose fonts, change screen backgrounds and tooltips, and use its APIs to build interfaces for other mods.

Lumen maintains the Minecraft versions listed below, with fixes for scrolling-lyric text jitter, tooltips, input, and rendering backends. The latest release is **3.13.0.15 for Minecraft 26.4–26.4.1**. Other maintained Minecraft versions remain on **3.13.0.14**.

[26.4.x downloads](https://github.com/MOPELotus/ModernUI-MC-Lumen/releases/tag/v3.13.0.15) · [Other versions](https://github.com/MOPELotus/ModernUI-MC-Lumen/releases/tag/v3.13.0.14) · [Changelog](changelogs.en.md) · [Issues](https://github.com/MOPELotus/ModernUI-MC-Lumen/issues)

The `master` branch supports Minecraft 26.4 and 26.4.1. Minecraft 26.3 is maintained on the separate `26.3` branch.

## Features

Most features come from upstream. Press **Ctrl+K** to open the action center, then open **Preferences**:

- Choose **Current Font** and edit the **Fallback Font Family List** and **Font Registration List**. TrueType and OpenType fonts are supported.
- **Modern Text Engine** provides Unicode text layout, **Anti-aliasing**, and **Color Emoji**. **Emoji Shortcodes** are also available in chat.
- Adjust **Blur Effect**, **Background Fade-in Duration**, and **Background Opacity**.
- Change tooltip **Border Style**, **Rounded Corners**, **Center Title**, and **Adaptive Colors**.
- Enable **Smooth Scrolling**, **Inventory Pause**, and **Ding**, or adjust **Window Mode** and the frame rate and volume when the window is inactive.

Upstream's text-field undo/redo, local music playback, and spectrum display are also included.

## Installation

Put the JAR for your Minecraft version and loader in the client `mods` folder. Both Fabric and NeoForge are supported.

Use the version ranges in the table below when choosing a file. The `1.21.8` JAR supports 1.21.6–1.21.8, and the `26.1.2` JAR supports 26.1–26.1.2.

The 3.13.0.15 JARs support both 26.4 and 26.4.1. Fabric can also use the older 3.13.0.14 JAR on 26.4.1; NeoForge requires the 3.13.0.15 compatibility update.

- **Fabric** requires Fabric API.
- Configuration is built in. **Forge Config API Port is not required.** ModernUI Core is bundled too.
- Install this instead of upstream Modern UI, as both use the `modernui` mod ID. Replace the JAR when switching.

GitHub releases include both editions; only the standard edition is submitted to CurseForge. See [font editions](docs/font-editions.en.md) for the differences between the standard and MiSans editions.

## Supported versions

| Minecraft | Branch | Loaders | Java | Status |
| --- | --- | --- | --- | --- |
| 1.21–1.21.1 | `1.21.1` | Fabric / NeoForge | 21+ | Maintained |
| 1.21.6–1.21.8 | `1.21.8` | Fabric / NeoForge | 21+ | Maintained |
| 1.21.9 | `1.21.9` | Fabric / NeoForge | 21+ | Maintained |
| 1.21.10 | `1.21.10` | Fabric / NeoForge | 21+ | Maintained |
| 1.21.11 | `1.21.11` | Fabric / NeoForge | 21+ | Maintained |
| 26.1–26.1.2 | `26.1` | Fabric / NeoForge | 25+ | Maintained |
| 26.2 | `26.2` | Fabric / NeoForge | 25+ | Maintained |
| 26.3 | `26.3` | Fabric / NeoForge | 25+ | Maintained |
| 26.4–26.4.1 | `master` | Fabric / NeoForge | 25+ | Maintained |

For Lumen **3.13.0.13** and later, use Fabric Loader **0.20.1 or newer**. Choose Fabric API for the exact Minecraft version.

| Minecraft | Fabric API baseline used for testing |
| --- | --- |
| 1.21 / 1.21.1 | `0.102.0+1.21` / `0.116.17+1.21.1` |
| 1.21.6 / 1.21.7 / 1.21.8 | `0.128.2+1.21.6` / `0.129.0+1.21.7` / `0.136.1+1.21.8` |
| 1.21.9 | `0.134.1+1.21.9` |
| 1.21.10 | `0.138.4+1.21.10` |
| 1.21.11 | `0.141.6+1.21.11` |
| 26.1 | `0.145.1+26.1` |
| 26.1.1 | `0.145.4+26.1.1` |
| 26.1.2 | `0.155.3+26.1.2` |
| 26.2 | `0.161.0+26.2` |
| 26.3 | `0.165.2+26.3` |
| 26.4 / 26.4.1 | `0.169.2+26.4` / `0.169.5+26.4.1` |

## Vulkan and compatibility notes

Lumen 3.13.0.13 fixes terrain and sky artifacts and a black screen after opening a ModernUI menu with affected Iris shader packs on OpenGL in Minecraft 26.2 and 26.3.

Minecraft 26.2 / 26.3 / 26.4.x have a native Vulkan backend, so VulkanMod is not needed. Add `--graphicsBackend VULKAN` to the launcher's **game arguments**, or `--graphicsBackend OPENGL` to switch back. These are not JVM arguments.

For VulkanMod, use a build matching the Minecraft version and loader. Use OpenGL if no suitable Vulkan backend is available.

Release 3.13.0.14 provides Fabric compatibility for affected Polydium 1.4.x releases starting from 1.4.30 across supported Minecraft versions, excluding Minecraft 1.21.9 (which has no Polydium support). Runtime version and implementation checks automatically bypass patches when upstream native support is present. This includes reload-overlay completion ordering fixes, Vulkan backport support on Minecraft 1.21.11 and 26.1.x, and descriptor slot initialization repairs for Polydium 1.4.30/1.4.31 on Minecraft 26.2.

<details>
<summary>NeoForge early loading window</summary>

Disable the early loading window for native Vulkan on 26.2. Add this line before any TOML section in the instance's `config/fml.toml`, then restart:

```toml
earlyWindowControl = false
```

The NeoForge 26.3.0.101 setup we tested on Linux / NVIDIA also needs this setting to avoid startup crashes or reports of unclosed GPU resources on exit. Other systems may behave differently.

Our 26.4 tests use NeoForge 26.4.0.0-beta with this setting disabled on both OpenGL and Vulkan. With the early window enabled, Linux / NVIDIA 580.196.07 crashed in the early rendering thread even without Lumen installed.

</details>

<details>
<summary>Remove Reloading Screen (26.3 / Fabric)</summary>

If you use Remove Reloading Screen and encounter missing-shader errors at startup, change `[global]` → `hideOverlays` in its configuration from `"ALL"` to `"RELOADING"`, then restart. This keeps the initial loading screen and hides later resource reload screens.

</details>

## Building

Use the JDK required by your branch and run:

```sh
./gradlew build -Pfont_variant=standard
```

Output JARs are in `fabric/build/libs/` and `neoforge/build/libs/`. Use `-Pfont_variant=misans` to build the MiSans edition.

## License and credits

The original mod and [ModernUI Framework](https://github.com/BloCamLimb/ModernUI) are by **BloCamLimb and contributors**, under [LGPL-3.0-or-later](LICENSE). The Lumen fork is maintained by **MOPELotus**.

Bundled [Source Han Sans](https://github.com/adobe-fonts/source-han-sans), [JetBrains Mono](https://www.jetbrains.com/lp/mono/), and [Inter](https://github.com/rsms/inter) retain their OFL licenses and font copyright notices. MiSans uses Xiaomi's official license.
