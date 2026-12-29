import java.net.*; import java.nio.file.*;
public class Ui {
    static void check(boolean ok, String w) { System.out.println((ok ? "PASS " : "FAIL ") + w); }
    public static void main(String[] a) throws Exception {
        var cl = new URLClassLoader(new URL[]{Path.of(a[0]).toUri().toURL()}, ClassLoader.getPlatformClassLoader());
        Class.forName("com.mojang.authlib.yggdrasil.YggdrasilUserApiService", true, cl).getMethods()[0].getName();
        var svc = cl.loadClass("com.mojang.authlib.yggdrasil.YggdrasilUserApiService");
        svc.getMethod("newTelemetrySession", java.util.concurrent.Executor.class).invoke(svc.getConstructor().newInstance(), new Object[]{null});
        var g = cl.loadClass("org.lwjgl.glfw.GLFW"); var gl = cl.loadClass("org.lwjgl.opengl.GL11");
        var swap = g.getMethod("glfwSwapBuffers", long.class);
        Path home = Path.of(System.getProperty("user.home"), ".zerotelemetry");
        g.getField("cursor").set(null, 0x34001);
        swap.invoke(null, 1L);
        Files.write(home.resolve("saved"), new byte[0]); Thread.sleep(600);
        java.util.Arrays.fill((int[]) gl.getField("pixels").get(null), 0x335533);
        swap.invoke(null, 1L);
        var img = new java.awt.image.BufferedImage(854, 480, 1);
        img.setRGB(0, 0, 854, 480, (int[]) gl.getField("pixels").get(null), 0, 854);
        javax.imageio.ImageIO.write(img, "png", new java.io.File(a[1]));
        check(img.getRGB(848, 470) != 0xff335533, "saved pop-up drawn bottom right");
        Thread.sleep(5100); java.util.Arrays.fill((int[]) gl.getField("pixels").get(null), 0);
        swap.invoke(null, 1L);
        check(((int[]) gl.getField("pixels").get(null))[470 * 854 + 848] == 0, "pop-up gone after 5 seconds");
        Files.write(home.resolve("hide-indicator"), new byte[0]); Thread.sleep(600);
        int before = (int) gl.getField("draws").get(null); swap.invoke(null, 1L);
        check((int) gl.getField("draws").get(null) == before, "hiding applies while running");
        Files.write(home.resolve("quit"), new byte[0]); Thread.sleep(600); swap.invoke(null, 1L);
        check((boolean) g.getField("closing").get(null) && !Files.exists(home.resolve("quit")), "close request honored once");
    }
}
