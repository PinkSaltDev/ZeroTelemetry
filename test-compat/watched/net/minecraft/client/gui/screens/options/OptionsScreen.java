package net.minecraft.client.gui.screens.options;
import java.util.*;
import net.minecraft.client.gui.screens.Screen; import net.minecraft.client.gui.components.Button; import net.minecraft.network.chat.Component;
public class OptionsScreen extends Screen { public OptionsScreen(){super(Component.literal("Options"));}
 @Override protected void init(){addRenderableWidget(Button.builder(Component.literal("Done"),b->{}).bounds(width/2-100,height-34,200,20).build());} }
