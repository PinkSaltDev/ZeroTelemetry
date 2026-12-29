package zt;

import java.io.*;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/**
 * Gets the name tables for the running version: Mojang's official mappings, plus Fabric's
 * intermediary or Forge's SRG table for those loaders. Each file is downloaded once and kept in
 * ~/.zerotelemetry/mappings. Only the version number is ever part of a request.
 */
final class Mappings {
    private static final String MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    private static final String FABRIC = "https://maven.fabricmc.net/net/fabricmc/intermediary/";
    private static final String FORGE = "https://maven.minecraftforge.net/de/oceanlabs/mcp/mcp_config/";

    /** Classes whose members ZeroTelemetry looks up. All class names are read, members only for these. */
    private static final Set<String> WANTED = new HashSet<>(Arrays.asList(
            Names.MINECRAFT, Names.GUI, Names.SCREEN, Names.OPTIONS, Names.OPTIONS_OLD, Names.BUTTON,
            Names.WIDGET, Names.COMPONENT, Names.TEXT_COMPONENT, Names.GRAPHICS, Names.FONT,
            "net.minecraft.client.gui.GuiComponent",
            "net.minecraft.client.gui.components.events.ContainerEventHandler",
            "net.minecraft.client.gui.components.events.AbstractContainerEventHandler"));

    static File folder() { return new File(Installer.home(), "mappings"); }

    static Names load(Game game) {
        if (game.naming == Game.Naming.MOJANG) return Names.identity();
        boolean is1211 = game.version.equals("1.21.1") || game.version.isEmpty();
        try {
            if (game.version.isEmpty()) throw new IOException("the game version could not be detected");
            Official official = Official.parse(read(file(game.version + "-official.txt", game, () -> officialBytes(game.version))));
            if (game.naming == Game.Naming.OBFUSCATED)
                return official.translate("Mojang mappings for " + game.version, null);
            boolean fabric = game.naming == Game.Naming.INTERMEDIARY;
            String bridge = read(file(game.version + (fabric ? "-intermediary.tiny" : "-srg.tsrg"), game,
                    () -> fabric ? entry(fetch(FABRIC + game.version + "/intermediary-" + game.version + "-v2.jar"), "mappings/mappings.tiny")
                            : entry(fetch(FORGE + game.version + "/mcp_config-" + game.version + ".zip"), "config/joined.tsrg")));
            return official.translate("Mojang mappings and " + (fabric ? "Fabric intermediary" : "Forge SRG")
                    + " for " + game.version, fabric ? Bridge.tiny(bridge) : Bridge.tsrg(bridge));
        } catch (Exception problem) {
            Diag.add("Name tables not loaded: " + problem.getClass().getSimpleName() + ": " + problem.getMessage());
            if (game.naming == Game.Naming.OBFUSCATED && is1211) return Names.builtIn1211();
            return Names.none(String.valueOf(problem.getMessage()));
        }
    }

    // ---------------------------------------------------------------- files

    private interface Source { byte[] get() throws IOException; }

    private static File file(String name, Game game, Source source) throws IOException {
        File file = new File(folder(), name);
        if (file.isFile() && file.length() > 0) return file;
        if (new File(Installer.home(), "no-mapping-download").exists())
            throw new IOException("downloading is switched off");
        Files.createDirectories(folder().toPath());
        byte[] data = source.get();
        Path part = new File(folder(), name + ".part").toPath();
        Files.write(part, data);
        Files.move(part, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        return file;
    }

    private static String read(File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    private static byte[] officialBytes(String version) throws IOException {
        String manifest = new String(fetch(MANIFEST), StandardCharsets.UTF_8);
        Object versions = ((Map<?, ?>) new Profiles.Json(manifest).parse()).get("versions");
        for (Object entry : (List<?>) versions) {
            Map<?, ?> item = (Map<?, ?>) entry;
            if (!version.equals(item.get("id"))) continue;
            Object detail = new Profiles.Json(new String(fetch((String) item.get("url")), StandardCharsets.UTF_8)).parse();
            Object mappings = ((Map<?, ?>) ((Map<?, ?>) detail).get("downloads")).get("client_mappings");
            if (mappings == null) throw new IOException("Mojang publishes no mappings for " + version);
            return fetch((String) ((Map<?, ?>) mappings).get("url"));
        }
        throw new IOException("Mojang's version list has no " + version);
    }

    private static byte[] fetch(String url) throws IOException {
        if (!url.startsWith("https://")) throw new IOException("Refusing a non-HTTPS download");
        URLConnection connection = new URL(url).openConnection();
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(10000);
        connection.setRequestProperty("User-Agent", "ZeroTelemetry");
        long deadline = System.currentTimeMillis() + 30000;
        try (InputStream in = connection.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[65536];
            for (int n; (n = in.read(buffer)) > 0; ) {
                out.write(buffer, 0, n);
                if (out.size() > 64 * 1024 * 1024 || System.currentTimeMillis() > deadline)
                    throw new IOException("Download took too long or was too large");
            }
            return out.toByteArray();
        }
    }

    private static byte[] entry(byte[] zip, String wanted) throws IOException {
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry e; (e = in.getNextEntry()) != null; ) {
                if (!e.getName().equals(wanted)) continue;
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[65536];
                for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
                return out.toByteArray();
            }
        }
        throw new IOException("The download did not contain " + wanted);
    }

