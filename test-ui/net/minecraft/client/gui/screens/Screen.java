package net.minecraft.client.gui.screens;
import java.util.ArrayList; import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.Minecraft;
public class Screen {
    public int width=640, height=360;
    protected final Component title;
    private final List<Button> children = new ArrayList<>();
    public Screen(Component title){this.title=title;}
    public List<Button> children(){return children;}
    public <T extends Button> T addRenderableWidget(T button){children.add(button);return button;}
    protected void init(){children.clear();}
    protected void rebuildWidgets(){children.clear();init();}
    public final void init(Minecraft client, int width, int height){this.width=width;this.height=height;rebuildWidgets();}
    public void resize(Minecraft client,int width,int height){this.width=width;this.height=height;repositionElements();{Runnable t=(Runnable)System.getProperties().get("zerotelemetry.ui.tick"); if(t!=null) t.run();}}
    protected void repositionElements(){}
    public void render(GuiGraphics graphics,int mouseX,int mouseY,float delta) { }
    public void onClose(){ }
    public void invokeInit(Minecraft client){init(client,width,height);}
}
