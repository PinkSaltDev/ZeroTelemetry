<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/wordmark-dark.png">
    <img src="docs/wordmark.png" alt="ZeroTelemetry" width="520">
  </picture>
</p>

<p align="center"><b>Play Minecraft without sending Mojang your telemetry.</b></p>

ZeroTelemetry is a free, open-source privacy tool. You install it once. It isn't a mod, so there is nothing to put in your `mods` folder and nothing to re-add for each modpack.

> **Editions:** available now for **Minecraft: Java Edition** (1.18 and newer). A **Bedrock Edition** version is planned.

## Why this exists

Minecraft: Java Edition had optional data collection, called Snooper, until 2018. In 2021, [snapshot 21w38a](https://www.minecraft.net/en-us/article/minecraft-snapshot-21w38a) (part of the 1.18 update) brought data collection back. Mojang said the aim was to understand players better and improve the game, starting with performance for the new world generation. The first event, sent on loading a world, [included](https://feedback.minecraft.net/hc/en-us/articles/4409891990285-Minecraft-Java-Edition-Snapshot-21w38a) your Xbox user ID, session IDs, game version, operating system and Java version. There was no setting to turn it off.

[Version 1.19.3](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-19-3) added a Telemetry Data screen, where extra data is opt-in. Some events are still required, and the choices are "Minimal" or "All", with no "Off". Mojang says the data is handled according to GDPR and CCPA best practices.

ZeroTelemetry adds the missing choice: off.

## What it does

- Switches off Minecraft's telemetry channel at its source, so events on that channel are not sent.
- Shows an in-game indicator, which you can move, resize or hide (F8 shows and hides it).
- Blocks required and optional telemetry alike.
- Adds **ZeroTelemetry Settings** to Minecraft's Options menu, to change the protection level and indicator, see recent activity and check for updates.
- Shows what it has blocked, on your computer only.
- Covers official launcher profiles you already have, ones you create later, and games from other launchers.
- Installs only signed updates.

### What Minecraft would otherwise send

The [Minecraft Wiki](https://minecraft.wiki/w/Telemetry) lists events such as world loads and unloads, load times, advancements and graphics capabilities, along with details such as your game version, operating system, launcher, and account and session identifiers.

## Protection levels

| Level | What it blocks |
|---|---|
| **Standard** (default) | Minecraft's telemetry |
| **Extended** | Standard, plus a list of common analytics and crash-reporting services that mods may use |
| **Strict** | Extended, plus other outside web lookups made by mods and libraries. Minecraft's own sign-in and online services keep working |

Strict can break mods that need the internet. A new level takes effect the next time Minecraft starts.

## Install

1. Download `ZeroTelemetry.jar` from the [latest release](https://github.com/PinkSaltDev/ZeroTelemetry/releases/latest).
2. Close Minecraft and your launcher.
3. Open the jar (Java 8 or newer) and click **Install ZeroTelemetry**.
4. Open your launcher and play. No computer restart is needed.

**To check that it works:** the game window title shows ZeroTelemetry's status, and Options has a **ZeroTelemetry Settings** button.

**Updating or repairing:** open the newer jar and click **Repair / reinstall**.

**Uninstalling:** open the jar and click **Uninstall**.

### New profiles and other launchers

A small helper watches for Minecraft starting and attaches ZeroTelemetry to a game that doesn't already have it. This covers new profiles and launchers such as Prism, Modrinth App or CurseForge, with no setup.

Attaching happens a moment after the game starts, so anything sent before then has already left. For protection from the first moment in another launcher, add this to its Java (JVM) arguments, using the real path and version of the installed file:

```
-javaagent:"C:\Users\YOU\.zerotelemetry\ZeroTelemetry-VERSION.jar"
```

The helper can't attach if the Java you installed with lacks attach support, or if the game runs with settings that hide it, such as `-XX:+PerfDisableSharedMem`.

## Compatibility

ZeroTelemetry is built to work with vanilla, Forge, NeoForge, Fabric and Quilt from 1.18 onwards. Minecraft changes often, so not every combination has been tried. Pre-release builds have been run in a real game on:

| Loader | Versions |
|---|---|
| Vanilla | 1.18.1, 1.21.1, 1.21.4, 26.4.1 |
| Forge | 1.20.1 |
| NeoForge | 1.21.1 |
| Fabric | 1.20.2, 1.21.10 |

Some of those runs found menu faults that have since been fixed. Where the drawn indicator can't be shown (for example with Vulkan), a small button appears on the title and pause screens instead. If the in-game settings can't work on a version, the indicator opens ZeroTelemetry's own settings window.

## What ZeroTelemetry does on your computer

A privacy tool should be clear about itself.

- **Installs** a copy of itself in the `.zerotelemetry` folder in your user folder.
- **Changes** your official launcher profiles' Java arguments, and sets the `JAVA_TOOL_OPTIONS` setting for your account. This loads it into Java programs; outside Minecraft it does no version lookup or downloading.
- **Starts a small helper when you sign in**, which adds ZeroTelemetry to new launcher profiles and attaches it to games that start without it. To recognise a game it looks at the command lines of running Java programs, which include your game's login token; it never stores or logs them. You can turn the helper off in Settings.
- **Downloads name tables** once per Minecraft version on some setups, from Mojang, Fabric or Forge, so its menus can work. To turn this off, create an empty file named `no-mapping-download` in `.zerotelemetry`.
- **Checks for updates** on GitHub only if you ask it to, and installs one only if its signature matches.

ZeroTelemetry collects nothing about you.

## Credit where it's due: No Telemetry

ZeroTelemetry wasn't the first to block Minecraft's telemetry. [No Telemetry](https://github.com/kb-1000/no-telemetry) by **kb-1000** has done it since the 1.18 snapshots. Thank you, kb-1000, for that work and for keeping it going across so many versions.

ZeroTelemetry is a separate project that takes a different approach. Neither is right for everyone.

| | No Telemetry | ZeroTelemetry |
|---|---|---|
| What it is | A client-side mod | A Java agent with an installer |
| Setup | Add it to the `mods` folder of each profile or modpack | Install once |
| Vanilla without a mod loader | No | Yes |
| Loaders | Fabric, Forge, NeoForge, Quilt | Fabric, Forge, NeoForge, Quilt and vanilla |
| Blocks Minecraft's telemetry | Yes | Yes |
| Extra blocking levels for mods | No | Yes |
| In-game indicator and settings | No | Yes |
| Changes outside the game folder | No | Launcher profiles, a Java setting and a sign-in helper |
| License | MPL-2.0 | AGPL-3.0 |

**Choose No Telemetry** if you already use a mod loader and want something small that stays in your `mods` folder. **Choose ZeroTelemetry** if you want one install that also covers vanilla, with settings in the game.

*Compared in December 2026. See each project for its current features and supported versions.*

## Creator

ZeroTelemetry, a universal telemetry blocker and privacy tool for Minecraft, is created by [PinkSaltDev](https://github.com/PinkSaltDev).

## Limits

ZeroTelemetry is not a firewall. A mod that uses its own way of connecting can get around it. It doesn't hide what you do on multiplayer servers, which receive what they need to run the game.

## Reporting a problem

[Open an issue](https://github.com/PinkSaltDev/ZeroTelemetry/issues) with your Minecraft version and loader, and attach:

- `.zerotelemetry/compat-report.txt`
- `.zerotelemetry/diagnostic.log`
- `.minecraft/logs/latest.log`, plus the crash report if the game crashed

Look through files before posting them, as logs can contain your user name.

## Building from source

You need JDK 17 or newer.

```sh
./build.sh      # Windows: build.bat
./test.sh
```

The result is `out/ZeroTelemetry.jar`. See [BUILDING.md](BUILDING.md).

## License

[GNU Affero General Public License v3.0](LICENSE). ZeroTelemetry includes ASM, under its own [BSD license](LICENSE-ASM.txt).

**NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**
