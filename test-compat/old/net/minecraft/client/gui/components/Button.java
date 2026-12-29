package net.minecraft.client.gui.components;
import java.util.*;
import net.minecraft.network.chat.Component;
public class Button extends AbstractWidget { public interface OnPress { void onPress(Button b); } private final OnPress press;
 public Button(int a,int b,int w,int h,Component m,OnPress p){x=a;y=b;width=w;height=h;message=m;press=p;} public void press(){press.onPress(this);} }
