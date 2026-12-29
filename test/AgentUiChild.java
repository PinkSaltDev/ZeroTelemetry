import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.lang.reflect.*;
import java.util.*;

/** Proves the injected UI bridge works when Minecraft lives in a child loader. */
public class AgentUiChild {
    static void check(boolean ok,String message){System.out.println((ok?"PASS ":"FAIL ")+message);if(!ok)System.exit(1);}
    static Object button(Object screen,String label)throws Exception{
        for(Object b:(Iterable<?>)screen.getClass().getMethod("children").invoke(screen)){
            Object msg=b.getClass().getMethod("getMessage").invoke(b);
            if(msg.getClass().getMethod("getString").invoke(msg).equals(label))return b;
        }
        return null;
    }
    public static void main(String[] args)throws Exception{
        URLClassLoader gameLoader=new URLClassLoader(new URL[]{Path.of(args[0]).toUri().toURL()},ClassLoader.getPlatformClassLoader());
        Class<?> mcType=Class.forName("net.minecraft.client.Minecraft",true,gameLoader);
        Object mc=mcType.getMethod("getInstance").invoke(null);
        Class<?> optionsType=Class.forName("net.minecraft.client.gui.screens.OptionsScreen",true,gameLoader);
        Object options=optionsType.getConstructor().newInstance();
        mcType.getMethod("setScreen",Class.forName("net.minecraft.client.gui.screens.Screen",true,gameLoader)).invoke(mc,options);
        Object settingsButton=button(options,"ZeroTelemetry Settings");
        check(settingsButton!=null,"Options hook works when Minecraft is in a child class loader");
        settingsButton.getClass().getMethod("press").invoke(settingsButton);
        Object settings=mcType.getField("screen").get(mc);
        check(settings!=null&&settings.getClass().getName().endsWith("ZeroTelemetrySettingsScreen"),"generated native Screen loads in the Minecraft child loader");
        check(button(settings,"Protection")!=null&&button(settings,"About")!=null,"settings widgets bridge into the child loader");
        settings.getClass().getMethod("onClose").invoke(settings);
        check(mcType.getField("screen").get(mc)==options,"child-loader screen returns to its parent");
        gameLoader.close();
    }
}
