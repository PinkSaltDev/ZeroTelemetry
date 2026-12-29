package net.minecraft.client.gui.components;
import java.util.*;
import net.minecraft.network.chat.Component;
public class Button { public interface OnPress { void onPress(Button b); } private final Component m; private final OnPress p; int x,y,w,h;
 public static class Builder { Component m; OnPress p; int x,y,w,h; public Builder bounds(int a,int b,int c,int d){x=a;y=b;w=c;h=d;return this;} public Button build(){return new Button(this);} }
 public static Builder builder(Component m,OnPress p){Builder b=new Builder();b.m=m;b.p=p;return b;}
 private Button(Builder b){m=b.m;p=b.p;x=b.x;y=b.y;w=b.w;h=b.h;} public Component getMessage(){return m;} public void press(){p.onPress(this);}
 public int getX(){return x;} public int getY(){return y;} public int getWidth(){return w;} public int getHeight(){return h;} public void setX(int v){x=v;} public void setY(int v){y=v;} public void setSize(int a,int b){w=a;h=b;} }
