package zt;
public class Paths2 {
    public static void main(String[] a) {
        String p = "C:\\Users\\A B\\.zerotelemetry\\ZeroTelemetry.jar";
        String once = Installer.with("-Xmx2G", p);
        boolean ok = once.equals("-Xmx2G \"-javaagent:" + p + "\"") && Installer.with(once, p).equals(once)
                && Installer.without(once).equals("-Xmx2G") && Installer.with(once, p.replace(".jar", "-1.2.0.jar")).equals("-Xmx2G \"-javaagent:" + p.replace(".jar", "-1.2.0.jar") + "\"") && Installer.with(null, p).equals("\"-javaagent:" + p + "\"");
        String dev = Installer.installedJar().getPath();
        String twice = Installer.with(Installer.with(null, dev), dev);
        ok &= twice.equals(Installer.with(null, dev)) && Installer.without(twice).isEmpty();
        System.out.println(ok ? "PASS existing settings preserved, no duplicates" : "FAIL " + once);
    }
}
