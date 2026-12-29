package zt;
import java.io.File;
import java.nio.file.*;

/** New launcher profiles, the profile helper, version detection, Forge names and the crash guard. */
public class Helper {
    static void check(boolean ok, String w) { System.out.println((ok ? "PASS " : "FAIL ") + w); if (!ok) System.exit(1); }
    static String read(File f) throws Exception { return new String(Files.readAllBytes(f.toPath()), "UTF-8"); }

    public static void main(String[] a) throws Exception {
        Path home = Files.createTempDirectory("zt-helper");
        System.setProperty("user.home", home.toString());
        System.setProperty("os.name", "Linux");
        File profiles = new File(home.toFile(), ".minecraft/launcher_profiles.json");
        profiles.getParentFile().mkdirs();
        Installer.home().mkdirs();
        Files.write(profiles.toPath(), "{\"profiles\":{\"a\":{\"name\":\"first\"}}}".getBytes("UTF-8"));
        File jar = Installer.installedJar();
        Files.write(jar.toPath(), new byte[]{1});
        Files.write(Watch.marker().toPath(), jar.getPath().getBytes("UTF-8"));
        java.util.concurrent.atomic.AtomicInteger notices = new java.util.concurrent.atomic.AtomicInteger();
        Watch.notice = notices::incrementAndGet;
        Thread helper = new Thread(() -> { try { Watch.loop(20); } catch (Exception e) { throw new RuntimeException(e); } });
        helper.start();
        Thread.sleep(400);
        check(read(profiles).contains("-javaagent:"), "helper covers existing profiles");
        check(notices.get() == 0, "no message for profiles found at start");
        Files.write(profiles.toPath(), "{\"profiles\":{\"a\":{\"name\":\"first\"},\"b\":{\"name\":\"made later\",\"javaArgs\":\"-Xmx8G\"}}}".getBytes("UTF-8"));
        Thread.sleep(400);
        check(read(profiles).split("-javaagent:", -1).length == 3 && read(profiles).contains("-Xmx8G"), "helper covers a profile made after installation");
        check(notices.get() == 1, "one message asks to restart the launcher");
        Watch.stop();
        helper.join(2000);
        check(!helper.isAlive(), "helper stops on request");

        Game g = Game.detect("net.minecraft.client.main.Main --version 1.21.1 --accessToken x", "", false);
        check(g.version.equals("1.21.1") && g.loader.equals("vanilla") && g.naming == Game.Naming.OBFUSCATED, "detects vanilla");
        g = Game.detect("cpw.mods.bootstraplauncher.BootstrapLauncher --launchTarget forgeclient --fml.mcVersion 1.20.1 --fml.forgeVersion 47.4.32", "", false);
        check(g.version.equals("1.20.1") && g.loader.equals("forge") && g.naming == Game.Naming.SRG, "detects older Forge");
        g = Game.detect("BootstrapLauncher --fml.neoForgeVersion 21.1.0 --fml.mcVersion 1.21.1", "", false);
        check(g.loader.equals("neoforge") && g.naming == Game.Naming.MOJANG, "detects NeoForge");
        g = Game.detect("net.fabricmc.loader.impl.launch.knot.KnotClient --version fabric-loader-0.16.5-1.20.4", "", false);
        check(g.version.equals("1.20.4") && g.loader.equals("fabric") && g.naming == Game.Naming.INTERMEDIARY, "detects Fabric");
        check(Game.detect("Main", "{\"id\":\"26.3\"}", false).naming == Game.Naming.MOJANG, "26.x uses readable names");
        check(!Game.isMinecraft("org.example.Server --version 1.2.3", "", false), "other Java programs are left alone");

        Mappings.Official official = Mappings.Official.parse("net.minecraft.client.gui.screens.Screen -> fod:\n    1:2:void onClose() -> d\n    int width -> m\n");
        Names forge = official.translate("test", Mappings.Bridge.tsrg("tsrg2 obf srg id\nfod net/minecraft/src/C_1_ 1\n\tm f_2_ 2\n\td ()V m_3_ 3\n"));
        check(forge.method(Names.SCREEN, "onClose", "").equals("m_3_") && forge.type(Names.SCREEN).equals(Names.SCREEN), "Forge SRG names translated");

    }
}
