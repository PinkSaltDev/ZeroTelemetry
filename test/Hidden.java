import java.net.*; import java.nio.file.*; import java.io.InputStream;
public class Hidden {
    public static void main(String[] a) throws Exception {
        var cl = new URLClassLoader(new URL[]{Path.of(a[0]).toUri().toURL()}, ClassLoader.getPlatformClassLoader()) {
            @Override public InputStream getResourceAsStream(String n) { return null; }   // hides class files
        };
        var svc = cl.loadClass("com.mojang.authlib.yggdrasil.YggdrasilUserApiService");
        var s = svc.getMethod("newTelemetrySession", java.util.concurrent.Executor.class).invoke(svc.getConstructor().newInstance(), new Object[]{null});
        System.out.println((cl.loadClass("com.mojang.authlib.minecraft.TelemetrySession").getMethod("send").invoke(s).equals("disabled") ? "PASS" : "FAIL") + " blocked when loader hides class files");
    }
}
