package zt;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import zt.asm.ClassWriter;
import zt.asm.Opcodes;
import zt.asm.Type;

/**
 * Version-tolerant bridge between the agent and Minecraft's named client GUI.
 * No Minecraft classes are linked at compile time; they are resolved from the
 * active game class loader only after that loader has started the client.
 */
public final class UiHooks {
    private static volatile Object currentScreen;
    private static final Map<Object, Object> ourButtons = new WeakHashMap<>();
    private static volatile int page;
    private static volatile String status = "";
    private static volatile Update.Release availableRelease;
    private static volatile boolean updateBusy;
    private static volatile boolean updateInstalled;
    private static volatile boolean restartRequired;
    private static volatile Class<?> generatedScreen;
    private static volatile ClassLoader generatedLoader;
    private static volatile String lastScreenType;
    private static final AtomicBoolean optionsHookWarned = new AtomicBoolean();
    /** Prevents overlapping requests from creating stacked settings screens. */
    private static final AtomicBoolean settingsOpenRequest = new AtomicBoolean();
    private static volatile List<String> cachedActivity = Collections.emptyList();
    private static volatile long activityReadAt;
    private static final String SCREEN_NAME = "net.minecraft.client.gui.screens.ZeroTelemetrySettingsScreen";
    private static final String[] PAGES = {"Protection", "Indicator", "Activity", "Updates", "About"};

    private UiHooks() { }

    /** Fail-open entry point injected at entry to Minecraft.setScreen. UI failures must never crash gameplay. */
    public static void screenChangedSafe(Object screen) {
        try {
            screenChanged(screen);
        } catch (Throwable failure) {
            try { Diag.add("Non-fatal screen-transition hook error: " + rootMessage(failure)); }
            catch (Throwable ignored) { }
        }
    }

    /** Records the incoming screen before Minecraft performs its normal transition. */
    public static void screenChanged(Object screen) {
        String previousType = lastScreenType;
        Object previousScreen = currentScreen;
        currentScreen = screen;
        if (screen == null) {
            if (lastScreenType != null) Diag.add("Minecraft screen changed to null (returning to no active screen).");
            lastScreenType = null;
            return;
        }
        State.minecraftLoader = screen.getClass().getClassLoader();
        String type = screen.getClass().getName();
        if (!type.equals(previousType)) {
            Diag.add("Observed Minecraft screen transition: " + type);
            // In 1.21.1, frg is OptionsScreen and fof is TitleScreen. Capture
            // the caller that sends the client back to the title screen so we
            // can diagnose why Options is being left immediately.
            if (isOptionsType(previousType) && isTitleType(type)) {
                Diag.add("OptionsScreen -> TitleScreen transition caller: " + transitionCallers());
            }
            lastScreenType = type;
        }
    }

    private static boolean isOptionsType(String type) {
        return type != null && (type.equals(Names.current.type(Names.OPTIONS))
                || type.equals(Names.current.type(Names.OPTIONS_OLD)) || type.endsWith(".OptionsScreen"));
    }

    private static boolean isTitleType(String type) {
        return type != null && (type.equals(Names.current.type("net.minecraft.client.gui.screens.TitleScreen"))
                || type.endsWith(".TitleScreen"));
    }

    private static String transitionCallers() {
        StackTraceElement[] stack = new Throwable().getStackTrace();
        StringBuilder result = new StringBuilder();
        int added = 0;
        for (int i = 0; i < stack.length && added < 7; i++) {
            String owner = stack[i].getClassName();
            if (owner.startsWith("zt.") || owner.startsWith("java.lang.Thread")) continue;
            if (result.length() > 0) result.append(" <- ");
            result.append(owner).append('.').append(stack[i].getMethodName());
            added++;
        }
        return result.toString();
    }

    private static boolean isOptionsScreen(Object screen) {
        for (Class<?> type = screen.getClass(); type != null; type = type.getSuperclass())
            if (isOptionsType(type.getName()) || type.getName().equals("net.minecraft.client.gui.screen.option.OptionsScreen"))
                return true;
        return false;
    }

    private static long menuSince;

    /** Called after Screen.init(Minecraft,width,height) finishes on first display. */
    public static void optionsInitialized(Object screen) {
        currentScreen = screen;
        addMenuBadge(screen);
        layoutOptionsScreen(screen, false);
    }

    /**
     * The drawn badge needs OpenGL through GLFW. If it has never appeared (Vulkan, SDL), put a small
     * ordinary button on the title and pause screens instead. It works with any renderer.
     */
    private static void addMenuBadge(Object screen) {
        try {
            if (State.badgeDrawn || screen == null || new File(Installer.home(), "hide-indicator").exists()) return;
            String type = screen.getClass().getName();
            if (!isTitleType(type) && !type.equals(Names.current.type("net.minecraft.client.gui.screens.PauseScreen"))) return;
            if (ourButton(screen) != null) return;
            // The title screen can be open before the badge's first frame, so give the badge a moment.
            if (menuSince == 0) menuSince = System.currentTimeMillis();
            if (System.currentTimeMillis() - menuSince < Long.getLong("zerotelemetry.badgeWait", 5000)) return;
            String text = State.blocked ? "ZeroTelemetry: on" : "ZeroTelemetry: NOT on";
            String position = readSetting("indicator-position", "top-right");
            int width = 110, height = 20;
            int x = position.endsWith("left") ? 4 : intField(screen, "width", 320) - width - 4;
            int y = position.startsWith("bottom") ? intField(screen, "height", 240) - height - 14 : 4;
            addButton(screen, text, x, y, width, height, () -> openSettings(screen));
            Compat.step("Indicator", "shown as a menu button");
        } catch (Throwable failure) {
            Compat.step("Indicator", "menu button failed (" + rootMessage(failure) + ")");
        }
    }

    /** Called after OptionsScreen.repositionElements() on window resize. */
    public static void optionsRepositioned(Object screen) {
        layoutOptionsScreen(screen, true);
    }

