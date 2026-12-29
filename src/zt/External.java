package zt;

import java.io.File;

/**
 * The fallback that does not depend on Minecraft at all: ZeroTelemetry's own settings window,
 * started as a separate program.
 */
final class External {
    private static volatile Process running;

    static synchronized void open() {
        if (running != null && running.isAlive()) return;
        try {
            File jar = new File(External.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            boolean windows = System.getProperty("os.name").toLowerCase().startsWith("windows");
            File java = new File(System.getProperty("java.home"), windows ? "bin/javaw.exe" : "bin/java");
            ProcessBuilder builder = new ProcessBuilder(java.getAbsolutePath(), "-Duser.home=" + System.getProperty("user.home"),
                    "-cp", jar.getAbsolutePath(), "zt.Installer", "--settings");
            builder.environment().remove("JAVA_TOOL_OPTIONS");
            builder.redirectErrorStream(true);
            builder.redirectOutput(new File(Installer.home(), "settings-window.log"));
            running = builder.start();
            Diag.add("Opened the separate settings window.");
        } catch (Exception e) {
            Diag.add("Could not open the settings window: " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }
}
