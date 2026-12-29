package net.minecraft.client;
import java.util.*;
import net.minecraft.client.gui.screens.Screen;
public class Minecraft { private static final Minecraft I=new Minecraft(); public Screen current; public static Minecraft getInstance(){return I;}
 public void setScreen(Screen s){current=s; if(s!=null) s.init(this,854,480);} }
