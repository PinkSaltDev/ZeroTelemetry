package compat;
import java.util.*; import net.minecraft.client.Minecraft; import net.minecraft.client.gui.screens.Screen; import net.minecraft.client.gui.components.Button;
public class Probe {
 static Screen now(){return Minecraft.getInstance().gui.current;}
 public static void openOptions(){Minecraft.getInstance().gui.setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen());}
 public static String screen(){return now().getClass().getSimpleName();}
 public static List<String> labels(){List<String> l=new ArrayList<>();for(Object o:now().children())l.add(((Button)o).getMessage().getString());return l;}
 public static void press(String label){for(Object o:new ArrayList<>(now().children()))if(((Button)o).getMessage().getString().equals(label)){((Button)o).press();return;}throw new AssertionError("no button "+label);}
 public static void resize(int w,int h){now().init(w,h);}
 public static boolean apart(){Button a=null,b=null;for(Object o:now().children()){Button x=(Button)o;String l=x.getMessage().getString();if(l.equals("Done"))a=x;if(l.startsWith("ZeroTelemetry"))b=x;}
  return a!=null&&b!=null&&(b.getY()+b.getHeight()+6==a.getY()||b.getY()==a.getY()&&(b.getX()+b.getWidth()<=a.getX()||a.getX()+a.getWidth()<=b.getX()));}
 public static void openTitle(){Minecraft.getInstance().gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());}
 public static List<String> render(){net.minecraft.client.gui.GuiGraphicsExtractor g=new net.minecraft.client.gui.GuiGraphicsExtractor();now().extractRenderState(g,0,0,0f);return g.text;}
}
