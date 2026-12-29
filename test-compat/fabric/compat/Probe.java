package compat;
import net.minecraft.*;
import java.util.*;
public class Probe {
 static class_437 now(){return class_310.method_18().current;}
 public static void openOptions(){class_310.method_18().method_19(new class_429());}
 public static String screen(){return now().getClass().getSimpleName();}
 public static List<String> labels(){List<String> l=new ArrayList<>();for(Object o:now().method_15())l.add(((class_339)o).method_5().getString());return l;}
 public static void press(String label){for(Object o:new ArrayList<>(now().method_15()))if(((class_339)o).method_5().getString().equals(label)){((class_4185)o).press();return;}throw new AssertionError("no button "+label);}
 public static void resize(int w,int h){class_437 s=now();s.field_1=w;s.field_2=h;for(Object o:s.method_15()){class_339 x=(class_339)o;if(x.method_5().getString().equals("Done")){x.method_10(w/2-100);x.method_11(h-34);}}s.method_98();}
 public static boolean apart(){class_339 a=null,b=null;for(Object o:now().method_15()){class_339 x=(class_339)o;String l=x.method_5().getString();if(l.equals("Done"))a=x;if(l.startsWith("ZeroTelemetry"))b=x;}
  return a!=null&&b!=null&&(b.method_7()+b.method_9()+6==a.method_7()||b.method_7()==a.method_7()&&(b.method_6()+b.method_8()<=a.method_6()||a.method_6()+a.method_8()<=b.method_6()));}
 public static List<String> render(){class_332 g=new class_332();now().method_16(g,0,0,0f);return g.text;}
}
