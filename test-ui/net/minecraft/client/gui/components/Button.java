package net.minecraft.client.gui.components;
import net.minecraft.network.chat.Component;
public final class Button {
    public interface OnPress { void onPress(Button button); }
    public static Builder builder(Component text, OnPress press) { return new Builder(text, press); }
    private final Component message; private final OnPress press;
    private int x,y,width,height;
    private Button(Component m, OnPress p, int x, int y, int w, int h) { message=m; press=p; this.x=x; this.y=y; width=w; height=h; }
    public Component getMessage(){ return message; }
    public int getX(){ return x; } public void setX(int value){x=value;}
    public int getY(){ return y; } public void setY(int value){y=value;}
    public int getWidth(){ return width; } public int getHeight(){ return height; }
    public void setSize(int width,int height){this.width=width;this.height=height;}
    public void press(){ press.onPress(this); }
    public static final class Builder {
        private final Component message; private final OnPress press;
        private int x,y,w=200,h=20;
        Builder(Component m, OnPress p){message=m;press=p;}
        public Builder bounds(int x,int y,int w,int h){this.x=x;this.y=y;this.w=w;this.h=h;return this;}
        public Button build(){return new Button(message,press,x,y,w,h);}
    }
}
