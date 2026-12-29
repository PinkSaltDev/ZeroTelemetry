package zt;

import java.io.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * A small helper that starts at sign-in. It adds ZeroTelemetry to launcher profiles created after
 * installation, and to Minecraft processes that started without it. It uses no network.
 */
public final class Watch {
    /** Holds the path of the jar to add. Deleting it stops the helper. */
    static File marker() { return new File(Installer.home(), "watch-profiles"); }
    static File optOut() { return new File(Installer.home(), "no-profile-helper"); }
    private static File lockFile() { return new File(Installer.home(), "watch.lock"); }

    public static void main(String[] args) throws Exception {
        loop(500);
    }

    static void loop(long pause) throws Exception {
        if (!marker().isFile()) return;
        try (RandomAccessFile file = new RandomAccessFile(lockFile(), "rw")) {
            FileLock lock;
            try { lock = file.getChannel().tryLock(); }
            catch (OverlappingFileLockException here) { return; }
            if (lock == null) return; // already running
            Diag.add("Profile helper " + Update.VERSION + " started.");
            Map<File, String> seen = new HashMap<>();
            Attach attach = new Attach();
            for (int tick = 0; marker().isFile(); tick++) {
                // What is already there at sign-in needs no message: no launcher is holding old settings.
                if (tick % 6 == 0 && check(seen) && tick > 0) notice.run();
                File jar = markedJar();
                if (jar != null) attach.scan(jar);
                Thread.sleep(pause);
            }
        }
    }

    private static File markedJar() {
        try {
            File jar = new File(new String(Files.readAllBytes(marker().toPath()), StandardCharsets.UTF_8).trim());
            return jar.isFile() ? jar : null;
        } catch (IOException e) { return null; }
    }

    /** Edits a profile file only after it changed, so the launcher's own saves are picked up. */
    static boolean check(Map<File, String> seen) {
        boolean added = false;
        try {
            String jar = new String(Files.readAllBytes(marker().toPath()), StandardCharsets.UTF_8).trim();
            if (!new File(jar).isFile()) return false; // never point Java at a jar that is not there
            for (File profiles : Profiles.files()) {
                String state = profiles.lastModified() + ":" + profiles.length() + ":" + jar;
                if (state.equals(seen.get(profiles))) continue;
                try {
                    int changed = Profiles.update(profiles, jar);
                    added |= changed > 0;
                    if (changed > 0) Diag.add("Added ZeroTelemetry to " + changed + " new or changed launcher profile(s).");
                    seen.put(profiles, profiles.lastModified() + ":" + profiles.length() + ":" + jar);
                } catch (IOException halfWritten) {
                    // The launcher may be in the middle of saving. Try again on the next round.
                }
            }
        } catch (IOException ignored) { }
        return added;
    }

    static final String MESSAGE = "Added to a new or changed launcher profile. ZeroTelemetry also tries to attach "
            + "to any game that starts without it.";

    /** Replaced by the tests. */
    static Runnable notice = Watch::showNotice;

    private static void showNotice() {
        try {
            if (java.awt.GraphicsEnvironment.isHeadless() || !java.awt.SystemTray.isSupported()) return;
            java.awt.image.BufferedImage icon = new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g = icon.createGraphics();
            g.setColor(new java.awt.Color(214, 32, 38));
            g.fillRect(0, 0, 16, 16);
            g.dispose();
            java.awt.TrayIcon tray = new java.awt.TrayIcon(icon, "ZeroTelemetry");
            java.awt.SystemTray.getSystemTray().add(tray);
            tray.displayMessage("ZeroTelemetry", MESSAGE, java.awt.TrayIcon.MessageType.INFO);
            javax.swing.Timer remove = new javax.swing.Timer(15000, e -> java.awt.SystemTray.getSystemTray().remove(tray));
            remove.setRepeats(false);
            remove.start();
        } catch (Exception e) {
            Diag.add("Could not show a notification: " + e.getMessage());
        }
    }

    // ---------------------------------------------------------------- start and stop

    /** Stops a running helper and waits for it, so that its jar can be replaced. */
    static void stop() {
        marker().delete();
        if (!lockFile().exists()) return;
        for (int i = 0; i < 50; i++) {
            try (RandomAccessFile file = new RandomAccessFile(lockFile(), "rw")) {
                FileLock lock = file.getChannel().tryLock();
                if (lock != null) { lock.release(); return; }
                Thread.sleep(100);
            } catch (Exception e) { return; }
        }
    }

    static void enable(File jar) throws Exception {
        Files.write(marker().toPath(), jar.getAbsolutePath().getBytes(StandardCharsets.UTF_8));
        boolean windows = os().startsWith("windows");
        String java = new File(System.getProperty("java.home"), windows ? "bin/javaw.exe" : "bin/java").getAbsolutePath();
        String[] command = {java, "-cp", jar.getAbsolutePath(), "zt.Watch"};
        if (windows) {
            String line = "\"" + java + "\" -cp \"" + jar.getAbsolutePath() + "\" zt.Watch";
            run("reg", "add", RUN_KEY, "/v", "ZeroTelemetry", "/t", "REG_SZ", "/d", line.replace("\"", "\\\""), "/f");
        } else if (os().startsWith("mac")) {
            StringBuilder items = new StringBuilder();
            for (String part : command) items.append("<string>").append(part.replace("&", "&amp;").replace("<", "&lt;")).append("</string>");
            write(macEntry(), "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plist version=\"1.0\"><dict>\n"
                    + "<key>Label</key><string>zerotelemetry.watch</string>\n<key>ProgramArguments</key><array>" + items
                    + "</array>\n<key>RunAtLoad</key><true/>\n</dict></plist>\n");
        } else {
            write(linuxEntry(), "[Desktop Entry]\nType=Application\nName=ZeroTelemetry profile helper\nNoDisplay=true\nExec=\""
                    + java + "\" -cp \"" + jar.getAbsolutePath() + "\" zt.Watch\n");
        }
        // Start it now as well, without our own agent attached.
        ProcessBuilder now = new ProcessBuilder(java, "-Duser.home=" + System.getProperty("user.home"),
                "-cp", jar.getAbsolutePath(), "zt.Watch");
        now.environment().remove("JAVA_TOOL_OPTIONS");
        now.redirectErrorStream(true);
        now.redirectOutput(new File(Installer.home(), "watch.log"));
        now.start();
    }

    static void disable() throws Exception {
        stop();
        if (os().startsWith("windows")) run("reg", "delete", RUN_KEY, "/v", "ZeroTelemetry", "/f");
        else Files.deleteIfExists(os().startsWith("mac") ? macEntry() : linuxEntry());
    }

    private static final String RUN_KEY = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run";

    private static String os() { return System.getProperty("os.name").toLowerCase(); }
    static Path linuxEntry() { return Paths.get(System.getProperty("user.home"), ".config", "autostart", "zerotelemetry.desktop"); }
    private static Path macEntry() { return Paths.get(System.getProperty("user.home"), "Library", "LaunchAgents", "zerotelemetry.watch.plist"); }

    private static void write(Path path, String text) throws IOException {
        Files.createDirectories(path.getParent());
        Files.write(path, text.getBytes(StandardCharsets.UTF_8));
    }

    private static void run(String... command) throws Exception {
        Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
        try (InputStream in = p.getInputStream()) { while (in.read() >= 0) { } }
        p.waitFor();
    }
}
