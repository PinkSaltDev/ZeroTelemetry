package compat;
import java.util.*; import net.minecraft.client.Minecraft; import net.minecraft.client.gui.screens.Screen; import net.minecraft.client.gui.components.Button;
public class Probe {
 static Screen now(){return Minecraft.getInstance().current;}
 public static void openOptions(){Minecraft.getInstance().setScreen(new net.minecraft.client.gui.screens.OptionsScreen());}
 public static String screen(){return now().getClass().getSimpleName();}
 public static List<String> labels(){List<String> l=new ArrayList<>();for(Object o:now().children())l.add(((Button)o).getMessage().getString());return l;}
 public static void press(String label){for(Object o:new ArrayList<>(now().children()))if(((Button)o).getMessage().getString().equals(label)){((Button)o).press();return;}throw new AssertionError("no button "+label);}
 public static void resize(int w,int h){now().init(Minecraft.getInstance(),w,h);}
 public static boolean apart(){Button a=null,b=null;for(Object o:now().children()){Button x=(Button)o;String l=x.getMessage().getString();if(l.equals("Done"))a=x;if(l.startsWith("ZeroTelemetry"))b=x;}
  return a!=null&&b!=null&&(b.y+b.getHeight()+6==a.y||b.y==a.y&&(b.x+b.getWidth()<=a.x||a.x+a.getWidth()<=b.x));}
 public static void openTitle(){Minecraft.getInstance().setScreen(new net.minecraft.client.gui.screens.Screen(null));}
 public static List<String> render(){com.mojang.blaze3d.vertex.PoseStack g=new com.mojang.blaze3d.vertex.PoseStack();now().render(g,0,0,0f);if(g.backgrounds!=1) throw new AssertionError("background");return g.text;}
}
