import java.lang.reflect.Field;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.OptionsScreen;
public class Scale {
    static void check(boolean ok,String message){System.out.println((ok?"PASS ":"FAIL ")+message);if(!ok)System.exit(1);}
    public static void main(String[] args)throws Exception{
        Minecraft.getInstance().setScreen(new OptionsScreen()); // records the live Minecraft class loader
        Class.forName("com.mojang.authlib.yggdrasil.YggdrasilUserApiService").getMethods();
        var service=Class.forName("com.mojang.authlib.yggdrasil.YggdrasilUserApiService");
        service.getMethod("newTelemetrySession",java.util.concurrent.Executor.class)
                .invoke(service.getConstructor().newInstance(),new Object[]{null});
        var glfw=Class.forName("org.lwjgl.glfw.GLFW");
        glfw.getMethod("glfwSwapBuffers",long.class).invoke(null,1L);
        Object indicator=System.getProperties().get("zerotelemetry.frame");
        Field scale=indicator.getClass().getDeclaredField("badgeScale"); scale.setAccessible(true);
        check(scale.getInt(indicator)==3,"indicator uses Minecraft's effective GUI scale");
    }
}