    /**
     * Adds the native entry on first display, then moves the existing widget
     * after OptionsScreen's own responsive layout pass. Minecraft 1.21.1 does
     * not rebuild OptionsScreen children on resize: it calls repositionElements.
     */
    private static void layoutOptionsScreen(Object screen, boolean repositionExisting) {
        if (screen == null || !isOptionsScreen(screen)) return;
        try {
            State.minecraftLoader = screen.getClass().getClassLoader();
            Object active = currentScreen;
            if (active != null && active != screen) {
                Diag.add("Skipped Options button layout: OptionsScreen is no longer active (active="
                        + active.getClass().getName() + ").");
                return;
            }

            Object entryWidget = ourButton(screen);
            if (entryWidget == null) entryWidget = findButtonWidget(screen, "ZeroTelemetry Settings");
            if (entryWidget != null && !repositionExisting) {
                State.optionsButtonInstalled = true;
                return;
            }

            int screenWidth = intField(screen, "width", 320);
            int screenHeight = intField(screen, "height", 240);
            Object doneWidget = findDoneWidget(screen);
            int[] done = doneWidget == null ? null : widgetBounds(doneWidget);
            int x, y, width, height;
            String layoutMode;
            if (done != null && done[2] > 0 && done[3] > 0) {
                height = done[3];
                width = done[2];
                x = done[0];
                y = done[1] - height - 6;

                if (y >= 4 && !overlapsWidgets(screen, x, y, width, height, doneWidget)) {
                    layoutMode = "above-done";
                } else {
                    int gap = 6;
                    int maxPairWidth = (screenWidth - 16 - gap) / 2;
                    int pairButtonWidth = Math.min(width, maxPairWidth);
                    if (pairButtonWidth >= 100) {
                        int pairWidth = pairButtonWidth * 2 + gap;
                        x = Math.max(4, (screenWidth - pairWidth) / 2);
                        y = done[1];
                        width = pairButtonWidth;
                        height = done[3];
                        setWidgetBounds(doneWidget, x + pairButtonWidth + gap, y, pairButtonWidth, height);
                        layoutMode = "shared-done-row";
                    } else {
                        width = Math.max(100, screenWidth - 16);
                        x = Math.max(4, (screenWidth - width) / 2);
                        y = Math.max(4, done[1] - height - 6);
                        layoutMode = "compact-footer-fallback";
                    }
                }
            } else {
                width = Math.max(120, Math.min(200, screenWidth - 16));
                height = 20;
                x = Math.max(4, (screenWidth - width) / 2);
                y = Math.max(4, screenHeight - height - 34);
                if (overlapsWidgets(screen, x, y, width, height, entryWidget))
                    y = Math.max(4, screenHeight - height - 8);
                layoutMode = "centered-fallback";
            }

            Diag.add("Options layout: mode=" + layoutMode + ", screen=" + screenWidth + "x" + screenHeight
                    + ", Done=" + (done == null ? "not-found" : Arrays.toString(done))
                    + ", ZeroTelemetry=" + x + "," + y + "," + width + "," + height + ".");
            if (entryWidget == null) {
                addButton(screen, "ZeroTelemetry Settings", x, y, width, height, () -> openSettings(screen));
                Diag.add("Added native ZeroTelemetry Settings button to OptionsScreen ("
                        + screen.getClass().getName() + ", layout=" + layoutMode + ").");
            } else {
                setWidgetBounds(entryWidget, x, y, width, height);
                Diag.add("Repositioned native ZeroTelemetry Settings button after OptionsScreen resize (layout="
                        + layoutMode + ").");
            }
            State.optionsButtonInstalled = true;
            Compat.step("Built-in settings screen", "button added to Options");
        } catch (Throwable failure) {
            Compat.step("Built-in settings screen", "Options button failed (" + rootMessage(failure) + "); click the badge for the settings window");
            if (optionsHookWarned.compareAndSet(false, true))
                Diag.add("Could not add/reposition Options button: " + rootMessage(failure));
        }
    }

    private static Object laidOut;
    private static String layout = "";

    /** One look at the open screen, on the game's own thread. */
    static void tick(Object minecraft) {
        try {
            Object screen = openScreen(minecraft);
            if (screen != currentScreen) screenChanged(screen);
            if (screen == null) return;
            if (!isOptionsScreen(screen)) {
                addMenuBadge(screen);
                return;
            }
            // Lay out again only when the game has changed something, such as after a resize.
            if (screen == laidOut && ourButton(screen) != null && layout.equals(describe(screen))) return;
            layoutOptionsScreen(screen, true);
            laidOut = screen;
            layout = describe(screen);
        } catch (Throwable failure) {
            Compat.step("Screen watcher", "failed (" + rootMessage(failure) + ")");
        }
    }

    private static String describe(Object screen) {
        Object done = findDoneWidget(screen);
        return intField(screen, "width", 0) + "x" + intField(screen, "height", 0) + Arrays.toString(widgetBounds(done));
    }

    /** The open screen, found by name or, failing that, as the one field of type Screen. */
    private static Object openScreen(Object minecraft) throws Exception {
        ClassLoader loader = minecraft.getClass().getClassLoader();
        Class<?> screenType = resolveClass(loader, Names.SCREEN);
        Field field = fieldOfType(minecraft.getClass(), screenType);
        if (field != null) return field.get(minecraft);
        // 26.2 moved the screen into Minecraft.gui.
        Field gui = fieldOfType(minecraft.getClass(), resolveClass(loader, Names.GUI));
        Object holder = gui == null ? null : gui.get(minecraft);
        if (holder == null) return null;
        field = fieldOfType(holder.getClass(), screenType);
        if (field == null) throw new NoSuchFieldException("no field holds the open screen");
        return field.get(holder);
    }

    private static Field fieldOfType(Class<?> owner, Class<?> type) {
        for (Class<?> c = owner; c != null; c = c.getSuperclass())
            for (Field f : c.getDeclaredFields())
                if (f.getType() == type && !Modifier.isStatic(f.getModifiers())) {
                    f.setAccessible(true);
                    return f;
                }
        return null;
    }

    /** True while the generated settings screen is active or being opened. */
    public static boolean isSettingsOpen() {
        return settingsOpenRequest.get() || isSettingsScreen(currentScreen);
    }

    private static boolean isSettingsScreen(Object screen) {
        if (screen == null) return false;
        Class<?> generated = generatedScreen;
        if (generated != null && generated.isInstance(screen)) return true;
        // Also handle the brief initialization window before generatedScreen is
        // published, and retain compatibility if the screen class is reloaded.
        return "ZeroTelemetrySettingsScreen".equals(screen.getClass().getSimpleName());
    }

    /** Opens the native settings screen from the HUD indicator, but never stacks it. */
    public static void openFromIndicator() {
        if (isSettingsOpen()) return;
        openSettings(currentScreen);
    }

    private static void openSettings(Object parent) {
        // The HUD indicator remains visible on the settings screen. Ignore rapid
        // repeat activation instead of making the current settings screen its own
        // parent and creating a second screen that requires another Done click.
        if (!settingsOpenRequest.compareAndSet(false, true)) return;
        try {
            ClassLoader loader = parent != null ? parent.getClass().getClassLoader() : State.minecraftLoader;
            if (loader == null) throw new IllegalStateException("Minecraft client class loader is not available yet");
            if (!Names.current.usable) throw new IllegalStateException("no name table for this version");
            Class<?> screenBase = resolveClass(loader, "net.minecraft.client.gui.screens.Screen");
            Class<?> componentType = resolveClass(loader, "net.minecraft.network.chat.Component");
            if (parent != null && !screenBase.isInstance(parent)) parent = null;
            Class<?> screenType = makeSettingsScreen(loader);
            Object component = literal(loader, "ZeroTelemetry Settings");
            Constructor<?> ctor = screenType.getConstructor(componentType, screenBase);
            Object screen = ctor.newInstance(component, parent);
            showScreen(minecraftInstance(loader), screen);
            Compat.step("Settings screen", "opened");
            Diag.add("Opened native ZeroTelemetry settings screen (runtime: " + screenBase.getName() + ").");
        } catch (Throwable failure) {
            Agent.log("Could not open in-game settings: " + rootMessage(failure));
            Compat.step("Settings screen", "failed (" + rootMessage(failure) + "); opened the settings window instead");
            External.open();
        } finally {
            settingsOpenRequest.set(false);
        }
    }

