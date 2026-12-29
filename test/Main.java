import java.net.*; import java.nio.file.*; import java.util.Arrays;
public class Main {
    static ClassLoader cl;
    static Class<?> c(String n) throws Exception { return cl.loadClass(n); }
    static Object f(String cls, String n) throws Exception { return c(cls).getField(n).get(null); }
    static void check(boolean ok, String what) { System.out.println((ok ? "PASS " : "FAIL ") + what); if (!ok) System.exit(1); }
    public static void main(String[] a) throws Exception {
        cl = new URLClassLoader(new URL[]{Path.of(a[0]).toUri().toURL()}, ClassLoader.getPlatformClassLoader());
        var glfw = c("org.lwjgl.glfw.GLFW");
        var swap = glfw.getMethod("glfwSwapBuffers", long.class);
        String gl = "org.lwjgl.opengl.GL11";
        swap.invoke(null, 1L);
        check((int) f(gl, "draws") == 0, "no badge before Minecraft's code loads");
        var svc = c("com.mojang.authlib.yggdrasil.YggdrasilUserApiService");
        var s = svc.getMethod("newTelemetrySession", java.util.concurrent.Executor.class).invoke(svc.getConstructor().newInstance(), new Object[]{null});
        check(c("com.mojang.authlib.minecraft.TelemetrySession").getMethod("send").invoke(s).equals("disabled"), "session sends nothing");
        swap.invoke(null, 1L);
        check((int) f(gl, "draws") > 50, "badge drawn");
        var drawnFlag = Class.forName("zt.State").getDeclaredField("badgeDrawn");
        drawnFlag.setAccessible(true);
        check(drawnFlag.getBoolean(null), "drawn badge is recorded, so no second indicator is added");
        check(!(boolean) f(gl, "scissor") && Arrays.equals((int[]) f(gl, "box"), new int[]{1,2,3,4})
              && ((float[]) f(gl, "color"))[0] == .5f && (int) f("org.lwjgl.opengl.GL30", "bound") == 7, "graphics state restored");
        var img = new java.awt.image.BufferedImage(854, 480, 1);
        img.setRGB(0, 0, 854, 480, (int[]) f(gl, "pixels"), 0, 854);
        javax.imageio.ImageIO.write(img.getSubimage(694, 0, 160, 30), "png", new java.io.File(a[1]));
        glfw.getMethod("glfwSetWindowTitle", long.class, CharSequence.class).invoke(null, 1L, "Minecraft 26.2");
        check(f("org.lwjgl.glfw.GLFW", "title").equals("Minecraft 26.2 [ZeroTelemetry: blocked]"), "GLFW title tagged");
        c("org.lwjgl.sdl.SDLVideo").getMethod("SDL_SetWindowTitle", long.class, CharSequence.class).invoke(null, 1L, "Minecraft 26.4");
        check(f("org.lwjgl.sdl.SDLVideo", "title").equals("Minecraft 26.4 [ZeroTelemetry: blocked]"), "SDL title tagged");
        int before = (int) f(gl, "draws");
        glfw.getField("key").set(null, 1); swap.invoke(null, 1L); swap.invoke(null, 1L);
        check((int) f(gl, "draws") == before, "F8 hides badge (holding does not flicker)");
        glfw.getField("key").set(null, 0); swap.invoke(null, 1L);
        glfw.getField("key").set(null, 1); swap.invoke(null, 1L);
        check((int) f(gl, "draws") > before, "F8 shows it again");
    }
}
