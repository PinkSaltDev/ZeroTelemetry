import java.nio.file.*;
import java.util.*;
public class AgentUiObfuscated {
    static void check(boolean ok,String message){System.out.println((ok?"PASS ":"FAIL ")+message);if(!ok)System.exit(1);}
    static fim button(Object screen,String label){
        try { for(Object b:(Iterable<?>)screen.getClass().getMethod("aK_").invoke(screen))
            if(((wz)b.getClass().getMethod("z").invoke(b)).getString().equals(label)) return (fim)b;
        } catch(Exception e){throw new RuntimeException(e);} return null;
    }
    static int count(Object screen,String label){
        int n=0; try { for(Object b:(Iterable<?>)screen.getClass().getMethod("aK_").invoke(screen))
            if(((wz)b.getClass().getMethod("z").invoke(b)).getString().equals(label)) n++;
        } catch(Exception e){throw new RuntimeException(e);} return n;
    }
    public static void main(String[] args)throws Exception{
        fgo mc=fgo.Q(); fof title=new fof(); mc.a(title);
        frg options=new frg(title); mc.a(options);
        check(mc.current==options,"native Options screen remains active after the complete Screen init wrapper");
        check(options.initCompleted,"vanilla Options init finishes before initial button insertion");
        fim done=button(options,"Done");
        check(done!=null,"original Options screen Done control is preserved");
        fim entry=button(options,"ZeroTelemetry Settings");
        check(entry!=null,"ZeroTelemetry button is injected after native Options initialization");
        check(count(options,"ZeroTelemetry Settings")==1,"exactly one ZeroTelemetry entry is added");
        check(entry.E()+entry.w()<=done.E()-6 && entry.D()==done.D(),
              "button is centered directly above Done when the native layout leaves room");
        fim telemetry=button(options,"Telemetry Data...");
        check(entry.E()>=telemetry.E()+telemetry.w() || entry.E()+entry.w()<=telemetry.E(),
              "wide-window button does not overlap the final native options row");
        entry.press();
        Object settings=mc.current;
        check(settings!=null&&settings.getClass().getSimpleName().equals("ZeroTelemetrySettingsScreen"),"indicator/Options opens a generated Screen extending runtime class fod");
        check(button(settings,"Protection")!=null&&button(settings,"Indicator")!=null&&button(settings,"Activity")!=null
              &&button(settings,"Updates")!=null&&button(settings,"About")!=null,"five tabs built with runtime Button class fim");
        fhz graphics=new fhz(); settings.getClass().getMethod("a",fhz.class,int.class,int.class,float.class).invoke(settings,graphics,0,0,0f);
        check(graphics.text.stream().anyMatch(s->s.contains("Choose what ZeroTelemetry blocks")),"generated screen overrides obfuscated render method a");
        int headerIndex=graphics.text.indexOf("Choose what ZeroTelemetry blocks. Minecraft telemetry stays blocked on every level.");
        check(headerIndex>=0 && graphics.xs.get(headerIndex)==420,
              "long settings description uses GuiGraphics.drawCenteredString at the true screen center");
        button(settings,"Done").press();
        check(mc.current==options,"Done returns to prior Options screen through obfuscated setScreen method a");
        check(button(options,"Done")!=null && count(options,"ZeroTelemetry Settings")==1,
              "returning to Options preserves its original controls without duplicating the ZeroTelemetry entry");
        mc.a(options);
        check(mc.current==options && button(options,"Done")!=null && count(options,"ZeroTelemetry Settings")==1,
              "reopening Options preserves native controls and does not duplicate the injected entry");

        options.a(mc,434,262);
        fim smallEntry=button(options,"ZeroTelemetry Settings");
        fim smallDone=button(options,"Done");
        fim smallRow=button(options,"Telemetry Data...");
        check(smallEntry!=null && smallDone!=null && smallEntry.E()==smallDone.E()
              && smallEntry.D()+smallEntry.y()+6<=smallDone.D(),
              "short-window resize moves ZeroTelemetry and Done into a non-overlapping shared footer row");
        check(smallEntry.E()>=smallRow.E()+smallRow.w() || smallEntry.E()+smallEntry.w()<=smallRow.E(),
              "short-window footer does not cover the final native options row");
        check(count(options,"ZeroTelemetry Settings")==1,"resize rebuild adds exactly one settings button");

        options.a(mc,1920,1030);
        fim largeEntry=button(options,"ZeroTelemetry Settings");
        fim largeDone=button(options,"Done");
        check(largeEntry!=null && largeDone!=null && largeEntry.E()+largeEntry.w()<=largeDone.E()-6
              && largeEntry.D()==largeDone.D(),
              "large-window resize recalculates centered placement above Done");
        check(count(options,"ZeroTelemetry Settings")==1,"second resize does not duplicate the settings button");
        Class.forName("zt.UiHooks").getMethod("optionsInitialized", Object.class).invoke(null, options);
        check(count(options,"ZeroTelemetry Settings")==1,
              "repeated post-init callback cannot stack duplicate settings buttons");
        check(options.repositionCompleted,
              "OptionsScreen native repositionElements runs during resize before ZeroTelemetry repositions its button");

        Class<?> hooks=Class.forName("zt.UiHooks");
        hooks.getMethod("openFromIndicator").invoke(null);
        check(mc.current!=options&&mc.current.getClass().getSimpleName().equals("ZeroTelemetrySettingsScreen"),
              "HUD indicator action opens settings using the patched obfuscated current-screen tracker");
        Object indicatorSettings=mc.current;
        check((Boolean)hooks.getMethod("isSettingsOpen").invoke(null),
              "settings-open guard reports the generated settings screen as active");
        hooks.getMethod("openFromIndicator").invoke(null);
        check(mc.current==indicatorSettings,
              "second indicator activation is ignored instead of stacking a second settings screen");
        check(button(indicatorSettings,"Done")!=null,
              "single Done control remains available after repeated indicator activation");
        button(indicatorSettings,"Indicator").press();
        Object indicatorPage=mc.current;
        check(indicatorPage!=indicatorSettings && button(indicatorPage,"Toggle indicator visibility")!=null,
              "settings tab navigation still replaces the page without being blocked by duplicate-open protection");
        hooks.getMethod("openFromIndicator").invoke(null);
        check(mc.current==indicatorPage,
              "indicator remains inert on every ZeroTelemetry settings tab");
        button(indicatorPage,"Done").press();
        check(mc.current==options && !(Boolean)hooks.getMethod("isSettingsOpen").invoke(null),
              "closing the settings page clears the open state and returns to its original parent");
        hooks.getMethod("openFromIndicator").invoke(null);
        check(mc.current!=options && (Boolean)hooks.getMethod("isSettingsOpen").invoke(null),
              "indicator can open settings again after the previous settings screen is closed");
        Class.forName("zt.UiHooks").getMethod("screenChangedSafe", Object.class).invoke(null, new Object());
        Class.forName("zt.UiHooks").getMethod("screenChangedSafe", Object.class).invoke(null, new Object[]{null});
        check(true,"screen-transition callback is fail-open for ordinary and null screens");

        mc.a(title);
        int before = count(options,"ZeroTelemetry Settings");
        Class.forName("zt.UiHooks").getMethod("optionsInitialized", Object.class).invoke(null, options);
        check(count(options,"ZeroTelemetry Settings")==before,
              "stale OptionsScreen is not modified after Minecraft has returned to TitleScreen");
    }
}
