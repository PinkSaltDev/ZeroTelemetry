package zt;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;

/** Troubleshooting log. Records program entry-point names only, never arguments (they hold login tokens). */
final class Diag {
    static File file() { return new File(Installer.home(), "diagnostic.log"); }

    static synchronized void add(String message) {
        try {
            File f = file();
            f.getParentFile().mkdirs();
            try (Writer out = new OutputStreamWriter(new FileOutputStream(f, f.length() < 200_000), StandardCharsets.UTF_8)) {
                out.write(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()) + "  " + message + "\n");
            }
        } catch (Exception ignored) { }
    }

    static void start() {
        String command = System.getProperty("sun.java.command", "?").trim();
        int space = command.indexOf(' ');
        String main = space < 0 ? command : command.substring(0, space);
        main = main.substring(Math.max(main.lastIndexOf('/'), main.lastIndexOf('\\')) + 1);
        add("Loaded " + Update.VERSION + " into: " + main + " (Java " + System.getProperty("java.version") + ")");
    }
}
