package org.lwjgl.opengl;
public class GL30 {
    public static int bound = 7;
    public static void glBindFramebuffer(int t, int f) { bound = f; }
}
