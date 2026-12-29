package org.lwjgl.sdl;
public class SDLVideo {
    public static String title;
    public static boolean SDL_SetWindowTitle(long w, CharSequence t) { title = t.toString(); return true; }
}