    // ---------------------------------------------------------------- formats

    /** Mojang's ProGuard file: "readable -> obfuscated:" followed by indented members. */
    static final class Official {
        private static final Pattern METHOD = Pattern.compile("^\\s+(?:\\d+:\\d+:)?(\\S+) ([\\w$<>]+)\\(([^)]*)\\)(?::\\S+)? -> (\\S+)$");
        private static final Pattern FIELD = Pattern.compile("^\\s+(\\S+) ([\\w$]+) -> (\\S+)$");

        final Map<String, String> classes = new HashMap<>();
        /** {owner, name, params, return, obfuscated} */
        private final List<String[]> methods = new ArrayList<>(), fields = new ArrayList<>();

        static Official parse(String text) throws IOException {
            Official out = new Official();
            String owner = null;
            for (String line : text.split("\r?\n")) {
                if (line.isEmpty() || line.charAt(0) == '#') continue;
                if (line.charAt(0) != ' ') {
                    int arrow = line.indexOf(" -> ");
                    if (arrow < 0 || !line.endsWith(":")) continue;
                    String name = line.substring(0, arrow);
                    out.classes.put(name, line.substring(arrow + 4, line.length() - 1));
                    owner = WANTED.contains(name) ? name : null;
                } else if (owner != null) {
                    Matcher m = METHOD.matcher(line);
                    if (m.matches()) {
                        out.methods.add(new String[]{owner, m.group(2), m.group(3), m.group(1), m.group(4)});
                        continue;
                    }
                    Matcher f = FIELD.matcher(line);
                    if (f.matches()) out.fields.add(new String[]{owner, f.group(2), "", f.group(1), f.group(3)});
                }
            }
            if (!out.classes.containsKey(Names.SCREEN)) throw new IOException("not a Minecraft client mapping file");
            return out;
        }

        private String descriptor(String type) {
            if (type.endsWith("[]")) return "[" + descriptor(type.substring(0, type.length() - 2));
            switch (type) {
                case "void": return "V";
                case "boolean": return "Z";
                case "byte": return "B";
                case "char": return "C";
                case "short": return "S";
                case "int": return "I";
                case "long": return "J";
                case "float": return "F";
                case "double": return "D";
                default:
                    String obfuscated = classes.get(type);
                    return "L" + (obfuscated != null ? obfuscated : type).replace('.', '/') + ";";
            }
        }

        /**
         * The class and its parents, by obfuscated name. Bridge files often list a method only on the
         * interface that declared it (getX sits on LayoutElement), and the short name alone is reused
         * far too often to identify it.
         */
        private List<String> family(String owner) {
            List<String> names = new ArrayList<>(Collections.singletonList(owner));
            if (owner.equals(Names.BUTTON)) Collections.addAll(names,
                    "net.minecraft.client.gui.components.AbstractButton", Names.WIDGET);
            if (owner.equals(Names.BUTTON) || owner.equals(Names.WIDGET)) Collections.addAll(names,
                    "net.minecraft.client.gui.layouts.LayoutElement", "net.minecraft.client.gui.components.Renderable",
                    "net.minecraft.client.gui.components.events.GuiEventListener",
                    "net.minecraft.client.gui.narration.NarratableEntry");
            if (owner.equals(Names.OPTIONS) || owner.equals(Names.OPTIONS_OLD)) names.add(Names.SCREEN);
            if (owner.equals(Names.SCREEN) || owner.startsWith(Names.OPTIONS_OLD) || owner.equals(Names.OPTIONS)) Collections.addAll(names,
                    "net.minecraft.client.gui.components.events.AbstractContainerEventHandler",
                    "net.minecraft.client.gui.components.events.ContainerEventHandler",
                    "net.minecraft.client.gui.components.events.GuiEventListener",
                    "net.minecraft.client.gui.components.Renderable");
            List<String> obfuscated = new ArrayList<>();
            for (String name : names) {
                String runtime = classes.get(name);
                if (runtime != null) obfuscated.add(runtime.replace('.', '/'));
            }
            return obfuscated;
        }

