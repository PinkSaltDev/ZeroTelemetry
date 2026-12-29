package zt;

import java.io.File;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.function.LongConsumer;
import java.util.function.UnaryOperator;

/** Adaptive HUD indicator, menu shortcut and save notification. */
final class Indicator implements LongConsumer {
    private static final int F8 = 297;
    private static final File HIDDEN = new File(Installer.home(), "hide-indicator");
    private boolean hidden = HIDDEN.exists(), wasDown, wasClick, broken;
    private int badgeW, badgeH, badgeX, badgeY, badgeScale;
    private long nextPoll, toastUntil, savedSeen = Signals.saved().lastModified(), nextScalePoll;
    private int cachedGuiScale = 1;
    private String indicatorPosition = "top-right", indicatorSize = "auto";
    private boolean menu;
    private Class<?> glfw, gl, gl30;

    UnaryOperator<Object> title() {
        return value -> {
            if (value == null || HIDDEN.exists() || !State.seen) return value;
            String tag = State.blocked ? " [ZeroTelemetry: blocked]" : " [ZeroTelemetry: NOT BLOCKED]";
            String text = value.toString();
            return text.contains("[ZeroTelemetry") ? value : text + tag;
        };
    }

    @Override public void accept(long window) {
        if (broken || !State.seen) return;
        try {
            if (glfw == null) {
                Diag.add("Drawing the badge");
                ClassLoader loader = State.glfwLoader;
                glfw = Class.forName("org.lwjgl.glfw.GLFW", true, loader);
                gl = Class.forName("org.lwjgl.opengl.GL11", true, loader);
                gl30 = Class.forName("org.lwjgl.opengl.GL30", true, loader);
            }
            boolean down = (Integer) call(glfw, "glfwGetKey", window, F8) == 1;
            if (down && !wasDown) toggle();
            wasDown = down;
            poll(window);
            menu = (Integer) call(glfw, "glfwGetInputMode", window, 0x33001) == 0x34001;
            if (!hidden) {
                draw(window);
                State.badgeDrawn = true; // so the fallback menu button is not added on top of it
                click(window);
            }
            if (System.currentTimeMillis() < toastUntil) toast(window);
        } catch (Throwable t) {
            broken = true;
            Agent.log("Badge unavailable (" + t + "). Blocking is not affected.");
        }
    }

    private void poll(long window) throws Exception {
        long now = System.currentTimeMillis();
        if (now < nextPoll) return;
        nextPoll = now + 350;
        Signals.touch(Signals.running());
        hidden = HIDDEN.exists();
        indicatorPosition = setting("indicator-position", "top-right");
        indicatorSize = setting("indicator-size", "auto");
        if (Signals.saved().lastModified() > savedSeen) {
            savedSeen = Signals.saved().lastModified();
            toastUntil = now + 5000;
        }
        if (Signals.quit().exists()) {
            boolean wanted = Signals.fresh(Signals.quit(), 10000);
            Signals.quit().delete();
            if (wanted) call(glfw, "glfwSetWindowShouldClose", window, true);
        }
    }

    private void click(long window) throws Exception {
        boolean down = (Integer) call(glfw, "glfwGetMouseButton", window, 0) == 1;
        boolean pressed = down && !wasClick;
        wasClick = down;
        // The HUD badge is still drawn while a ZeroTelemetry screen is open.
        // Do not let it create a nested copy of the same settings screen.
        if (!pressed || !menu || badgeW <= 0 || UiHooks.isSettingsOpen()) return;
        double[] x = new double[1], y = new double[1];
        int[] w = new int[1], h = new int[1], fw = new int[1], fh = new int[1];
        call(glfw, "glfwGetCursorPos", window, x, y);
        call(glfw, "glfwGetWindowSize", window, w, h);
        call(glfw, "glfwGetFramebufferSize", window, fw, fh);
        double px = x[0] * fw[0] / Math.max(1, w[0]);
        double py = y[0] * fh[0] / Math.max(1, h[0]); // cursor coordinates have a top-left origin
        double top = fh[0] - badgeY - badgeH;
        if (px >= badgeX && px <= badgeX + badgeW && py >= top && py <= top + badgeH)
            UiHooks.openFromIndicator();
    }

    private void toggle() {
        hidden = !hidden;
        try {
            if (hidden) { HIDDEN.getParentFile().mkdirs(); HIDDEN.createNewFile(); }
            else HIDDEN.delete();
        } catch (Exception ignored) { }
    }

    private void draw(long window) throws Exception {
        int[] width = new int[1], height = new int[1], winW = new int[1], winH = new int[1];
        call(glfw, "glfwGetFramebufferSize", window, width, height);
        call(glfw, "glfwGetWindowSize", window, winW, winH);
        String text = !State.blocked ? "NOT BLOCKED"
                : State.level == Network.STRICT ? "STRICT PROTECTION"
                : State.level == Network.MODS ? "EXTENDED PROTECTION" : "TELEMETRY BLOCKED";
        if (menu) text = State.blocked ? "ZEROTELEMETRY SETTINGS" : "NOT BLOCKED - SETTINGS";
        int scale = guiScale(height[0], winH[0]);
        if ("compact".equals(indicatorSize)) scale = Math.max(1, scale - 1);
        else if ("large".equals(indicatorSize)) scale = Math.min(8, scale + 1);
        badgeScale = scale;
        badgeW = pixelWidth(text, scale);
        badgeH = 13 * scale;
        int margin = 5 * scale;
        boolean left = indicatorPosition.endsWith("left");
        boolean top = indicatorPosition.startsWith("top");
        badgeX = left ? margin : width[0] - badgeW - margin;
        badgeY = top ? height[0] - margin - badgeH : margin;
        panel(badgeX, badgeY, scale, text, State.blocked);
    }

