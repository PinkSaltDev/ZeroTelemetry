package net.minecraft.client;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.Font;
public class Minecraft {
    private static final Minecraft INSTANCE = new Minecraft();
    public final Font font = new Font();
    private final Window window = new Window();
    public Window getWindow(){return window;}
    public Screen screen;
    public static Minecraft getInstance(){return INSTANCE;}
    public void setScreen(Screen value){screen=value;if(value!=null)value.invokeInit(this);{Runnable t=(Runnable)System.getProperties().get("zerotelemetry.ui.tick"); if(t!=null) t.run();}}
}
