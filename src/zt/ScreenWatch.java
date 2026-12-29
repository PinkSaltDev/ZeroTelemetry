package zt;

import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Adds the in-game button without changing any of the game's screen code. A quiet thread asks the
 * game, a few times a second, to look at which screen is open. Minecraft accepts such requests from
 * other threads because it is a Java Executor, a name no version can obfuscate.
 */
final class ScreenWatch {
    private static final AtomicBoolean waiting = new AtomicBoolean();

    static void start() {
        // Lets the tests stand in for "the next frame".
        System.getProperties().put("zerotelemetry.ui.tick", (Runnable) () -> {
            try {
                ClassLoader loader = State.minecraftLoader;
                if (loader != null) UiHooks.tick(UiHooks.minecraftInstance(loader));
            } catch (Throwable ignored) { }
        });
        Thread thread = new Thread(ScreenWatch::run, "ZeroTelemetry screen watcher");
        thread.setDaemon(true);
        thread.start();
    }

    private static void run() {
        long wait = Long.getLong("zerotelemetry.windowWait", 20000);
        long seen = 0;
        try {
            while (true) {
                Thread.sleep(50);
                if (State.minecraftLoader == null || !Names.current.usable) continue;
                if (seen == 0) seen = System.currentTimeMillis();
                // Wait for the window, so that asking for the game never initializes it early.
                if (!State.windowSeen && System.currentTimeMillis() - seen < wait) continue;
                try {
                    Object minecraft = UiHooks.minecraftInstance(State.minecraftLoader);
                    if (minecraft instanceof Executor && waiting.compareAndSet(false, true))
                        ((Executor) minecraft).execute(() -> {
                            waiting.set(false);
                            UiHooks.tick(minecraft);
                        });
                } catch (Exception notReady) {
                    waiting.set(false);
                }
            }
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        }
    }
}
