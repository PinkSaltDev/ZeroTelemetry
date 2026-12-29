# Building ZeroTelemetry

Requirements: JDK 17 or newer, `lib/asm-relocated.jar`, and a shell with `javac`, `jar`, `zip` available.

Run:

```sh
./build.sh
./test.sh
```

The build compiles the installer and agent to Java 8 bytecode (`--release 8`) and writes `out/ZeroTelemetry.jar`. The installer JAR is Java 8 bytecode; the in-game UI uses reflective access to Java 9+ class-definition APIs when it runs inside supported Minecraft runtimes.

The automated test suite includes installer layout alignment and content-column sizing checks, named and obfuscated Minecraft stand-ins, the initial Screen.init wrapper and OptionsScreen.repositionElements resize lifecycle, short- and large-window Options layouts, no-overlap checks, settings-screen button navigation, font centering, protection against repeated HUD-indicator activation stacking settings screens, tab navigation while the guard is active, and telemetry/installer regression tests.

Passing the stand-in suite does not replace a real Minecraft launch. For Vanilla 1.21.1, verify that:

1. The main-menu Options button opens the native Options screen.
2. The native controls remain interactive.
3. The ZeroTelemetry Settings button is placed above Done or shares a footer row without covering native controls.
4. Resizing or maximizing the window while Options is open recalculates the button position.
5. The settings screen text remains centered after resizing.
6. The HUD indicator opens the same settings screen.
7. Clicking the indicator again while settings is open does not create another settings screen.
8. Settings tab navigation continues to work, and Done returns to the original screen.
9. After closing settings, the HUD indicator can open it again.

For a failure, attach `.zerotelemetry/diagnostic.log`, `.minecraft/logs/latest.log`, and the newest crash report when one exists.


## Installer UI validation

The desktop installer uses Swing with custom-painted panels and buttons, so it does not require an additional UI library. Its default launch page is the install Overview; Settings, Activity, Updates, and About are separate navigation pages. Installer operations run on a background worker. The success and confirmation dialogs use the same dark theme and platform-specific next-step messages.

Brand image resources live in `resources/brand/` and are copied into the JAR by both build scripts. The installer loads the logo (transparent, for light backgrounds) and square application icon from the classpath. Replace the PNG resources with the original approved artwork when its source file is available; keep the same filenames and aspect ratio.

## Publishing a release

Update links (permanent; they always point at the newest full release):

- https://github.com/PinkSaltDev/ZeroTelemetry/releases/latest/download/ZeroTelemetry.jar
- https://github.com/PinkSaltDev/ZeroTelemetry/releases/latest/download/version.txt

1. Once only: `java -jar ZeroTelemetry.jar --keygen`. Keep `private.key` offline and backed up. Put the text of
   `public.key` into `PUBLIC_KEY` in `src/zt/Update.java`.
2. Set `VERSION` in `Update.java` to a plain number such as `1.3.0` (no `-dev`) and build.
3. Name the jar `ZeroTelemetry.jar`, then run `java -jar ZeroTelemetry.jar --sign ZeroTelemetry.jar 1.3.0 private.key`.
4. On GitHub, publish a release tagged `v1.3.0` with `ZeroTelemetry.jar` and `version.txt` attached. Do not mark it
   as a pre-release, or the `latest` links will skip it.
