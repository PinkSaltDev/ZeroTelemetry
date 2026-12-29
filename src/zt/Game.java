package zt;

import java.util.regex.*;

/**
 * Works out which Minecraft, which loader and which naming scheme this process uses.
 * The launch command holds login tokens, so it is only ever matched here, never stored or logged.
 */
final class Game {
    /** How class and method names look while the game runs. */
    enum Naming { MOJANG, OBFUSCATED, INTERMEDIARY, SRG }

    final String version;   // "1.21.1", "26.3", "25w14a" or "" when unknown
    final String loader;    // vanilla, fabric, quilt, forge, neoforge
    final Naming naming;

    Game(String version, String loader, Naming naming) {
        this.version = version;
        this.loader = loader;
        this.naming = naming;
    }

    static final String ID = "(\\d+\\.\\d+(?:\\.\\d+)?(?:-(?:pre|rc|snapshot)-?\\d+)?|\\d\\dw\\d\\d[a-z])";

    /** The agent is loaded into every Java program; version and name work only happens in this one. */
    static boolean isMinecraft() {
        return isMinecraft(System.getProperty("sun.java.command", ""), resource("version.json"),
                ClassLoader.getSystemResource("net/minecraft/client/main/Main.class") != null);
    }

    static boolean isMinecraft(String command, String versionJson, boolean clientOnClasspath) {
        // Only the game's own version.json has "world_version".
        return clientOnClasspath || versionJson.contains("\"world_version\"")
                || command.contains("--accessToken") || command.contains("--gameDir") || command.contains("--fml.");
    }

    static Game detect() {
        String command = System.getProperty("sun.java.command", "");
        // Some launchers hide the loader from the command line, so look at the classpath too.
        if (ClassLoader.getSystemResource("org/quiltmc/loader/impl/launch/knot/KnotClient.class") != null) command += " quiltmc";
        else if (ClassLoader.getSystemResource("net/fabricmc/loader/impl/launch/knot/KnotClient.class") != null) command += " fabricmc";
        return detect(command, resource("version.json"),
                ClassLoader.getSystemResource("net/minecraft/client/gui/screens/Screen.class") != null);
    }

    static Game detect(String command, String versionJson, boolean namedScreenOnClasspath) {
        String lower = command.toLowerCase(java.util.Locale.ROOT);
        String loader = lower.contains("quiltmc") || lower.contains("knot") && lower.contains("quilt") ? "quilt"
                : lower.contains("fabricmc") || lower.contains("knotclient") ? "fabric"
                : lower.contains("--fml.neoforge") || lower.contains("neoforge") ? "neoforge"
                : lower.contains("--fml.forgeversion") || lower.contains("forgeclient")
                  || lower.contains("forgebootstrap") ? "forge" : "vanilla";
        // The game's own version file wins, then the loader's argument, then the launcher's profile id.
        String version = first(versionJson, "\"id\"\\s*:\\s*\"" + ID + "\"");
        if (version.isEmpty()) version = first(command, "--fml\\.mcVersion[= ]" + ID);
        if (version.isEmpty()) version = first(command, "--version[= ](?:[^ ]*loader-[0-9.]+-)" + ID);
        if (version.isEmpty()) version = first(command, "--version[= ]" + ID + "(?:-forge|-OptiFine|[ ]|$)");

        boolean unobfuscated = !version.isEmpty() && atLeast(version, 26, 1, 0);
        Naming naming;
        if (unobfuscated) naming = Naming.MOJANG;
        else if (loader.equals("fabric") || loader.equals("quilt")) naming = Naming.INTERMEDIARY;
        else if (loader.equals("forge") || loader.equals("neoforge"))
            naming = !version.isEmpty() && !atLeast(version, 1, 20, 5) ? Naming.SRG : Naming.MOJANG;
        else naming = namedScreenOnClasspath ? Naming.MOJANG : Naming.OBFUSCATED;
        return new Game(version, loader, naming);
    }

    /** Snapshots such as 25w14a compare as unknown (false). */
    static boolean atLeast(String version, int major, int minor, int patch) {
        Matcher m = Pattern.compile("^(\\d+)\\.(\\d+)(?:\\.(\\d+))?").matcher(version);
        if (!m.find()) return false;
        int[] have = {Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
                m.group(3) == null ? 0 : Integer.parseInt(m.group(3))};
        int[] want = {major, minor, patch};
        for (int i = 0; i < 3; i++) if (have[i] != want[i]) return have[i] > want[i];
        return true;
    }

    private static String first(String text, String regex) {
        if (text == null) return "";
        Matcher m = Pattern.compile(regex).matcher(text);
        return m.find() ? m.group(1) : "";
    }

    private static String resource(String name) {
        try (java.io.InputStream in = ClassLoader.getSystemResourceAsStream(name)) {
            if (in == null) return "";
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            for (int n; (n = in.read(buffer)) > 0 && out.size() < 65536; ) out.write(buffer, 0, n);
            return new String(out.toByteArray(), "UTF-8");
        } catch (Exception e) { return ""; }
    }

    @Override public String toString() {
        return "Minecraft " + (version.isEmpty() ? "(version unknown)" : version) + ", " + loader + ", " + naming + " names";
    }
}
