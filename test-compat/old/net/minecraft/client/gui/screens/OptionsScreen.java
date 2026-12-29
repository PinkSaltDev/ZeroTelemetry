package net.minecraft.client.gui.screens;
import java.util.*;
import net.minecraft.client.gui.components.Button; import net.minecraft.network.chat.TextComponent;
public class OptionsScreen extends Screen { public OptionsScreen(){super(new TextComponent("Options"));}
 @Override protected void init(){addRenderableWidget(new Button(width/2-100,height-34,200,20,new TextComponent("Done"),b->{}));} }
