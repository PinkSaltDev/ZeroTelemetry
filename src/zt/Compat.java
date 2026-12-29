package zt;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

/**
 * Writes one small report of which integration steps worked.
 */
final class Compat {
    private static final Map<String, String> STEPS = new LinkedHashMap<>();
    private static volatile String game = "not detected";

    static File report() { return new File(Installer.home(), "compat-report.txt"); }

    static synchronized void game(Game detected, Names names) {
        game = detected + "\nName source: " + names.source;
        write();
    }

    static synchronized void step(String name, String result) {
        if (result.equals(STEPS.get(name))) return;
        STEPS.put(name, result);
        write();
    }

    private static void write() {
        StringBuilder out = new StringBuilder("ZeroTelemetry " + Update.VERSION + " compatibility report\n" + game + "\n");
        out.append("Java ").append(System.getProperty("java.version")).append(", ").append(System.getProperty("os.name")).append('\n');
        for (Map.Entry<String, String> e : STEPS.entrySet()) out.append(e.getKey()).append(": ").append(e.getValue()).append('\n');
        try {
            Files.createDirectories(Installer.home().toPath());
            Files.write(report().toPath(), out.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) { }
    }

}
