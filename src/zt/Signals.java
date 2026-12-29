package zt;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

/** Tiny files the settings window and the running game use to talk to each other. */
final class Signals {
    static File saved() { return new File(Installer.home(), "saved"); }       // show the pop-up
    static File running() { return new File(Installer.home(), "running"); }   // game heartbeat
    static File quit() { return new File(Installer.home(), "quit"); }         // please close

    static void touch(File file) {
        try {
            file.getParentFile().mkdirs();
            Files.write(file.toPath(), new byte[0]);
            file.setLastModified(System.currentTimeMillis());
        } catch (IOException ignored) { }
    }

    static boolean fresh(File file, long millis) {
        long age = System.currentTimeMillis() - file.lastModified();
        return file.exists() && age < millis;
    }
}