    private static Class<?> makeSettingsScreen(ClassLoader loader) throws Exception {
        if (generatedScreen != null && generatedLoader == loader) return generatedScreen;
        synchronized (UiHooks.class) {
            if (generatedScreen != null && generatedLoader == loader) return generatedScreen;
            Class<?> screen = resolveClass(loader, "net.minecraft.client.gui.screens.Screen");
            String screenInternal = Type.getInternalName(screen);
            String packagePrefix = screenInternal.indexOf('/') >= 0
                    ? screenInternal.substring(0, screenInternal.lastIndexOf('/') + 1) : "";
            String internal = packagePrefix + "ZeroTelemetrySettingsScreen";
            String binaryName = internal.replace('/', '.');
            try {
                generatedScreen = Class.forName(binaryName, false, loader);
                generatedLoader = loader;
                return generatedScreen;
            } catch (ClassNotFoundException absent) {
                // Define the subclass in Screen's actual runtime package. In official
                // obfuscated 1.21.1 that package is the unnamed package (class fod).
            }
            Class<?> component = resolveClass(loader, "net.minecraft.network.chat.Component");
            Class<?> graphics = graphicsClass(loader);
            String screenDesc = Type.getDescriptor(screen);
            String componentDesc = Type.getDescriptor(component);
            String graphicsDesc = Type.getDescriptor(graphics);
            String superName = Type.getInternalName(screen);
            ClassWriter cw = new ClassWriter(0);
            cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, internal, null, superName, null);
            cw.visitField(Opcodes.ACC_PRIVATE, "ztParent", screenDesc, null, null).visitEnd();

            zt.asm.MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>",
                    "(" + componentDesc + screenDesc + ")V", null, null);
            mv.visitCode();
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitVarInsn(Opcodes.ALOAD, 1);
            mv.visitMethodInsn(Opcodes.INVOKESPECIAL, superName, "<init>", "(" + componentDesc + ")V", false);
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitVarInsn(Opcodes.ALOAD, 2);
            mv.visitFieldInsn(Opcodes.PUTFIELD, internal, "ztParent", screenDesc);
            mv.visitInsn(Opcodes.RETURN);
            mv.visitMaxs(2, 3);
            mv.visitEnd();

            Names names = Names.current;
            String graphicsName = component == null ? "" : graphics.getName();
            String initName = names.method(Names.SCREEN, "init", "");
            // 26.x renamed render to extractRenderState.
            boolean graphicsOnly = hasMethod(screen, "extractRenderState", graphics, 1);
            String renderName = graphicsOnly || hasMethod(screen, "extractRenderState", graphics, 4) ? "extractRenderState"
                    : names.method(Names.SCREEN, "render", (graphicsName.equals(names.type(Names.GRAPHICS))
                            ? Names.GRAPHICS : "com.mojang.blaze3d.vertex.PoseStack") + ",int,int,float");
            String closeName = names.method(Names.SCREEN, "onClose", "");
            // Up to 1.20.1 a screen has to draw its own background.
            String background = null;
            for (String alias : names.aliases(screen, "renderBackground", 1))
                if (background == null && hasMethod(screen, alias, graphics, 1)) background = alias;

            mv = cw.visitMethod(Opcodes.ACC_PROTECTED, initName, "()V", null, null);
            mv.visitCode();
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/System", "getProperties", "()Ljava/util/Properties;", false);
            mv.visitLdcInsn("zerotelemetry.ui.init");
            mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/util/Properties", "get", "(Ljava/lang/Object;)Ljava/lang/Object;", false);
            mv.visitTypeInsn(Opcodes.CHECKCAST, "java/util/function/Consumer");
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/function/Consumer", "accept", "(Ljava/lang/Object;)V", true);
            mv.visitInsn(Opcodes.RETURN);
            mv.visitMaxs(3, 1);
            mv.visitEnd();

