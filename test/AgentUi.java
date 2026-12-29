import java.nio.file.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.components.Button;
public class AgentUi {
    static void check(boolean ok,String message){System.out.println((ok?"PASS ":"FAIL ")+message);if(!ok)System.exit(1);}
    static Button button(Object screen,String label){
        try {
            for(Object b:(Iterable<?>)screen.getClass().getMethod("children").invoke(screen))
                if(((net.minecraft.client.gui.components.Button)b).getMessage().getString().equals(label))return (Button)b;
        } catch(Exception e){throw new RuntimeException(e);} return null;
    }
    public static void main(String[] args)throws Exception{
        Minecraft mc=Minecraft.getInstance();
        OptionsScreen options=new OptionsScreen(); mc.setScreen(options);
        Button entry=button(options,"ZeroTelemetry Settings");
        check(entry!=null,"native ZeroTelemetry button injected into Options screen");
        Button done=button(options,"Done");
        check(entry.getY()+entry.getHeight()<=done.getY()-6 && entry.getX()==done.getX(),
              "settings button is centered directly above Done when there is room");
        Button telemetry=button(options,"Telemetry Data...");
        check(entry.getY()>=telemetry.getY()+telemetry.getHeight() || entry.getY()+entry.getHeight()<=telemetry.getY(),
              "settings button does not overlap the final native options row");
        entry.press();
        Object settings=mc.screen;
        check(settings!=null&&settings.getClass().getName().endsWith("ZeroTelemetrySettingsScreen"),"indicator/menu entry opens generated Minecraft Screen");
        check(button(settings,"Protection")!=null&&button(settings,"Indicator")!=null&&button(settings,"Activity")!=null
                &&button(settings,"Updates")!=null&&button(settings,"About")!=null,"five native settings tabs created");
        Button strict=button(settings,"Strict"); strict.press();
        String level=Files.readString(Path.of(System.getProperty("user.home"),".zerotelemetry","level")).trim();
        check(level.equals("3"),"Strict selection saved to the live configuration");
        check(mc.screen==settings,"settings remain inside Minecraft after changing protection");
        GuiGraphics graphics=new GuiGraphics();
        settings.getClass().getMethod("render",GuiGraphics.class,int.class,int.class,float.class).invoke(settings,graphics,0,0,0f);
        check(graphics.text.stream().anyMatch(s->s.contains("requires a Minecraft restart")),"restart-required warning rendered in native screen");
        int headerIndex=graphics.text.indexOf("Choose what ZeroTelemetry blocks. Minecraft telemetry stays blocked on every level.");
        check(headerIndex>=0 && graphics.centeredX.get(headerIndex)==((net.minecraft.client.gui.screens.Screen)settings).width/2,
              "settings description uses the native centered-string renderer at the screen midpoint");
        button(settings,"Indicator").press();
        check(button(mc.screen,"Toggle indicator visibility")!=null,"indicator controls are available in-game");
        button(mc.screen,"Change indicator position").press();
        check(Files.exists(Path.of(System.getProperty("user.home"),".zerotelemetry","indicator-position")),"indicator position preference saved");
        ((net.minecraft.client.gui.screens.Screen)mc.screen).onClose();
        check(mc.screen==options,"closing settings returns to the previous Minecraft screen");
        options.resize(mc,434,262);
        Button smallEntry=button(options,"ZeroTelemetry Settings");
        Button smallDone=button(options,"Done");
        check(smallEntry!=null && smallDone!=null && smallEntry.getY()==smallDone.getY()
              && smallEntry.getX()+smallEntry.getWidth()+6<=smallDone.getX(),
              "short-window resize lays out the settings entry beside Done without overlap");
        check(button(options,"Telemetry Data...").getY()+button(options,"Telemetry Data...").getHeight()<=smallEntry.getY(),
              "short-window footer remains clear of native option rows");
        options.resize(mc,960,515);
        Button largeEntry=button(options,"ZeroTelemetry Settings");
        Button largeDone=button(options,"Done");
        check(largeEntry!=null && largeDone!=null && largeEntry.getY()+largeEntry.getHeight()<=largeDone.getY()-6
              && largeEntry.getX()==largeDone.getX(),
              "large-window resize re-centers the settings entry above Done");
    }
}
