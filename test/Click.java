import java.net.*; import java.nio.file.*;
public class Click {
    public static void main(String[] a) throws Exception {
        var cl = new URLClassLoader(new URL[]{Path.of(a[0]).toUri().toURL()}, ClassLoader.getPlatformClassLoader());
        Class.forName("com.mojang.authlib.yggdrasil.YggdrasilUserApiService", true, cl).getMethods();
        var g = cl.loadClass("org.lwjgl.glfw.GLFW"); var swap = g.getMethod("glfwSwapBuffers", long.class);
        swap.invoke(null, 1L);
        g.getField("cx").set(null, 820.0); g.getField("cy").set(null, 10.0); g.getField("mouse").set(null, 1);
        swap.invoke(null, 1L);
        Thread.sleep(7000);
        new ProcessBuilder("import", "-window", "root", a[1]).inheritIO().start().waitFor();
        ProcessHandle.current().descendants().forEach(ProcessHandle::destroy);
    }
}
