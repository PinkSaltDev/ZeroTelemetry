ZeroTelemetry 1.2.8-dev

A privacy-focused Java agent for Minecraft: Java Edition.

INSTALL
1. Open ZeroTelemetry.jar with Java 8 or newer.
2. In Overview, select Install ZeroTelemetry (or Repair / reinstall).
3. Fully quit and reopen your Minecraft launcher, including its system-tray process.
4. Start a compatible Minecraft Java Edition profile and check for the indicator.

A computer restart is not required. On Linux, sign out and back in once if desktop environment variables have not refreshed.
Do not put the JAR in the mods folder.

DESKTOP APP
Overview: install, repair, uninstall, setup steps and installation status.
Settings: Standard / Extended / Strict protection, indicator visibility and optional startup update checks.
Activity: local diagnostic log.
Updates: signed update checking and installation, when configured.
About: version and compatibility information.

INSTALL SUCCESS
ZeroTelemetry reports how many Minecraft launcher profiles were configured. Fully quit and reopen the launcher before starting a game.

UNINSTALL SUCCESS
ZeroTelemetry removes its launcher and automatic Java startup entries. Fully quit and reopen the launcher. The .zerotelemetry folder and agent file are retained until all running Java applications have closed, preventing them from pointing at a missing file. You may then delete the folder.

IN-GAME
Options > ZeroTelemetry Settings, or click the badge. If the in-game screen cannot work on your version, the badge opens ZeroTelemetry's own window. Only vanilla 1.21.1 has been tried in a real game.
The first launch of a version may download its name tables from Mojang, Fabric or Forge. Create an empty file .zerotelemetry/no-mapping-download to switch that off.

NEW PROFILES
A small sign-in helper adds ZeroTelemetry to official-launcher profiles you make later, and attaches it to Minecraft games that start without it (any launcher). It reads Java command lines only to recognise the game and never stores them. Attaching happens a moment after the game starts. Turn it off on the Settings page.

The Java agent is not a firewall and cannot guarantee blocking arbitrary networking by every mod. Login, multiplayer, skins and other required online features remain available. Java Edition only.

DIAGNOSTICS
Send .zerotelemetry/compat-report.txt and find .zerotelemetry/diagnostic.log in your user folder. Also provide .minecraft/logs/latest.log and a crash report when reporting a crash.

LICENSE
AGPL-3.0 (add the complete official LICENSE text before public distribution). ASM has its own BSD license in LICENSE-ASM.txt.
Not affiliated with Mojang or Microsoft.
