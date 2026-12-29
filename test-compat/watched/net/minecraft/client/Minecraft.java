package net.minecraft.client;
import java.util.*;
import net.minecraft.client.gui.Gui;
public class Minecraft implements java.util.concurrent.Executor { public synchronized void execute(Runnable r){r.run();} private static final Minecraft I=new Minecraft(); public final Gui gui=new Gui(); public static Minecraft getInstance(){return I;} }
