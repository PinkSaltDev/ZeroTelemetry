import java.util.*;
public class Probe {
 static qs now(){return qm.n().current;}
 public static void openOptions(){qm.n().o(new qo());}
 public static String screen(){return now().getClass().getSimpleName();}
 public static List<String> labels(){List<String> l=new ArrayList<>();for(Object o:now().i())l.add(((ww)o).s().getString());return l;}
 public static void press(String label){for(Object o:new ArrayList<>(now().i()))if(((ww)o).s().getString().equals(label)){((wb)o).press();return;}throw new AssertionError("no button "+label);}
 public static void resize(int w,int h){qs s=now();s.c=w;s.d=h;for(Object o:s.i()){ww x=(ww)o;if(x.s().getString().equals("Done")){x.y(w/2-100);x.z(h-34);}}s.n2();}
 public static boolean apart(){ww a=null,b=null;for(Object o:now().i()){ww x=(ww)o;String l=x.s().getString();if(l.equals("Done"))a=x;if(l.startsWith("ZeroTelemetry"))b=x;}
  return a!=null&&b!=null&&(b.u()+b.x()+6==a.u()||b.u()==a.u()&&(b.t()+b.v()<=a.t()||a.t()+a.v()<=b.t()));}
 public static List<String> render(){wg g=new wg();now().l(g,0,0,0f);return g.text;}
}
