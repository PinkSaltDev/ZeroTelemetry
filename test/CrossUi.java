import java.util.*;

/** Drives the in-game screen on a stand-in runtime. Probe hides that runtime's class names. */
public class CrossUi {
    static void check(boolean ok, String message) { System.out.println((ok ? "PASS " : "FAIL ") + message); if (!ok) System.exit(1); }

    @SuppressWarnings("unchecked")
    static <T> T probe(Class<?> probe, String method, Object... args) throws Exception {
        Class<?>[] types = new Class<?>[args.length];
        Arrays.fill(types, String.class);
        T result = (T) probe.getMethod(method, types).invoke(null, args);
        frame();
        return result;
    }

    private static boolean manual = true;

    /** Stands in for the game drawing its next frame. */
    static void frame() {
        Runnable tick = (Runnable) System.getProperties().get("zerotelemetry.ui.tick");
        if (manual && tick != null) tick.run();
    }

    public static void main(String[] args) throws Exception {
        String set = args[0];
        Class<?> probe;
        try { probe = Class.forName("compat.Probe"); } catch (ClassNotFoundException e) { probe = Class.forName("Probe"); }
        if (set.equals("watched")) {
            manual = false;
            probe(probe, "openOptions");
            boolean added = false;
            for (int i = 0; i < 200 && !added; i++) {
                Thread.sleep(50);
                added = CrossUi.<List<String>>probe(probe, "labels").contains("ZeroTelemetry Settings");
            }
            check(added, set + ": the watcher thread adds the button by itself");
            Thread.sleep(300);
            List<String> later = probe(probe, "labels");
            check(java.util.Collections.frequency(later, "ZeroTelemetry Settings") == 1, set + ": and adds it only once");
            return;
        }
        probe(probe, "openOptions");
        List<String> labels = probe(probe, "labels");
        check(labels.contains("ZeroTelemetry Settings"), set + ": button added to Options");
        probe(probe, "press", "ZeroTelemetry Settings");
        check("ZeroTelemetrySettingsScreen".equals(probe(probe, "screen")), set + ": built-in settings screen opens");
        List<String> drawn = probe(probe, "render");
        check(drawn.stream().anyMatch(s -> s.startsWith("Choose what ZeroTelemetry")), set + ": text drawn with the game's own font");
        boolean rectangles = set.startsWith("new") || set.equals("old");
        check(rectangles ? drawn.contains("#fill") : drawn.contains("ZeroTelemetry"),
                set + ": " + (rectangles ? "logo drawn" : "name shown where rectangles are unavailable"));
        probe(probe, "press", "Done");
        probe(probe, "openOptions");
        probe(probe, "press", "ZeroTelemetry Settings");
        List<String> again = probe(probe, "labels");
        check(again.contains("Done") && java.util.Collections.frequency(again, "Done") == 1, set + ": button labels read correctly");
        List<String> options;
        probe(probe, "press", "Done");
        options = probe(probe, "labels");
        check(java.util.Collections.frequency(options, "ZeroTelemetry Settings") == 1, set + ": exactly one button after returning");
        for (int[] size : new int[][]{{854, 480}, {427, 265}, {600, 240}, {960, 500}}) { probe.getMethod("resize", int.class, int.class).invoke(null, size[0], size[1]); frame(); }
        options = probe(probe, "labels");
        check(java.util.Collections.frequency(options, "ZeroTelemetry Settings") == 1, set + ": no duplicates after resizing");
        check((Boolean) probe.getMethod("apart").invoke(null), set + ": button placed against Done");
        probe(probe, "press", "ZeroTelemetry Settings");
        probe(probe, "press", "About");
        drawn = probe(probe, "render");
        check(drawn.stream().anyMatch(s -> s.startsWith("ZeroTelemetry ")), set + ": tabs work");
        check(CrossUi.<List<String>>probe(probe, "labels").contains("GitHub"), set + ": GitHub button on About");
        probe(probe, "press", "Done");
        check(!"ZeroTelemetrySettingsScreen".equals(probe(probe, "screen")), set + ": Done returns to Options");
        if (set.startsWith("new")) {   // no OpenGL badge has been drawn in this process
            System.setProperty("zerotelemetry.badgeWait", "100000");
            probe(probe, "openTitle");
            check(CrossUi.<List<String>>probe(probe, "labels").stream().noneMatch(s -> s.startsWith("ZeroTelemetry:")),
                    set + ": no menu button while the badge may still appear");
            System.setProperty("zerotelemetry.badgeWait", "0");
            probe(probe, "openTitle");
            List<String> title = probe(probe, "labels");
            check(title.stream().anyMatch(s -> s.startsWith("ZeroTelemetry:")), set + ": indicator shown as a menu button");
            java.lang.reflect.Field drawnBadge = Class.forName("zt.State").getDeclaredField("badgeDrawn");
            drawnBadge.setAccessible(true);
            drawnBadge.setBoolean(null, true);
            probe(probe, "openTitle");
            check(CrossUi.<List<String>>probe(probe, "labels").stream().noneMatch(s -> s.startsWith("ZeroTelemetry:")),
                    set + ": no menu button once the badge has been drawn");
        }
    }
}
