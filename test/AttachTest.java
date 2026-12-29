package zt;
import java.io.*;
import java.nio.file.*;

/** The helper finds a game that was started without ZeroTelemetry and attaches it. */
public class AttachTest {
    static void check(boolean ok, String w) { System.out.println((ok ? "PASS " : "FAIL ") + w); if (!ok) System.exit(1); }

    public static void main(String[] args) throws Exception {
        String jar = args[0], classes = args[1];
        check(Attach.looksLikeGame("net.minecraft.client.main.Main --version 1.18.1 --accessToken abc"), "recognises the game");
        check(!Attach.looksLikeGame("org.gradle.launcher.daemon.bootstrap.GradleDaemon 8.1"), "ignores other Java programs");
        Path home = Files.createTempDirectory("zt-attach");
        System.setProperty("user.home", home.toString());
        System.setProperty("os.name", "Linux");
        Installer.home().mkdirs();
        Files.write(Watch.marker().toPath(), jar.getBytes("UTF-8"));
        Thread helper = new Thread(() -> { try { Watch.loop(100); } catch (Exception e) { throw new RuntimeException(e); } });
        helper.start();
        for (String early : new String[]{"starting", "loaded"}) {
            java.util.List<String> command = new java.util.ArrayList<>(java.util.Arrays.asList(
                    System.getProperty("java.home") + "/bin/java", "-Duser.home=" + home, "-cp", classes, "FakeGame",
                    "--accessToken", "test-secret"));
            if (early.equals("loaded")) command.add("load-first");
            ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true);
            builder.environment().remove("JAVA_TOOL_OPTIONS");
            Process game = builder.start();
            String out = new String(game.getInputStream().readAllBytes(), "UTF-8");
            game.waitFor();
            check(out.contains("RESULT disabled"), "helper attaches and telemetry is blocked (class " + (early.equals("loaded") ? "already loaded" : "not yet loaded") + ")");
        }
        Watch.stop();
        helper.join(3000);
        String log = new String(Files.readAllBytes(new File(Installer.home(), "diagnostic.log").toPath()), "UTF-8");
        check(!log.contains("test-secret"), "the command line is never logged");
    }
}