            String renderDesc = "(" + graphicsDesc + (graphicsOnly ? "" : "IIF") + ")V";
            mv = cw.visitMethod(Opcodes.ACC_PUBLIC, renderName, renderDesc, null, null);
            mv.visitCode();
            if (background != null) {
                mv.visitVarInsn(Opcodes.ALOAD, 0);
                mv.visitVarInsn(Opcodes.ALOAD, 1);
                mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, superName, background, "(" + graphicsDesc + ")V", false);
            }
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitVarInsn(Opcodes.ALOAD, 1);
            if (!graphicsOnly) {
                mv.visitVarInsn(Opcodes.ILOAD, 2);
                mv.visitVarInsn(Opcodes.ILOAD, 3);
                mv.visitVarInsn(Opcodes.FLOAD, 4);
            }
            mv.visitMethodInsn(Opcodes.INVOKESPECIAL, superName, renderName, renderDesc, false);
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/System", "getProperties", "()Ljava/util/Properties;", false);
            mv.visitLdcInsn("zerotelemetry.ui.render");
            mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/util/Properties", "get", "(Ljava/lang/Object;)Ljava/lang/Object;", false);
            mv.visitTypeInsn(Opcodes.CHECKCAST, "java/util/function/Consumer");
            mv.visitInsn(Opcodes.ICONST_2);
            mv.visitTypeInsn(Opcodes.ANEWARRAY, "java/lang/Object");
            mv.visitInsn(Opcodes.DUP); mv.visitInsn(Opcodes.ICONST_0); mv.visitVarInsn(Opcodes.ALOAD, 0); mv.visitInsn(Opcodes.AASTORE);
            mv.visitInsn(Opcodes.DUP); mv.visitInsn(Opcodes.ICONST_1); mv.visitVarInsn(Opcodes.ALOAD, 1); mv.visitInsn(Opcodes.AASTORE);
            mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/function/Consumer", "accept", "(Ljava/lang/Object;)V", true);
            mv.visitInsn(Opcodes.RETURN);
            mv.visitMaxs(6, graphicsOnly ? 2 : 5);
            mv.visitEnd();

            mv = cw.visitMethod(Opcodes.ACC_PUBLIC, closeName, "()V", null, null);
            mv.visitCode();
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/System", "getProperties", "()Ljava/util/Properties;", false);
            mv.visitLdcInsn("zerotelemetry.ui.close");
            mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/util/Properties", "get", "(Ljava/lang/Object;)Ljava/lang/Object;", false);
            mv.visitTypeInsn(Opcodes.CHECKCAST, "java/util/function/Consumer");
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/function/Consumer", "accept", "(Ljava/lang/Object;)V", true);
            mv.visitInsn(Opcodes.RETURN);
            mv.visitMaxs(3, 1);
            mv.visitEnd();
            cw.visitEnd();

            // Keep the installer JAR Java 8-loadable. The in-game UI hook runs in
            // Minecraft's Java 17+ process, so resolve the Java 9+ class-definition
            // APIs reflectively instead of linking them into the class file.
            Method privateLookupIn = MethodHandles.class.getMethod(
                    "privateLookupIn", Class.class, MethodHandles.Lookup.class);
            Object lookup = privateLookupIn.invoke(null, screen, MethodHandles.lookup());
            Method defineClass = MethodHandles.Lookup.class.getMethod("defineClass", byte[].class);
            generatedScreen = (Class<?>) defineClass.invoke(lookup, (Object) cw.toByteArray());
            generatedLoader = loader;
            return generatedScreen;
        }
    }

    /** Called by the generated Screen.init(). */
    public static void init(Object screen) {
        try {
            ClassLoader loader = screen.getClass().getClassLoader();
            int width = intField(screen, "width", 320);
            int[] baseWidths = {78, 72, 66, 62, 54};
            int gap = 4;
            int baseTotal = 0;
            for (int value : baseWidths) baseTotal += value;
            int available = Math.max(160, width - 24);
            double factor = Math.min(1.0, (available - gap * (PAGES.length - 1)) / (double) baseTotal);
            int[] widths = new int[baseWidths.length];
            int total = gap * (PAGES.length - 1);
            for (int i = 0; i < baseWidths.length; i++) {
                widths[i] = Math.max(30, (int) Math.floor(baseWidths[i] * factor));
                total += widths[i];
            }
            int x = Math.max(8, (width - total) / 2);
            int y = 38;
            for (int i = 0; i < PAGES.length; i++) {
                final int target = i;
                addButton(screen, PAGES[i], x, y, widths[i], 20, () -> {
                    page = target;
                    openSettings(parentOf(screen));
                });
                x += widths[i] + gap;
            }
            int center = width / 2;
            switch (page) {
                case 0:
                    addButton(screen, "Standard", center - 140, 94, 90, 22, () -> setLevel(Network.MINECRAFT));
                    addButton(screen, "Extended", center - 45, 94, 90, 22, () -> setLevel(Network.MODS));
                    addButton(screen, "Strict", center + 50, 94, 90, 22, () -> setLevel(Network.STRICT));
                    break;
                case 1:
                    addButton(screen, "Toggle indicator visibility", center - 150, 94, 300, 22, UiHooks::toggleIndicator);
                    addButton(screen, "Change indicator position", center - 150, 122, 300, 22, UiHooks::cyclePosition);
                    addButton(screen, "Change indicator size", center - 150, 150, 300, 22, UiHooks::cycleSize);
                    break;
                case 2:
                    // This page reads the current session log on every render; no refresh action is needed.
                    break;
                case 3:
                    addButton(screen, "Check for updates", center - 150, 104, 300, 22, UiHooks::checkUpdates);
                    addButton(screen, "Update now", center - 150, 132, 300, 22, UiHooks::applyUpdate);
                    addButton(screen, "Close Minecraft now", center - 150, 160, 300, 22, UiHooks::requestClose);
                    break;
                case 4:
                    addButton(screen, "Open diagnostics folder", center - 150, 182, 148, 20, UiHooks::openDiagnostics);
                    addButton(screen, "GitHub", center + 2, 182, 148, 20, UiHooks::openProjectPage);
                    break;
                default: page = 0; init(screen); return;
            }
            addButton(screen, "Done", center - 100, Math.max(180, intField(screen, "height", 240) - 34),
                    200, 20, () -> close(screen));
        } catch (Throwable failure) {
            Agent.log("Could not initialize in-game settings: " + rootMessage(failure));
        }
    }

    /** Consumer bridge used by the generated Screen so Minecraft's loader need not resolve zt classes. */
    public static void renderArgs(Object[] args) {
        if (args == null || args.length != 2) return;
        render(args[0], args[1], 0, 0, 0);
    }

    /** Extra text is drawn with Minecraft's own font and GuiGraphics. */
    public static void render(Object screen, Object graphics, int mouseX, int mouseY, float partialTick) {
        try {
            ClassLoader loader = screen.getClass().getClassLoader();
            Object font;
            try { font = findField(screen.getClass(), "font").get(screen); }
            catch (NoSuchFieldException olderFixtureOrLayout) {
                Object minecraft = minecraftInstance(loader);
                font = findField(minecraft.getClass(), "font").get(minecraft);
            }
            int width = intField(screen, "width", 320);
            // Since 1.21.6 a colour without an alpha byte is invisible.
            int white = 0xFFFFFFFF, muted = 0xFFB8B8B8, green = 0xFF55FF77, amber = 0xFFFFCC55;
            drawLogo(graphics, font, width);
            switch (page) {
                case 0:
                    drawCentered(graphics, font, "Choose what ZeroTelemetry blocks. Minecraft telemetry stays blocked on every level.", width, 68, muted);
                    drawCentered(graphics, font, "Saved level: " + levelName(Network.level()), width, 132, white);
                    drawCentered(graphics, font, "A protection-level change requires a Minecraft restart.", width, 153, amber);
                    drawCentered(graphics, font, status, width, 178, status.startsWith("Saved") ? green : white);
                    break;
                case 1:
                    drawCentered(graphics, font, "Show or hide the HUD indicator, move it, or change its size.", width, 68, muted);
                    drawCentered(graphics, font, "Visibility: " + (new File(Installer.home(), "hide-indicator").exists() ? "Hidden" : "Visible"), width, 184, white);
                    drawCentered(graphics, font, "Position: " + positionName(), width, 199, white);
                    drawCentered(graphics, font, "Size: " + sizeName(), width, 214, white);
                    drawCentered(graphics, font, status, width, 233, status.startsWith("Saved") ? green : white);
                    break;
                case 2:
                    drawCentered(graphics, font, "Live activity from this Minecraft process (this computer only):", width, 68, muted);
                    List<String> lines = activityTail();
                    int y = 91;
                    if (lines.isEmpty()) drawCentered(graphics, font, "No activity recorded yet.", width, y, white);
                    else for (String line : lines) { drawCentered(graphics, font, clip(line, 84), width, y, white); y += 14; }
                    drawCentered(graphics, font, "Connection refusals are listed when Extended or Strict blocks them.", width, Math.max(y + 6, 245), muted);
                    break;
                case 3:
                    drawCentered(graphics, font, "Installed version: " + Update.VERSION, width, 68, white);
                    drawCentered(graphics, font, updateStatus(), width, 84, updateInstalled ? green : muted);
                    drawCentered(graphics, font, "After an update, close Minecraft and quit the launcher before reopening.", width, 205, amber);
                    break;
                case 4:
                    drawCentered(graphics, font, "ZeroTelemetry " + Update.VERSION, width, 68, white);
                    drawCentered(graphics, font, "Telemetry: " + (State.seen && State.blocked ? "BLOCKED" : "Not confirmed"), width, 88, State.blocked ? green : amber);
                    drawCentered(graphics, font, "Options integration: " + (State.optionsButtonInstalled ? "Active" : State.optionsScreenPatched ? "Hook installed; open Options" : "Waiting for supported menu"), width, 106, State.optionsButtonInstalled ? green : amber);
                    drawCentered(graphics, font, "Game class loader: " + (State.minecraftLoader == null ? "Not detected" : State.minecraftLoader.getClass().getSimpleName()), width, 124, muted);
                    drawCentered(graphics, font, "Diagnostics: " + clip(Diag.file().getAbsolutePath(), 78), width, 142, muted);
                    drawCentered(graphics, font, aboutNote.isEmpty() ? "Java Edition only. Not a firewall; mods can use other paths." : aboutNote, width, 166, muted);
                    break;
            }
        } catch (Throwable failure) {
            try { Diag.add("Settings text rendering failed (non-fatal): " + rootMessage(failure)); }
            catch (Throwable ignored) { }
        }
    }

    public static void close(Object screen) {
        try {
            Object parent = parentOf(screen);
            showScreen(minecraftInstance(screen.getClass().getClassLoader()), parent);
        } catch (Throwable failure) { Agent.log("Could not close settings screen: " + rootMessage(failure)); }
    }

    private static Object parentOf(Object screen) {
        try { Field f = screen.getClass().getDeclaredField("ztParent"); f.setAccessible(true); return f.get(screen); }
        catch (Exception ignored) { return null; }
    }

    private static void setLevel(int level) {
        try {
            Files.createDirectories(Installer.home().toPath());
            Files.write(Network.file().toPath(), String.valueOf(level).getBytes(StandardCharsets.UTF_8));
            restartRequired = level != State.level;
            status = restartRequired ? "Saved. Restart Minecraft to activate this protection level." : "Saved. This level is already active.";
            Signals.touch(Signals.saved());
        } catch (IOException e) { status = "Could not save: " + e.getMessage(); }
    }

    private static void toggleIndicator() {
        try {
            File flag = new File(Installer.home(), "hide-indicator");
            if (flag.exists()) Files.delete(flag.toPath()); else Files.createFile(flag.toPath());
            status = "Saved. Indicator setting applied immediately.";
            Signals.touch(Signals.saved());
        } catch (IOException e) { status = "Could not save: " + e.getMessage(); }
    }

    private static void cyclePosition() {
        String[] values = {"top-right", "top-left", "bottom-right", "bottom-left"};
        try {
            String current = readSetting("indicator-position", values[0]);
            int next = (Arrays.asList(values).indexOf(current) + 1) % values.length;
            writeSetting("indicator-position", values[next]);
            status = "Saved. Indicator position updated.";
            Signals.touch(Signals.saved());
        } catch (IOException e) { status = "Could not save: " + e.getMessage(); }
    }

    private static void cycleSize() {
        String[] values = {"auto", "compact", "large"};
        try {
            String current = readSetting("indicator-size", values[0]);
            int next = (Arrays.asList(values).indexOf(current) + 1) % values.length;
            writeSetting("indicator-size", values[next]);
            status = "Saved. Indicator size updated.";
            Signals.touch(Signals.saved());
        } catch (IOException e) { status = "Could not save: " + e.getMessage(); }
    }

    public static void checkForUpdateAtStartup() {
        if (Update.configured() && new File(Installer.home(), "check-updates").exists()) checkUpdates();
    }

    private static void checkUpdates() {
        if (!Update.configured()) { status = "Update feed is not configured in this development build."; return; }
        if (updateBusy) return;
        updateBusy = true; status = "Checking for updates...";
        new Thread(() -> {
            try {
                availableRelease = Update.check();
                status = availableRelease == null ? "You are up to date." : "Version " + availableRelease.version + " is available.";
            } catch (Exception e) { status = "Update check failed: " + e.getMessage(); }
            finally { updateBusy = false; }
        }, "ZeroTelemetry-update-check").start();
    }

    private static void applyUpdate() {
        if (!Update.configured()) { status = "Update feed is not configured in this development build."; return; }
        if (availableRelease == null || updateBusy) { status = "Check for updates first."; return; }
        updateBusy = true; status = "Downloading and verifying update...";
        new Thread(() -> {
            try {
                Update.apply(availableRelease);
                updateInstalled = true;
                status = "Updated to " + availableRelease.version + ". Restart Minecraft and the launcher.";
                Signals.touch(Signals.saved());
            } catch (Exception e) { status = "Update failed: " + e.getMessage(); }
            finally { updateBusy = false; }
        }, "ZeroTelemetry-update-install").start();
    }

    private static void requestClose() {
        if (!updateInstalled) { status = "Close Minecraft after installing an update."; return; }
        Signals.touch(Signals.quit());
        status = "Closing Minecraft. Quit the launcher too, then reopen it.";
    }

    static final String PROJECT_PAGE = "https://github.com/PinkSaltDev/ZeroTelemetry";
    private static volatile String aboutNote = "";

    private static void openDiagnostics() {
        aboutNote = openOutside(Installer.home().getAbsolutePath()) ? "Opened the diagnostics folder."
                : "Could not open it. The folder is shown above.";
    }

    private static void openProjectPage() {
        aboutNote = openOutside(PROJECT_PAGE) ? "Opened in your browser." : clip(PROJECT_PAGE, 80);
    }

    /** Asks the operating system to open it. Java's Desktop class is switched off inside Minecraft. */
    private static boolean openOutside(String target) {
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        String[] command = os.startsWith("windows") ? new String[]{"rundll32", "url.dll,FileProtocolHandler", target}
                : new String[]{os.startsWith("mac") ? "open" : "xdg-open", target};
        try {
            new ProcessBuilder(command).start();
            return true;
        } catch (IOException e) {
            Diag.add("Could not open " + target + ": " + e.getMessage());
            return false;
        }
    }

    private static Method logoFill;
    private static Class<?> logoFillFor;

    /** The wordmark at the top of the settings screen, or plain text if rectangles cannot be drawn. */
    private static void drawLogo(Object graphics, Object font, int screenWidth) {
        try {
            if (logoFillFor != graphics.getClass()) {
                logoFill = findFill(graphics);
                logoFillFor = graphics.getClass();
            }
            if (logoFill != null && screenWidth >= Logo.WIDTH + 8) {
                int left = (screenWidth - Logo.WIDTH) / 2, top = 14;
                boolean legacy = Modifier.isStatic(logoFill.getModifiers());
                for (int[] r : Logo.rectangles()) {
                    if (legacy) logoFill.invoke(null, graphics, left + r[0], top + r[1], left + r[2], top + r[3], r[4]);
                    else logoFill.invoke(graphics, left + r[0], top + r[1], left + r[2], top + r[3], r[4]);
                }
                return;
            }
        } catch (Throwable failure) {
            logoFill = null;
            Compat.step("Logo", "not drawn (" + rootMessage(failure) + ")");
        }
        drawCentered(graphics, font, "ZeroTelemetry", screenWidth, 18, 0xFFFF5555);
    }

    /** fill(x1, y1, x2, y2, colour): on the graphics object, or before 1.20 a static one on GuiComponent. */
    private static Method findFill(Object graphics) throws ClassNotFoundException {
        Class<?> owner = graphics.getClass();
        int parameters = 5;
        if (owner.getSimpleName().equals("PoseStack")
                || owner.getName().equals(Names.current.type("com.mojang.blaze3d.vertex.PoseStack"))) {
            owner = resolveClass(owner.getClassLoader(), "net.minecraft.client.gui.GuiComponent");
            parameters = 6;
        }
        Set<String> names = Names.current.aliases(owner, "fill", parameters);
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            next:
            for (Method m : c.getDeclaredMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (p.length != parameters || m.getReturnType() != void.class || !names.contains(m.getName())
                        || Modifier.isStatic(m.getModifiers()) != (parameters == 6)) continue;
                for (int i = parameters - 5; i < parameters; i++) if (p[i] != int.class) continue next;
                if (parameters == 6 && !p[0].isInstance(graphics)) continue;
                m.setAccessible(true);
                return m;
            }
        }
        return null;
    }

    private static String updateStatus() {
        if (status != null && !status.isEmpty()) return status;
        if (!Update.configured()) return "Update feed is not configured in this development build.";
        return "Select Check for updates to look for a signed release.";
    }

    private static String levelName(int level) {
        return level == Network.STRICT ? "Strict" : level == Network.MODS ? "Extended" : "Standard";
    }
    private static String readSetting(String name, String fallback) {
        try { return new String(Files.readAllBytes(new File(Installer.home(), name).toPath()), StandardCharsets.UTF_8).trim(); }
        catch (Exception e) { return fallback; }
    }
    private static void writeSetting(String name, String value) throws IOException {
        Files.createDirectories(Installer.home().toPath());
        Files.write(new File(Installer.home(), name).toPath(), value.getBytes(StandardCharsets.UTF_8));
    }
    private static String positionName() { return readSetting("indicator-position", "top-right").replace('-', ' '); }
    private static String sizeName() { return readSetting("indicator-size", "auto"); }

    /**
     * Uses GuiGraphics.drawCenteredString directly. On 1.21.1 the official
     * obfuscated overload is fhz.a(fhx,String,int,int,int). Passing a precomputed
     * left edge to that centered overload caused the text to be centered twice
     * and clipped against the left edge of the screen.
     */
    private static void drawCentered(Object graphics, Object font, String text, int screenWidth, int y, int color) {
        if (text == null || text.isEmpty()) return;
        int available = Math.max(40, screenWidth - 28);
        String shown = fitText(font, text, available);
        try {
            Method centered = findTextDrawMethod(graphics.getClass(), font, true);
            if (centered != null) {
                centered.invoke(graphics, font, shown, screenWidth / 2, y, color);
                return;
            }
            int x = Math.max(4, (screenWidth - measureText(font, shown)) / 2);
            Method leftAligned = findTextDrawMethod(graphics.getClass(), font, false);
            if (leftAligned != null) {
                leftAligned.invoke(graphics, font, shown, x, y, color);
                return;
            }
            if (drawLegacy(graphics, font, shown, x, y, color)) return;
            throw new NoSuchMethodException("no text drawing method for " + graphics.getClass().getName());
        } catch (Throwable failure) {
            try { Diag.add("Centered settings text draw failed (non-fatal): " + rootMessage(failure)); }
            catch (Throwable ignored) { }
        }
    }

    private static Method findTextDrawMethod(Class<?> graphicsType, Object font, boolean centered) {
        Set<String> names = new LinkedHashSet<>(Names.current.aliases(graphicsType, centered ? "drawCenteredString" : "drawString", 5));
        names.add(centered ? "centeredText" : "text"); // 26.x
        for (Class<?> c = graphicsType; c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (m.getParameterCount() != 5 || Modifier.isStatic(m.getModifiers()) || !p[0].isInstance(font)
                        || p[1] != String.class || p[2] != int.class || p[3] != int.class || p[4] != int.class
                        || !names.contains(m.getName()) || (centered && m.getReturnType() != void.class)) continue;
                try { m.setAccessible(true); } catch (Throwable ignored) { }
                return m;
            }
        }
        return null;
    }

    /** 1.18 and 1.19: text is drawn by a static method that takes a PoseStack. */
    private static boolean drawLegacy(Object matrices, Object font, String text, int x, int y, int color) throws Exception {
        ClassLoader loader = font.getClass().getClassLoader();
        Class<?> helper = resolveClass(loader, "net.minecraft.client.gui.GuiComponent");
        for (String name : Names.current.aliases(helper, "drawString", 6)) {
            for (Method m : helper.getDeclaredMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (!m.getName().equals(name) || !Modifier.isStatic(m.getModifiers()) || p.length != 6
                        || !p[0].isInstance(matrices) || !p[1].isInstance(font) || p[2] != String.class) continue;
                m.setAccessible(true);
                m.invoke(null, matrices, font, text, x, y, color);
                return true;
            }
        }
        return false;
    }

    private static String fitText(Object font, String text, int maxWidth) {
        if (measureText(font, text) <= maxWidth) return text;
        String suffix = "…";
        int end = text.length();
        while (end > 1 && measureText(font, text.substring(0, end) + suffix) > maxWidth) end--;
        return text.substring(0, Math.max(1, end)) + suffix;
    }

    private static int measureText(Object font, String text) {
        if (font == null || text == null) return text == null ? 0 : text.length() * 6;
        Set<String> names = Names.current.aliases(font.getClass(), "width", 1);
        for (Class<?> c = font.getClass(); c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (!names.contains(m.getName()) || m.getReturnType() != int.class || m.getParameterCount() != 1
                        || m.getParameterTypes()[0] != String.class) continue;
                try { m.setAccessible(true); return ((Number) m.invoke(font, text)).intValue(); }
                catch (Throwable ignored) { }
            }
        }
        return text.length() * 6;
    }

    private static List<String> activityTail() {
        long now = System.currentTimeMillis();
        if (now - activityReadAt < 500) return cachedActivity;
        activityReadAt = now;
        try {
            List<String> lines = Files.readAllLines(Log.file().toPath(), StandardCharsets.UTF_8);
            cachedActivity = new ArrayList<>(lines.subList(Math.max(0, lines.size() - 10), lines.size()));
        } catch (Exception ignored) { cachedActivity = Collections.emptyList(); }
        return cachedActivity;
    }
    private static String clip(String text, int max) { return text.length() <= max ? text : text.substring(0, max - 1) + "…"; }

    /** The button added to this screen earlier, if the screen still holds it. */
    private static Object ourButton(Object screen) {
        Object widget = ourButtons.get(screen);
        if (widget == null) return null;
        for (Object child : children(screen)) if (child == widget) return widget;
        return null;
    }

    private static boolean hasButton(Object screen, String label) {
        for (Object child : children(screen)) if (buttonLabel(child).equalsIgnoreCase(label)) return true;
        return false;
    }
    private static Object findButtonWidget(Object screen, String label) {
        for (Object child : children(screen))
            if (buttonLabel(child).equalsIgnoreCase(label)) return child;
        return null;
    }

    private static Object findDoneWidget(Object screen) {
        Object named = findButtonWidget(screen, "Done");
        if (named != null) return named;
        int sw = intField(screen, "width", 320), sh = intField(screen, "height", 240);
        Object best = null;
        int bestY = Integer.MIN_VALUE;
        for (Object child : children(screen)) {
            int[] bounds = widgetBounds(child);
            if (bounds == null || bounds[2] <= 0 || bounds[3] <= 0) continue;
            int center = bounds[0] + bounds[2] / 2;
            if (bounds[1] >= (int)(sh * 0.65) && Math.abs(center - sw / 2) <= 32
                    && bounds[1] > bestY) {
                best = child;
                bestY = bounds[1];
            }
        }
        return best;
    }

    private static int[] widgetBounds(Object widget) {
        if (widget == null) return null;
        // Before 1.19.3 a widget's position was a pair of fields.
        int x = callInt(widget, "getX", intField(widget, "x", Integer.MIN_VALUE));
        int y = callInt(widget, "getY", intField(widget, "y", Integer.MIN_VALUE));
        int w = callInt(widget, "getWidth", 0);
        int h = callInt(widget, "getHeight", 0);
        if (x == Integer.MIN_VALUE || y == Integer.MIN_VALUE || w <= 0 || h <= 0) return null;
        return new int[]{x, y, w, h};
    }

    private static boolean overlapsWidgets(Object screen, int x, int y, int width, int height, Object ignored) {
        int right = x + width, bottom = y + height;
        for (Object child : children(screen)) {
            if (child == ignored || buttonLabel(child).equalsIgnoreCase("ZeroTelemetry Settings")) continue;
            int[] b = widgetBounds(child);
            if (b == null) continue;
            if (x < b[0] + b[2] && right > b[0] && y < b[1] + b[3] && bottom > b[1]) return true;
        }
        return false;
    }

    private static void setWidgetBounds(Object target, int x, int y, int width, int height) throws Exception {
        setIntMethod(target, "setX", x);
        setIntMethod(target, "setY", y);
        setSizeMethod(target, width, height);
    }

    private static void setIntMethod(Object target, String name, int value) throws Exception {
        Set<String> aliases = Names.current.aliases(target.getClass(), name, 1);
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            for (String alias : aliases) {
                for (Method m : c.getDeclaredMethods()) {
                    if (m.getName().equals(alias) && m.getParameterCount() == 1
                            && m.getParameterTypes()[0] == int.class && m.getReturnType() == void.class) {
                        m.setAccessible(true);
                        m.invoke(target, value);
                        return;
                    }
                }
            }
        }
        Field field = findField(target.getClass(), name.equals("setX") ? "x" : "y");
        field.setInt(target, value);
    }

    private static void setSizeMethod(Object target, int width, int height) throws Exception {
        Set<String> aliases = new LinkedHashSet<>(Names.current.aliases(target.getClass(), "setSize", 2));
        aliases.add("setDimensions");
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            for (String alias : aliases) {
                for (Method m : c.getDeclaredMethods()) {
                    Class<?>[] p = m.getParameterTypes();
                    if (m.getName().equals(alias) && p.length == 2 && p[0] == int.class && p[1] == int.class
                            && m.getReturnType() == void.class) {
                        m.setAccessible(true);
                        m.invoke(target, width, height);
                        return;
                    }
                }
            }
        }
        // Some older widget versions do not expose a size mutator. In those
        // versions the injected buttons use the native Done dimensions anyway.
        int currentWidth = callInt(target, "getWidth", width);
        int currentHeight = callInt(target, "getHeight", height);
        if (currentWidth != width || currentHeight != height)
            throw new NoSuchMethodException(target.getClass().getName() + ".setSize(int,int)");
    }

    private static int[] findButtonBounds(Object screen, String label) {
        List<Object> all = children(screen);
        for (Object child : all) {
            if (!buttonLabel(child).equalsIgnoreCase(label)) continue;
            return new int[]{callInt(child, "getX", 0), callInt(child, "getY", 0),
                    callInt(child, "getWidth", 200), callInt(child, "getHeight", 20)};
        }
        if (label.equalsIgnoreCase("Done")) {
            int sw = intField(screen, "width", 320), sh = intField(screen, "height", 240);
            int[] best = null;
            for (Object child : all) {
                int x = callInt(child, "getX", -1000), y = callInt(child, "getY", -1000);
                int w = callInt(child, "getWidth", 0), h = callInt(child, "getHeight", 0);
                if (x >= 0 && y >= sh / 2 && Math.abs((x + w / 2) - sw / 2) < 24 && (best == null || y > best[1]))
                    best = new int[]{x, y, w, h};
            }
            return best;
        }
        return null;
    }
    private static List<Object> children(Object screen) {
        try {
            Object result = findMethod(screen.getClass(), "children", 0).invoke(screen);
            if (result instanceof Iterable) { List<Object> out = new ArrayList<>(); for (Object o : (Iterable<?>) result) out.add(o); return out; }
        } catch (Exception ignored) { }
        return Collections.emptyList();
    }
    private static String buttonLabel(Object button) {
        try {
            Object component = findMethod(button.getClass(), "getMessage", 0).invoke(button);
            return String.valueOf(findMethod(component.getClass(), "getString", 0).invoke(component));
        } catch (Exception ignored) { return ""; }
    }

    private static void addButton(Object screen, String label, int x, int y, int width, int height, Runnable action) throws Exception {
        ClassLoader loader = screen.getClass().getClassLoader();
        Class<?> component = resolveClass(loader, "net.minecraft.network.chat.Component");
        Class<?> button = resolveClass(loader, "net.minecraft.client.gui.components.Button");
        Object text = literal(loader, label);
        Class<?> onPress = null;
        for (Class<?> nested : button.getDeclaredClasses()) {
            if (!nested.isInterface()) continue;
            for (Method candidate : nested.getMethods()) {
                if (candidate.getDeclaringClass() == Object.class || candidate.getReturnType() != void.class) continue;
                Class<?>[] params = candidate.getParameterTypes();
                if (params.length == 1 && params[0].isAssignableFrom(button)) { onPress = nested; break; }
            }
            if (onPress != null) break;
        }
        if (onPress == null) throw new NoSuchMethodException("Button press callback interface");
        Object callback = Proxy.newProxyInstance(loader, new Class<?>[]{onPress}, new InvocationHandler() {
            public Object invoke(Object proxy, Method method, Object[] args) {
                if (method.getDeclaringClass() != Object.class && method.getReturnType() == void.class) {
                    try { action.run(); } catch (Throwable e) { status = "Action failed: " + e.getMessage(); }
                }
                if (method.getName().equals("toString")) return "ZeroTelemetryButton(" + label + ")";
                if (method.getName().equals("hashCode")) return System.identityHashCode(proxy);
                if (method.getName().equals("equals")) return proxy == args[0];
                return null;
            }
        });
        Object widget = null;
        Method builderFactory = null;
        for (Method m : button.getMethods()) {
            if (!Modifier.isStatic(m.getModifiers()) || m.getParameterCount() != 2) continue;
            if (m.getParameterTypes()[0].isAssignableFrom(component) && m.getParameterTypes()[1].isAssignableFrom(onPress)) { builderFactory = m; break; }
        }
        if (builderFactory != null) { // 1.19.3 and later
            Object builder = builderFactory.invoke(null, text, callback);
            Method bounds = null;
            for (Method m : builder.getClass().getMethods()) {
                if (m.getParameterCount() == 4 && m.getReturnType().isAssignableFrom(builder.getClass())
                        && Arrays.equals(m.getParameterTypes(), new Class<?>[]{int.class, int.class, int.class, int.class})) { bounds = m; break; }
            }
            if (bounds == null) throw new NoSuchMethodException("Button.Builder.bounds(int,int,int,int)");
            builder = bounds.invoke(builder, x, y, width, height);
            for (Method m : builder.getClass().getMethods()) {
                if (m.getParameterCount() == 0 && button.isAssignableFrom(m.getReturnType())) { widget = m.invoke(builder); break; }
            }
        } else { // 1.18 to 1.19.2
            for (Constructor<?> c : button.getConstructors()) {
                Class<?>[] p = c.getParameterTypes();
                if (p.length == 6 && p[0] == int.class && p[1] == int.class && p[2] == int.class && p[3] == int.class
                        && p[4].isAssignableFrom(component) && p[5] == onPress) {
                    widget = c.newInstance(x, y, width, height, text, callback);
                    break;
                }
            }
        }
        if (widget == null) throw new NoSuchMethodException("no known way to create a button");
        // Resolve from Screen itself. Searching OptionsScreen first is unsafe in
        // obfuscated 1.21.1, where subclass methods reuse short names such as c/d.
        Class<?> screenBase = resolveClass(loader, "net.minecraft.client.gui.screens.Screen");
        Method add = findCompatibleMethod(screenBase, "addRenderableWidget", widget);
        if ("ZeroTelemetry Settings".equals(label)) {
            Diag.add("Using Screen widget insertion method " + add.getDeclaringClass().getName() + "." + add.getName()
                    + "(" + add.getParameterTypes()[0].getName() + ")");
        }
        add.invoke(screen, widget);
        if (label.startsWith("ZeroTelemetry")) ourButtons.put(screen, widget);
        if ("ZeroTelemetry Settings".equals(label)) Diag.add("Screen widget insertion invocation completed.");
    }

    private static Object literal(ClassLoader loader, String text) throws Exception {
        Class<?> component = resolveClass(loader, Names.COMPONENT);
        try {
            Method literal = findMethod(component, "literal", 1, String.class);
            return literal.invoke(null, text);
        } catch (NoSuchMethodException before119) {
            Constructor<?> ctor = resolveClass(loader, Names.TEXT_COMPONENT).getConstructor(String.class);
            return ctor.newInstance(text);
        }
    }
    static Object minecraftInstance(ClassLoader loader) throws Exception {
        Class<?> minecraft = resolveClass(loader, Names.MINECRAFT);
        return findMethod(minecraft, "getInstance", 0).invoke(null);
    }
    /** Minecraft.setScreen, or Gui.setScreen from 26.2. */
    private static void showScreen(Object minecraft, Object screen) throws Exception {
        Object target = minecraft;
        Method set = setScreenOn(target.getClass(), screen);
        if (set == null) {
            target = findField(minecraft.getClass(), "gui").get(minecraft);
            set = setScreenOn(target.getClass(), screen);
        }
        if (set == null) throw new NoSuchMethodException("setScreen");
        set.invoke(target, screen);
    }
    private static Method setScreenOn(Class<?> type, Object screen) throws Exception {
        Class<?> screenBase = resolveClass(type.getClassLoader(), Names.SCREEN);
        for (String name : Names.current.aliases(type, "setScreen", 1))
            for (Class<?> c = type; c != null; c = c.getSuperclass())
                for (Method m : c.getDeclaredMethods())
                    if (m.getName().equals(name) && m.getParameterCount() == 1 && m.getParameterTypes()[0] == screenBase
                            && (screen == null || screenBase.isInstance(screen))) {
                        m.setAccessible(true);
                        return m;
                    }
        return null;
    }
    private static Class<?> resolveClass(ClassLoader loader, String readable) throws ClassNotFoundException {
        String runtime = Names.current.type(readable);
        try { return Class.forName(runtime, false, loader); }
        catch (ClassNotFoundException missing) {
            throw new ClassNotFoundException(readable + " (looked for " + runtime + ")");
        }
    }
    private static Class<?> graphicsClass(ClassLoader loader) throws ClassNotFoundException {
        for (String name : new String[]{Names.EXTRACTOR, Names.GRAPHICS}) {
            try { return resolveClass(loader, name); } catch (ClassNotFoundException ignored) { }
        }
        return resolveClass(loader, "com.mojang.blaze3d.vertex.PoseStack"); // 1.18 and 1.19
    }
    private static boolean hasMethod(Class<?> type, String name, Class<?> first, int parameters) {
        for (Method m : type.getDeclaredMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (m.getName().equals(name) && m.getReturnType() == void.class && p.length == parameters && p[0] == first)
                return true;
        }
        return false;
    }
    private static Method findMethod(Class<?> type, String name, int params, Class<?>... exact) throws NoSuchMethodException {
        Set<String> aliases = Names.current.aliases(type, name, params);
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (String alias : aliases) for (Method m : c.getDeclaredMethods())
                if (m.getName().equals(alias) && m.getParameterCount() == params
                        && (exact.length == 0 || Arrays.equals(exact, m.getParameterTypes()))) {
                    m.setAccessible(true); return m;
                }
        }
        for (String alias : aliases) for (Method m : type.getMethods())
            if (m.getName().equals(alias) && m.getParameterCount() == params
                    && (exact.length == 0 || Arrays.equals(exact, m.getParameterTypes()))) { m.setAccessible(true); return m; }
        throw new NoSuchMethodException(type.getName() + "." + name + "/" + params);
    }
    private static Method findCompatibleMethod(Class<?> type, String name, Object argument) throws NoSuchMethodException {
        Set<String> aliases = Names.current.aliases(type, name, 1);
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (String alias : aliases) for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(alias) || m.getParameterCount() != 1
                        || !m.getParameterTypes()[0].isInstance(argument)) continue;
                m.setAccessible(true); return m;
            }
        }
        for (String alias : aliases) for (Method m : type.getMethods()) {
            if (m.getName().equals(alias) && m.getParameterCount() == 1
                    && m.getParameterTypes()[0].isInstance(argument)) { m.setAccessible(true); return m; }
        }
        throw new NoSuchMethodException(type.getName() + "." + name + "(" + argument.getClass().getName() + ")");
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        Set<String> aliases = Names.current.aliases(type, name, Names.FIELD);
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (String alias : aliases) {
                try { Field f = c.getDeclaredField(alias); f.setAccessible(true); return f; }
                catch (NoSuchFieldException ignored) { }
            }
        }
        throw new NoSuchFieldException(name);
    }
    private static int intField(Object object, String name, int fallback) {
        try { return findField(object.getClass(), name).getInt(object); } catch (Exception e) { return fallback; }
    }
    private static int callInt(Object object, String method, int fallback) {
        try { return ((Number) findMethod(object.getClass(), method, 0).invoke(object)).intValue(); } catch (Exception e) { return fallback; }
    }
    private static String rootMessage(Throwable t) {
        while (t instanceof InvocationTargetException && ((InvocationTargetException) t).getTargetException() != null)
            t = ((InvocationTargetException) t).getTargetException();
        return t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage());
    }
}
