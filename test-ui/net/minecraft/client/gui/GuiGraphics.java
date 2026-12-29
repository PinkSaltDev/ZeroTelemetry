package net.minecraft.client.gui;
import java.util.ArrayList; import java.util.List;
public class GuiGraphics {
    public final List<String> text = new ArrayList<>();
    public final List<Integer> centeredX = new ArrayList<>();
    public void drawCenteredString(Font font, String value, int centerX, int y, int color) {
        text.add(value); centeredX.add(centerX);
    }
    public int drawString(Font font, String value, int x, int y, int color) { text.add(value); return x; }
}
