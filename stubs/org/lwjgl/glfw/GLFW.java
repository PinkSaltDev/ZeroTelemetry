package org.lwjgl.glfw;
public class GLFW {
    public static int key; public static String title;
    public static int mouse; public static double cx, cy;
    public static int glfwGetMouseButton(long w, int b) { return mouse; }
    public static int cursor = 0x34003; public static boolean closing;
    public static int glfwGetInputMode(long w, int m) { return cursor; }
    public static void glfwSetWindowShouldClose(long w, boolean b) { closing = b; }
    public static void glfwGetCursorPos(long w, double[] x, double[] y) { x[0] = cx; y[0] = cy; }
    public static void glfwGetWindowSize(long w, int[] a, int[] b) { a[0] = 854; b[0] = 480; }
    public static void glfwSwapBuffers(long w) { }
    public static void glfwSetWindowTitle(long w, CharSequence t) { title = t.toString(); }
    public static int glfwGetKey(long w, int k) { return key; }
    public static void glfwGetFramebufferSize(long w, int[] a, int[] b) { a[0] = 854; b[0] = 480; }
}
