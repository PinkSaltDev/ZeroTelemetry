package net.minecraft.client.gui.components;
import java.util.*;
import net.minecraft.network.chat.Component;
public class AbstractWidget { public int x,y; protected int width,height; protected Component message; public Component getMessage(){return message;} public int getWidth(){return width;} public int getHeight(){return height;} public void setWidth(int w){width=w;} }
