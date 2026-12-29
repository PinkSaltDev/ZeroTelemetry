import java.net.*; import java.net.http.*; import java.nio.file.*;
public class Net {
    static void probe(String what, Callable c) {
        try { c.run(); System.out.println(what + " -> connected/resolved"); }
        catch (Throwable t) { String s = ""; for (Throwable x = t; x != null; x = x.getCause()) s += x; 
            System.out.println(what + " -> " + (s.contains("blocked.invalid") || (s.contains("Unresolved") || s.contains("ConnectException")) && what.startsWith("http") ? "REFUSED" : "other: " + t)); }
    }
    interface Callable { void run() throws Exception; }
    public static void main(String[] a) throws Exception {
        var cl = new URLClassLoader(new URL[]{Path.of(a[0]).toUri().toURL()}, ClassLoader.getPlatformClassLoader());
        Class.forName("com.mojang.authlib.yggdrasil.YggdrasilUserApiService", true, cl).getMethods();
        @SuppressWarnings("unchecked") var real = (java.util.function.UnaryOperator<Object>) System.getProperties().get("zerotelemetry.lookup");
        if (real != null) System.getProperties().put("zerotelemetry.lookup", (java.util.function.UnaryOperator<Object>) v -> {
            Object r = real.apply(v); System.out.println("    filter: " + v + " => " + (v.equals(r) ? "allow" : "REFUSE")); return r; });
        probe("lookup bstats.org", () -> InetAddress.getByName("bstats.org"));
        probe("lookup localhost", () -> InetAddress.getByName("localhost"));
        probe("lookup example.invalid (a server join)", () -> InetAddress.getAllByName("example.invalid"));
        probe("HttpURLConnection example.invalid", () -> new URL("http://example.invalid/").openConnection(Proxy.NO_PROXY).getInputStream());
        probe("HttpClient example.invalid", () -> HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build()
            .send(HttpRequest.newBuilder(URI.create("http://example.invalid/")).build(), HttpResponse.BodyHandlers.discarding()));
    }
}
