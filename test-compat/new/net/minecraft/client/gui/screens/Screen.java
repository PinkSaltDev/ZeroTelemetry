package net.minecraft.client.gui.screens;
import java.util.*;
import net.minecraft.client.gui.*; import net.minecraft.network.chat.Component;
public class Screen { public int width=854,height=480; protected Font font=new Font(); private final List<Object> widgets=new ArrayList<>();
 public Screen(Component t){} protected void init(){} public final void init(int a,int b){width=a;height=b;widgets.clear();init();}
 public <T> T addRenderableWidget(T t){widgets.add(t);return t;} public List<Object> children(){return widgets;}
 public void extractRenderState(GuiGraphicsExtractor g,int a,int b,float c){} public void onClose(){} }