        /** bridge == null: the game runs obfuscated. Otherwise obfuscated names are translated once more. */
        Names translate(String source, Bridge bridge) {
            Map<String, String> runtimeClasses = new HashMap<>(), members = new HashMap<>();
            for (Map.Entry<String, String> e : classes.entrySet()) {
                String runtime = e.getValue();
                if (bridge != null) {
                    // SRG runtimes keep Mojang's class names; intermediary renames them.
                    if (!bridge.renamesClasses) continue;
                    String mapped = bridge.classes.get(e.getValue().replace('.', '/'));
                    runtime = mapped != null ? mapped.replace('/', '.') : e.getValue();
                }
                runtimeClasses.put(e.getKey(), runtime);
            }
            for (String[] m : methods) {
                String runtime = m[4];
                if (bridge != null) {
                    StringBuilder desc = new StringBuilder("(");
                    if (!m[2].isEmpty()) for (String param : m[2].split(",")) desc.append(descriptor(param));
                    desc.append(')').append(descriptor(m[3]));
                    runtime = bridge.method(family(m[0]), m[4], desc.toString());
                }
                if (runtime != null) members.put(m[0] + "#" + m[1] + "(" + m[2] + ")", runtime);
            }
            for (String[] f : fields) {
                String runtime = bridge == null ? f[4] : bridge.fields.get(classes.get(f[0]).replace('.', '/') + " " + f[4]);
                if (runtime != null) members.put(f[0] + "#" + f[1], runtime);
            }
            return Names.of(source, runtimeClasses, members);
        }
    }

    /** obfuscated -> loader names, from Fabric's tiny file or Forge's tsrg file. */
    static final class Bridge {
        final boolean renamesClasses;
        final Map<String, String> classes = new HashMap<>(), fields = new HashMap<>(), methods = new HashMap<>();
        /** Overrides are often listed only once, on whichever class declared them first. */
        private final Map<String, String> anyClass = new HashMap<>();

        private Bridge(boolean renamesClasses) { this.renamesClasses = renamesClasses; }

        private void addMethod(String owner, String name, String desc, String runtime) {
            methods.put(owner + " " + name + desc, runtime);
            String key = name + desc, old = anyClass.get(key);
            anyClass.put(key, old == null || old.equals(runtime) ? runtime : "");
        }

        String method(List<String> owners, String name, String desc) {
            for (String owner : owners) {
                String found = methods.get(owner + " " + name + desc);
                if (found != null) return found;
            }
            String found = anyClass.get(name + desc);
            return found == null || found.isEmpty() ? null : found;
        }

        static Bridge tiny(String text) {
            Bridge bridge = new Bridge(true);
            String owner = null;
            for (String line : text.split("\r?\n")) {
                String[] p = line.split("\t");
                if (p.length >= 3 && p[0].equals("c")) bridge.classes.put(owner = p[1], p[2]);
                else if (owner != null && p.length >= 5 && p[0].isEmpty() && p[1].equals("m")) bridge.addMethod(owner, p[3], p[2], p[4]);
                else if (owner != null && p.length >= 5 && p[0].isEmpty() && p[1].equals("f")) bridge.fields.put(owner + " " + p[3], p[4]);
            }
            return bridge;
        }

        static Bridge tsrg(String text) {
            Bridge bridge = new Bridge(false);
            String owner = null;
            for (String line : text.split("\r?\n")) {
                if (line.startsWith("tsrg2 ") || line.isEmpty() || line.startsWith("\t\t")) continue;
                String[] p = line.trim().split(" ");
                if (line.charAt(0) != '\t') owner = p[0];
                else if (p.length >= 3 && p[1].startsWith("(")) bridge.addMethod(owner, p[0], p[1], p[2]);
                else if (p.length >= 2) bridge.fields.put(owner + " " + p[0], p[1]);
            }
            return bridge;
        }
    }
}
