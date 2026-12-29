import java.util.*;
public class wb extends ww { final OnPress press;
 public interface OnPress { void onPress(wb b); }
 public static class B { wa m; OnPress p; int x,y,w,h;
  public B b(int a,int c,int d,int e){x=a;y=c;w=d;h=e;return this;} public wb make(){return new wb(m,p,x,y,w,h);} }
 public static B builder(wa m,OnPress p){B b=new B();b.m=m;b.p=p;return b;}
 wb(wa m,OnPress p,int a,int c,int d,int e){label=m;press=p;x=a;y=c;w=d;h=e;}
 public void press(){press.onPress(this);} }
