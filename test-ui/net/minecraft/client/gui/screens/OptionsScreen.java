package net.minecraft.client.gui.screens;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.components.Button;
public class OptionsScreen extends Screen {
    public OptionsScreen(){super(Component.literal("Options"));}
    @Override protected void init(){
        super.init();
        layoutNativeControls();
    }
    @Override protected void repositionElements(){ layoutNativeControls(); }
    private void layoutNativeControls(){
        int rowY = height < 300 ? height - 56 : height - 90;
        for(Button b:children()){
            String label=b.getMessage().getString();
            if("Telemetry Data...".equals(label)) { b.setX(width/2-205); b.setY(rowY); b.setSize(200,20); }
            else if("Credits & Attribution...".equals(label)) { b.setX(width/2+5); b.setY(rowY); b.setSize(200,20); }
            else if("Done".equals(label)) { b.setX(width/2-100); b.setY(height-34); b.setSize(200,20); }
        }
        if(children().isEmpty()){
            addRenderableWidget(Button.builder(Component.literal("Telemetry Data..."), b -> {}).bounds(width/2-205,rowY,200,20).build());
            addRenderableWidget(Button.builder(Component.literal("Credits & Attribution..."), b -> {}).bounds(width/2+5,rowY,200,20).build());
            addRenderableWidget(Button.builder(Component.literal("Done"), b -> {}).bounds(width/2-100,height-34,200,20).build());
        }
    }
}
