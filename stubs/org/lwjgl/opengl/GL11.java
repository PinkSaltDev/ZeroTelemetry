package org.lwjgl.opengl;
public class GL11 {
    public static int[] pixels = new int[854 * 480], box = {1, 2, 3, 4};
    public static float[] color = {.5f, .5f, .5f, .5f};
    public static boolean scissor; public static int draws;
    public static void glGetIntegerv(int p, int[] v) { if (p == 0x0C10) System.arraycopy(box, 0, v, 0, 4); else java.util.Arrays.fill(v, 1); }
    public static void glGetFloatv(int p, float[] v) { System.arraycopy(color, 0, v, 0, 4); }
    public static boolean glIsEnabled(int c) { return scissor; }
    public static int glGetInteger(int p) { return 7; }
    public static void glColorMask(boolean a, boolean b, boolean c, boolean d) { }
    public static void glEnable(int c) { scissor = true; }
    public static void glDisable(int c) { scissor = false; }
    public static void glScissor(int x, int y, int w, int h) { box = new int[]{x, y, w, h}; }
    public static void glClearColor(float r, float g, float b, float a) { color = new float[]{r, g, b, a}; }
    public static void glClear(int m) {
        draws++;
        int rgb = ((int) (color[0] * 255) << 16) | ((int) (color[1] * 255) << 8) | (int) (color[2] * 255);
        for (int y = box[1]; y < box[1] + box[3]; y++)
            for (int x = box[0]; x < box[0] + box[2]; x++) pixels[(479 - y) * 854 + x] = rgb;
    }
}