    /** Uses Minecraft's real GUI scale, multiplied by the window's HiDPI framebuffer scale. */
    private int guiScale(int framebufferHeight, int windowHeight) {
        long now = System.currentTimeMillis();
        if (now < nextScalePoll) return cachedGuiScale;
        nextScalePoll = now + 500;
        try {
            ClassLoader loader = State.minecraftLoader;
            if (loader != null) {
                Class<?> minecraft = Class.forName("net.minecraft.client.Minecraft", true, loader);
                Object instance = find(minecraft, "getInstance", 0).invoke(null);
                Object window = find(instance.getClass(), "getWindow", 0).invoke(instance);
                Object value = find(window.getClass(), "getGuiScale", 0).invoke(window);
                double gui = ((Number) value).doubleValue();
                double hidpi = framebufferHeight / (double) Math.max(1, windowHeight);
                cachedGuiScale = Math.max(1, Math.min(8, (int) Math.round(gui * hidpi)));
                return cachedGuiScale;
            }
        } catch (Throwable ignored) { }
        cachedGuiScale = Math.max(1, Math.min(8, (int) Math.round(framebufferHeight / 540.0)));
        return cachedGuiScale;
    }

    private void toast(long window) throws Exception {
        int[] width = new int[1], height = new int[1];
        call(glfw, "glfwGetFramebufferSize", window, width, height);
        int s = Math.max(1, badgeScale);
        String text = "NEW SETTINGS SAVED";
        int w = pixelWidth(text, s), h = 13 * s;
        panel(width[0] - w - 5 * s, 5 * s, s, text, true);
    }

    private static int pixelWidth(String text, int scale) { return (text.length() * 6 + 7) * scale; }
    private static String setting(String name, String fallback) {
        try { return new String(Files.readAllBytes(new File(Installer.home(), name).toPath()), StandardCharsets.UTF_8).trim(); }
        catch (Exception e) { return fallback; }
    }

    /** Draws with scissored clears: no shaders or textures, and all changed state is restored. */
    private void panel(int x, int y, int s, String text, boolean good) throws Exception {
        int[] box = new int[4], mask = new int[4];
        float[] color = new float[4];
        call(gl, "glGetIntegerv", 0x0C10, box);
        call(gl, "glGetIntegerv", 0x0C23, mask);
        call(gl, "glGetFloatv", 0x0C22, color);
        boolean scissor = (Boolean) call(gl, "glIsEnabled", 0x0C11);
        int framebuffer = (Integer) call(gl, "glGetInteger", 0x8CA6);
        try {
            call(gl30, "glBindFramebuffer", 0x8CA9, 0);
            call(gl, "glColorMask", true, true, true, true);
            call(gl, "glEnable", 0x0C11);
            fill(x, y, pixelWidth(text, s), 13 * s, 0.055f, 0.065f, 0.085f);
            fill(x + 2 * s, y + 5 * s, 3 * s, 3 * s,
                    good ? 0.2f : 0.95f, good ? 0.9f : 0.2f, 0.2f);
            for (int i = 0; i < text.length(); i++) {
                int[] rows = Font.glyph(text.charAt(i));
                for (int row = 0; row < 7; row++) for (int col = 0; col < 5; col++)
                    if ((rows[row] & (16 >> col)) != 0)
                        fill(x + (7 + i * 6 + col) * s, y + (9 - row) * s, s, s, 1f, 1f, 1f);
            }
        } finally {
            call(gl30, "glBindFramebuffer", 0x8CA9, framebuffer);
            call(gl, "glScissor", box[0], box[1], box[2], box[3]);
            call(gl, "glClearColor", color[0], color[1], color[2], color[3]);
            call(gl, "glColorMask", mask[0] != 0, mask[1] != 0, mask[2] != 0, mask[3] != 0);
            if (!scissor) call(gl, "glDisable", 0x0C11);
        }
    }

    private void fill(int x, int y, int w, int h, float r, float g, float b) throws Exception {
        call(gl, "glScissor", x, y, w, h);
        call(gl, "glClearColor", r, g, b, 1f);
        call(gl, "glClear", 0x4000);
    }

    private final java.util.Map<String, Method> cache = new java.util.HashMap<>();
    private Method find(Class<?> type, String name, int count) throws NoSuchMethodException {
        for (Method m : type.getMethods()) if (m.getName().equals(name) && m.getParameterCount() == count) return m;
        for (Class<?> c = type; c != null; c = c.getSuperclass())
            for (Method m : c.getDeclaredMethods()) if (m.getName().equals(name) && m.getParameterCount() == count) { m.setAccessible(true); return m; }
        throw new NoSuchMethodException(name);
    }
    private Object call(Class<?> type, String name, Object... args) throws Exception {
        String key = type.getName() + "#" + name + "/" + args.length;
        Method method = cache.get(key);
        if (method == null) {
            search: for (Method m : type.getMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
                Class<?>[] p = m.getParameterTypes();
                for (int i = 0; i < p.length; i++) {
                    Class<?> a = args[i].getClass();
                    Class<?> want = p[i] == int.class ? Integer.class : p[i] == long.class ? Long.class
                            : p[i] == float.class ? Float.class : p[i] == double.class ? Double.class
                            : p[i] == boolean.class ? Boolean.class : p[i];
                    if (!want.isAssignableFrom(a)) continue search;
                }
                method = m; break;
            }
            if (method == null) throw new NoSuchMethodException(name);
            cache.put(key, method);
        }
        return method.invoke(null, args);
    }
}
