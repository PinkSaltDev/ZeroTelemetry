package net.minecraft.client.gui;
import java.util.*;
public class GuiGraphicsExtractor { public final List<String> text=new ArrayList<>(); public void fill(int a,int b,int c,int d,int color){text.add("#fill");} public void centeredText(Font f,String s,int x,int y,int c){text.add(s);} }
