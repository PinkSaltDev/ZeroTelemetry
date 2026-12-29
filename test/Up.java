package zt;
import java.nio.file.*;
public class Up {
    static void check(boolean ok, String w) { System.out.println((ok ? "PASS " : "FAIL ") + w); }
    public static void main(String[] a) throws Exception {
        Path d = Files.createTempDirectory("k"), other = Files.createTempDirectory("k2");
        Update.keygen(d); Update.keygen(other);
        Path jar = d.resolve("new.jar"); Files.write(jar, "pretend jar".getBytes());
        Update.sign(jar, "1.0.1", d.resolve("private.key"), d.resolve("version.txt"));
        Update.Release r = Update.parse(new String(Files.readAllBytes(d.resolve("version.txt"))));
        String pub = new String(Files.readAllBytes(d.resolve("public.key"))), wrong = new String(Files.readAllBytes(other.resolve("public.key")));
        byte[] good = Files.readAllBytes(jar), bad = good.clone(); bad[0] ^= 1;
        check(Update.verify(r, good, pub), "good signature accepted");
        check(!Update.verify(r, bad, pub), "altered jar rejected");
        check(!Update.verify(r, good, wrong), "other key rejected");
        check(!Update.verify(new Update.Release("9.0", r.signature), good, pub), "altered version rejected");
        check(Update.newer("1.2.3", "1.2.3-dev") && !Update.newer("1.2.3-dev", "1.2.3") && Update.newer("1.0.10", "1.0.9") && !Update.newer("1.0", "1.0.0") && !Update.newer("0.9", "1.0.0"), "version comparison");
    }
}
