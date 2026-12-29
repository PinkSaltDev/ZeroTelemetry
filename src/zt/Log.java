package zt;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;

/** What was blocked, this game session only. Read live by the settings window. Stays on this computer. */
final class Log implements Runnable {
    static File file() { return new File(Installer.home(), "blocked.log"); }

    private static boolean started;
    private static int lines;
    private static final java.util.Set<String> refused = new java.util.HashSet<>();

    @Override
    public void run() { add("Minecraft asked for a telemetry connection: given a disabled one"); }

    static synchronized void add(String message) {
        if (lines > 2000) return;
        // Clients retry many times: list each refused address once.
        if (message.startsWith("Refused") && !refused.add(message)) return;
        try {
            file().getParentFile().mkdirs();
            try (Writer out = new OutputStreamWriter(new FileOutputStream(file(), started), StandardCharsets.UTF_8)) {
                out.write(new SimpleDateFormat("HH:mm:ss").format(new Date()) + "  " + message + "\n");
            }
            started = true;
            lines++;
        } catch (Exception ignored) { }
    }
}
