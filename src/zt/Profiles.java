package zt;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * The official launcher: adds the agent to each installation's JVM arguments.
 * This works even when the environment variable does not reach the game.
 */
final class Profiles {
    /** What the launcher uses when an installation has no arguments of its own. */
    static final String DEFAULTS = "-Xmx2G -XX:+UnlockExperimentalVMOptions -XX:+UseG1GC "
            + "-XX:G1NewSizePercent=20 -XX:G1ReservePercent=20 -XX:MaxGCPauseMillis=50 -XX:G1HeapRegionSize=32M";

    static List<File> files() {
        String user = System.getProperty("user.home"), os = System.getProperty("os.name").toLowerCase();
        String appData = System.getenv("APPDATA");
        File folder = os.startsWith("windows") ? new File(appData != null ? appData : user, ".minecraft")
                : os.startsWith("mac") ? new File(user, "Library/Application Support/minecraft")
                : new File(user, ".minecraft");
        List<File> found = new ArrayList<>();
        for (String name : new String[]{"launcher_profiles.json", "launcher_profiles_microsoft_store.json"})
            if (new File(folder, name).isFile()) found.add(new File(folder, name));
        return found;
    }

    /** Returns the number of launcher profiles in a supported profile file. */
    static int count(File file) throws IOException {
        String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        Object root = new Json(text).parse();
        Object profiles = root instanceof Map ? ((Map<?, ?>) root).get("profiles") : null;
        if (!(profiles instanceof Map)) throw new IOException("Unrecognized launcher file: " + file.getName());
        int count = 0;
        for (Object entry : ((Map<?, ?>) profiles).values()) if (entry instanceof Map) count++;
        return count;
    }

    /** jarPath = null removes us. Returns how many installations were changed. */
    static int update(File file, String jarPath) throws IOException {
        String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        Object root = new Json(text).parse();
        Object profiles = root instanceof Map ? ((Map<?, ?>) root).get("profiles") : null;
        if (!(profiles instanceof Map)) throw new IOException("Unrecognized launcher file: " + file.getName());
        int changed = 0;
        for (Object entry : ((Map<?, ?>) profiles).values()) {
            if (!(entry instanceof Map)) continue;
            @SuppressWarnings("unchecked") Map<String, Object> profile = (Map<String, Object>) entry;
            Object old = profile.get("javaArgs");
            String args = old instanceof String ? (String) old : null;
            String next;
            if (jarPath != null) {
                next = Installer.with(args == null || args.trim().isEmpty() ? DEFAULTS : args, jarPath, false);
            } else {
                if (args == null || !args.matches("(?s).*ZeroTelemetry(-[0-9][0-9A-Za-z.-]*)?\\.jar.*")) continue;
                next = Installer.without(args);
            }
            if (next.equals(args)) continue;
            if (next.isEmpty() || next.equals(DEFAULTS)) profile.remove("javaArgs");
            else profile.put("javaArgs", next);
            changed++;
        }
        if (changed > 0) {
            Path backup = file.toPath().resolveSibling(file.getName() + ".zerotelemetry-backup");
            Files.copy(file.toPath(), backup, StandardCopyOption.REPLACE_EXISTING);
            StringBuilder out = new StringBuilder();
            Json.write(root, out);
            Path part = file.toPath().resolveSibling(file.getName() + ".zerotelemetry-part");
            Files.write(part, out.toString().getBytes(StandardCharsets.UTF_8));
            Files.move(part, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        return changed;
    }

    /** Just enough JSON. Numbers, true, false and null are kept exactly as written. */
    static final class Json {
        static final class Raw { final String text; Raw(String t) { text = t; } }
        private final String s;
        private int i;
        Json(String s) { this.s = s.startsWith("\uFEFF") ? s.substring(1) : s; }

        Object parse() throws IOException {
            try {
                Object value = value();
                space();
                if (i != s.length()) throw new IOException("Extra text in JSON");
                return value;
            } catch (RuntimeException broken) {
                throw new IOException("The launcher file is not valid JSON.");
            }
        }

        private void space() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }

        private boolean next(char c) {
            space();
            if (s.charAt(i) != c) return false;
            i++;
            return true;
        }

        private void expect(char c) throws IOException {
            if (!next(c)) throw new IOException("Bad JSON near position " + i);
        }

        private Object value() throws IOException {
            if (next('{')) {
                Map<String, Object> map = new LinkedHashMap<>();
                if (next('}')) return map;
                do {
                    expect('"');
                    String key = string();
                    expect(':');
                    map.put(key, value());
                } while (next(','));
                expect('}');
                return map;
            }
            if (next('[')) {
                List<Object> list = new ArrayList<>();
                if (next(']')) return list;
                do list.add(value()); while (next(','));
                expect(']');
                return list;
            }
            if (next('"')) return string();
            int start = i;
            while (i < s.length() && ",]} \t\r\n".indexOf(s.charAt(i)) < 0) i++;
            String raw = s.substring(start, i);
            if (!raw.matches("true|false|null|-?\\d+(\\.\\d+)?([eE][+-]?\\d+)?")) throw new IOException("Bad JSON value");
            return new Raw(raw);
        }

        private String string() {
            StringBuilder out = new StringBuilder();
            for (char c; (c = s.charAt(i++)) != '"'; ) {
                if (c != '\\') { out.append(c); continue; }
                char e = s.charAt(i++);
                if (e == 'u') { out.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; }
                else out.append(e == 'n' ? '\n' : e == 't' ? '\t' : e == 'r' ? '\r' : e == 'b' ? '\b' : e == 'f' ? '\f' : e);
            }
            return out.toString();
        }

        static void write(Object v, StringBuilder out) {
            if (v instanceof Map) {
                out.append('{');
                String comma = "";
                for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) {
                    out.append(comma);
                    write(e.getKey(), out);
                    out.append(':');
                    write(e.getValue(), out);
                    comma = ",";
                }
                out.append('}');
            } else if (v instanceof List) {
                out.append('[');
                String comma = "";
                for (Object o : (List<?>) v) { out.append(comma); write(o, out); comma = ","; }
                out.append(']');
            } else if (v instanceof Raw) {
                out.append(((Raw) v).text);
            } else {
                out.append('"');
                for (char c : ((String) v).toCharArray()) {
                    if (c == '"' || c == '\\') out.append('\\').append(c);
                    else if (c < 32) out.append(String.format("\\u%04x", (int) c));
                    else out.append(c);
                }
                out.append('"');
            }
        }
    }
}
