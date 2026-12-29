package zt;

final class State {
    static volatile boolean seen, blocked;
    static volatile int level = 1;
    static volatile ClassLoader glfwLoader, minecraftLoader;
    static volatile boolean optionsScreenPatched, optionsButtonInstalled, badgeDrawn, windowSeen;
}
