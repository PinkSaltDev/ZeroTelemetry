# ZeroTelemetry 1.3.0

- First release build. Signed updates are switched on.

# ZeroTelemetry 1.2.11-dev

- The settings screen shows the ZeroTelemetry wordmark as pixel art, with white letters for dark screens.
- About tab: a GitHub button, and the diagnostics folder button now works inside Minecraft.
- Update addresses point to github.com/PinkSaltDev/ZeroTelemetry. The public key is still to be added,
  so updating stays off.

# ZeroTelemetry 1.2.10-dev

- Fixed two indicators on the title screen (seen on 1.18.1): the menu button meant only for renderers
  without the drawn badge was added even when the badge was showing.

# ZeroTelemetry 1.2.9-dev

- The sign-in helper now attaches ZeroTelemetry to a Minecraft process that started without it, such as a
  new profile in a launcher that is still open, or a launcher the installer does not know.
- Attaching happens while the game starts. Anything the game sent before that moment is not recalled.
- A process's command line is read only to recognise the game, and is never stored or logged.
- Tested with a stand-in game on Linux. Not yet tried with real Minecraft or on Windows.

# ZeroTelemetry 1.2.8-dev

- The sign-in helper now shows a notification when it adds protection to a new launcher profile, asking to
  restart the launcher. An open launcher keeps using the settings it already loaded.
- The helper logs when it starts, to diagnostic.log.
- Not yet tried on Windows.

# ZeroTelemetry 1.2.7-dev

- The game's screen code is no longer modified at all. The Options button is added by looking at the open
  screen from outside, which removes the cause of the Fabric 1.21.10 startup VerifyError.
- The launch guard added in 1.2.4 is gone, since there is nothing left for it to guard.
- Verified with stand-ins only. Real Minecraft retesting is required.

# ZeroTelemetry 1.2.6-dev

- Fixed a startup crash (VerifyError: Bad local variable type, seen on Fabric 1.21.10): a screen hook
  read "this" where the game's stack map no longer declared it. Hooks now wrap the method instead.
- Reproduced and checked with a generated class. Real Minecraft retesting is required.

# ZeroTelemetry 1.2.5-dev

- Fixed duplicate Options buttons on obfuscated vanilla (seen on 1.21.1 and 1.21.4): an unrelated
  method was taken for getString, so button labels could not be read.
- Fixed button placement on Fabric (seen on 1.20.2): widget positions could not be resolved.
- Fixed missing settings text on 26.4.
- Renderers without the drawn badge get a small button on the title and pause screens.
- Fabric 1.21.10 startup crash: cause not yet found. After one failed launch the screen changes are skipped.
- The three fixes are checked against stand-ins only. Real Minecraft retesting is required.

# ZeroTelemetry 1.2.4-dev

- Launcher profiles created after installation are now covered by a small sign-in helper (can be turned off).
- In-game settings: version and loader detection, and names looked up from Mojang, Fabric and Forge
  mapping files instead of being written per version. Built-in 1.21.1 names remain as an offline fallback.
- Support for the 1.18-1.19 drawing and button code and the 26.x renames.
- Fallbacks: separate settings window from the badge, and a guard that skips the in-game screen after
  two launches that never reached a menu.
- New compat-report.txt. Launcher files are now replaced atomically.
- Verified with stand-in code only. Real Minecraft testing of this build is still required.

# ZeroTelemetry 1.2.3-dev

- New light installer design: approved logo in a top header, tabs in place of the sidebar, scrolling pages.
- New window icon made from the logo's red Z.
- Fixed: jars with a version suffix (such as -dev) were not recognised, so reinstall added a second
  agent entry and uninstall left entries behind.
- Fixed: the update version comparison failed on a suffixed version.

# ZeroTelemetry 1.2.2-dev

## Installer layout refinement

- Narrowed the navigation rail from 250 px to 230 px and reduced main-content insets from 30 px to 24 px, bringing the workspace slightly left while keeping the wordmark clear.
- Set installer labels to left alignment inside vertical layouts; section headings and installation details no longer drift toward the centre/right of their cards.
- Made the Overview hero, setup heading, setup cards and installation-details card share the same full-width content column.
- Shifted the Install/Repair and Uninstall action group inward from the right edge for a more balanced hero card.
- Preserved the red-and-silver brand, semantic green success state, all five pages, the installer operations, and the working Minecraft 1.21.1 UI adapter.

## Validation

- Compiles installer and agent to Java 8 bytecode.
- Automated tests include layout alignment, content-width, installer messaging, bundled resources, launcher-profile detection, and agent/UI regression coverage.
- UI preview captured under a virtual display. Real Windows install/uninstall and Minecraft runtime checks remain required.
