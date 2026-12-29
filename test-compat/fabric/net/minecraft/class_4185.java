package net.minecraft;
import java.util.*;
public class class_4185 extends class_339 { final OnPress press;
 public interface OnPress { void onPress(class_4185 b); }
 public static class B { class_2561 m; OnPress p; int x,y,w,h;
  public B b(int a,int c,int d,int e){x=a;y=c;w=d;h=e;return this;} public class_4185 make(){return new class_4185(m,p,x,y,w,h);} }
 public static B builder(class_2561 m,OnPress p){B b=new B();b.m=m;b.p=p;return b;}
 class_4185(class_2561 m,OnPress p,int a,int c,int d,int e){label=m;press=p;x=a;y=c;w=d;h=e;}
 public void press(){press.onPress(this);} }
