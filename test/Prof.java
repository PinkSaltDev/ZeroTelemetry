package zt;
import java.io.File; import java.nio.file.*;
public class Prof {
    static void check(boolean ok, String w) { System.out.println((ok ? "PASS " : "FAIL ") + w); }
    public static void main(String[] a) throws Exception {
        File f = File.createTempFile("launcher", ".json");
        String in = "{\"profiles\":{\"a\":{\"name\":\"1.21.1 \\\"x\\\" é\",\"lastVersionId\":\"1.21.1\"},\"b\":{\"javaArgs\":\"-Xmx6G\"}},\"settings\":{\"n\":3,\"on\":true,\"l\":[1,null]},\"version\":4}";
        Files.write(f.toPath(), in.getBytes("UTF-8"));
        String jar = "C:\\Users\\User\\.zerotelemetry\\ZeroTelemetry-1.0.0.jar";
        check(Profiles.update(f, jar) == 2, "both installations updated");
        String out = new String(Files.readAllBytes(f.toPath()), "UTF-8");
        check(out.contains("\"javaArgs\":\"-Xmx6G -javaagent:C:\\\\Users") && out.contains("\"n\":3,\"on\":true,\"l\":[1,null]") && out.contains("\\\"x\\\" é"), "custom args and other data kept");
        check(Profiles.update(f, jar) == 0, "no duplicates on reinstall");
        Profiles.update(f, null);
        check(new String(Files.readAllBytes(f.toPath()), "UTF-8").equals(in), "uninstall restores the file exactly");
    }
}
