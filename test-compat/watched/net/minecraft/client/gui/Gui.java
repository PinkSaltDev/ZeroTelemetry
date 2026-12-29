package net.minecraft.client.gui;
import java.util.*;
import net.minecraft.client.gui.screens.Screen;
public class Gui { public Screen current; public void setScreen(Screen s){current=s; if(s!=null) s.init(854,480);} }
