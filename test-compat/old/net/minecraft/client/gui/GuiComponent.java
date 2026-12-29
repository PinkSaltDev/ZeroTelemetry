package net.minecraft.client.gui;
import java.util.*;
import com.mojang.blaze3d.vertex.PoseStack;
public class GuiComponent { public static void fill(PoseStack p,int a,int b,int c,int d,int color){p.text.add("#fill");} public static void drawCenteredString(PoseStack p,Font f,String s,int x,int y,int c){p.text.add(s);} public static void drawString(PoseStack p,Font f,String s,int x,int y,int c){p.text.add(s);} }
