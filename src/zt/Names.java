package zt;

import java.util.*;

/**
 * Translates Mojang's readable names into the names the running game really uses.
 * The rest of ZeroTelemetry only ever asks for readable names, so a new version needs no new code
 * unless Mojang changes how a screen works.
 */
final class Names {
    static final String MINECRAFT = "net.minecraft.client.Minecraft";
    static final String GUI = "net.minecraft.client.gui.Gui";
    static final String SCREEN = "net.minecraft.client.gui.screens.Screen";
    static final String OPTIONS = "net.minecraft.client.gui.screens.options.OptionsScreen";
    static final String OPTIONS_OLD = "net.minecraft.client.gui.screens.OptionsScreen";
    static final String BUTTON = "net.minecraft.client.gui.components.Button";
    static final String WIDGET = "net.minecraft.client.gui.components.AbstractWidget";
    static final String COMPONENT = "net.minecraft.network.chat.Component";
    static final String TEXT_COMPONENT = "net.minecraft.network.chat.TextComponent";
    static final String GRAPHICS = "net.minecraft.client.gui.GuiGraphics";
    static final String EXTRACTOR = "net.minecraft.client.gui.GuiGraphicsExtractor";
    static final String FONT = "net.minecraft.client.gui.Font";

    /** Readable class -> runtime class. Empty when the game already uses readable names. */
    private final Map<String, String> classes = new HashMap<>();
    private final Map<String, String> readable = new HashMap<>();
    /** "owner#name(params)" or "owner#field" -> runtime member name. */
    private final Map<String, String> members = new HashMap<>();
    final String source;
    final boolean usable;

    private Names(String source, boolean usable) {
        this.source = source;
        this.usable = usable;
    }

    static volatile Names current = identity();

    /** The game already uses Mojang's names. */
    static Names identity() { return new Names("the game's own names", true); }

    /** No translation could be obtained: the built-in screen stays off. */
    static Names none(String why) { return new Names("unavailable: " + why, false); }

    static Names of(String source, Map<String, String> classes, Map<String, String> members) {
        Names names = new Names(source, true);
        names.classes.putAll(classes);
        for (Map.Entry<String, String> e : classes.entrySet()) names.readable.put(e.getValue(), e.getKey());
        names.members.putAll(members);
        return names;
    }

    /** Runtime (dotted) name of a readable class. */
    String type(String mojang) {
        String runtime = classes.get(mojang);
        return runtime != null ? runtime : mojang;
    }

    String internal(String mojang) { return type(mojang).replace('.', '/'); }

    /**
     * Runtime names a method may have on this class or anything it inherits from. Only overloads with
     * the same number of parameters count: obfuscation gives unrelated overloads names such as "a",
     * and taking one of those for another is how button labels were once read as garbage.
     * Pass FIELD for a field.
     */
    Set<String> aliases(Class<?> type, String mojangName, int parameters) {
        Set<String> found = new LinkedHashSet<>();
        Set<Class<?>> seen = new HashSet<>();
        Deque<Class<?>> open = new ArrayDeque<>();
        open.add(type);
        while (!open.isEmpty()) {
            Class<?> next = open.poll();
            if (!seen.add(next)) continue;
            String owner = readable.containsKey(next.getName()) ? readable.get(next.getName()) : next.getName();
            for (Map.Entry<String, String> e : members.entrySet())
                if (matches(e.getKey(), owner + "#" + mojangName, parameters)) found.add(e.getValue());
            if (next.getSuperclass() != null) open.add(next.getSuperclass());
            open.addAll(Arrays.asList(next.getInterfaces()));
        }
        // Entries for "*" apply to any class, for parents whose short name is not in the built-in table.
        for (Map.Entry<String, String> e : members.entrySet())
            if (matches(e.getKey(), "*#" + mojangName, parameters)) found.add(e.getValue());
        found.add(mojangName);
        return found;
    }

    static final int FIELD = -1;

    /** "x" in a built-in key stands for any parameter list. */
    private static boolean matches(String key, String member, int parameters) {
        if (parameters == FIELD) return key.equals(member);
        if (!key.startsWith(member + "(")) return false;
        String list = key.substring(member.length() + 1, key.length() - 1);
        return list.equals("x") || (list.isEmpty() ? 0 : list.split(",").length) == parameters;
    }

    /** Exact runtime name of one method, for overriding or hooking it. Falls back to the readable name. */
    String method(String owner, String name, String params) {
        String runtime = members.get(owner + "#" + name + "(" + params + ")");
        return runtime != null ? runtime : name;
    }

    /**
     * The hand-checked names for official 1.21.1, used when the mapping file cannot be downloaded.
     * Do not reuse these for any other version: the short names mean different things there.
     */
    static Names builtIn1211() {
        Map<String, String> c = new HashMap<>(), m = new HashMap<>();
        c.put(MINECRAFT, "fgo");
        c.put(SCREEN, "fod");
        c.put(OPTIONS, "frg");
        c.put(COMPONENT, "wz");
        c.put(BUTTON, "fim");
        c.put(GRAPHICS, "fhz");
        c.put(FONT, "fhx");
        put(m, MINECRAFT, "setScreen(" + SCREEN + ")", "a");
        put(m, MINECRAFT, "getInstance()", "Q");
        put(m, MINECRAFT, "font", "h");
        put(m, SCREEN, "children()", "aK_");
        put(m, SCREEN, "init()", "aT_");
        put(m, SCREEN, "init(" + MINECRAFT + ",int,int)", "b");
        put(m, SCREEN, "rebuildWidgets()", "q");
        put(m, SCREEN, "onClose()", "d");
        put(m, SCREEN, "addRenderableWidget(x)", "c");
        put(m, SCREEN, "render(" + GRAPHICS + ",int,int,float)", "a");
        put(m, SCREEN, "width", "m");
        put(m, SCREEN, "height", "n");
        put(m, SCREEN, "font", "o");
        put(m, OPTIONS, "repositionElements()", "c");
        put(m, COMPONENT, "literal(java.lang.String)", "b");
        // Every widget inherits these from AbstractWidget.
        put(m, "*", "getMessage()", "z");
        put(m, "*", "getX()", "D");
        put(m, "*", "getY()", "E");
        put(m, "*", "getWidth()", "y");
        put(m, "*", "getHeight()", "w");
        put(m, "*", "setX(int)", "m");
        put(m, "*", "setY(int)", "n");
        put(m, "*", "setSize(int,int)", "b");
        put(m, GRAPHICS, "drawCenteredString(x)", "a");
        put(m, GRAPHICS, "drawString(x)", "b");
        put(m, FONT, "width(java.lang.String)", "b");
        return of("built-in 1.21.1 table", c, m);
    }

    private static void put(Map<String, String> map, String owner, String member, String runtime) {
        map.put(owner + "#" + member, runtime);
    }
}
