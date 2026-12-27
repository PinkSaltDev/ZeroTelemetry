# ZeroTelemetry

Stop Minecraft: Java Edition from sending telemetry. Install it once, then play as usual, with or without a mod loader.

**Works with:** Minecraft 1.18 and newer. Designed for vanilla, Forge, Fabric, NeoForge and Quilt.

> **Early release:** ZeroTelemetry hasn't been fully tested yet. Check that the indicator appears, and please report problems under **Issues**.

## Install

1. Install [Java](https://adoptium.net) if you don't have it.
2. Download `ZeroTelemetry.jar` from the [latest release](https://github.com/MommySalt/ZeroTelemetry/releases/latest).
3. Double-click it and click **Install**.
4. Close your Minecraft launcher completely, then reopen it.

It isn't a mod, so **don't put it in your mods folder**.

## Check that it's working

- **Minecraft 1.18 to 26.2:** you'll see a badge in the top right. Press F8 to hide or show it.
- **Minecraft 26.3 and newer, or if you use Vulkan:** you'll see `[ZeroTelemetry: blocked]` in the window title.

Nothing there? Restart your computer and try again. If it still doesn't appear, or says `NOT BLOCKED`, assume telemetry isn't being blocked.

## Choose how much to block

Double-click the jar, or click the badge while in a game menu. Restart Minecraft after saving.

| Level | What it blocks |
|---|---|
| **Standard** (default) | Minecraft's telemetry |
| **Extended** | Everything in Standard, plus common analytics services: bStats, Sentry, PostHog, Google Analytics, Mixpanel, Amplitude and Segment |
| **Strict** | Everything in Extended, plus most other web requests from the game and mods. Sign-in, skins and joining servers are designed to keep working, but server resource packs and some mod features may not |

Curious? The **What is being blocked** tab shows activity while you play.

## Update

Open the **Updates** tab, click **Check for updates**, then **Update now**. Close and reopen Minecraft and your launcher.

You can also have it check when Minecraft starts. This is off by default and contacts GitHub when on.

## Uninstall

1. Open the jar and click **Uninstall**.
2. Restart your computer.
3. Delete the `.zerotelemetry` folder in your user folder, if you like.

**Don't delete that folder before uninstalling**, or Java programs may not start. If you already did, remove `JAVA_TOOL_OPTIONS` from your environment variables.

## Good to know

- The installer adds ZeroTelemetry to `JAVA_TOOL_OPTIONS`, so every Java program on your account loads it. It only changes things inside Minecraft.
- It doesn't work with Bedrock Edition.
- It doesn't block data from logging in, multiplayer, chat reporting or your launcher.
- It isn't a firewall, so a mod could get around it.
- Some launchers, such as Flatpak or Snap versions, may ignore it.

## License

[AGPL-3.0](LICENSE). Includes [ASM](https://asm.ow2.io), which has its own BSD license.

Not affiliated with Mojang or Microsoft. Only download ZeroTelemetry from this page.
