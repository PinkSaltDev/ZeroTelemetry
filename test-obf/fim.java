public class fim implements fki {
    public interface c { void a(fim button); }
    public static class a {
        private final wz message; private final c callback; private int x,y,w=200,h=20;
        public a(wz message,c callback){this.message=message;this.callback=callback;}
        public a a(int x,int y,int w,int h){this.x=x;this.y=y;this.w=w;this.h=h;return this;}
        public fim a(){return new fim(message,callback,x,y,w,h);}
    }
    private final wz message; private final c callback;
    private int x,y,w,h;
    public fim(wz message,c callback,int x,int y,int w,int h){this.message=message;this.callback=callback;this.x=x;this.y=y;this.w=w;this.h=h;}
    public static a a(wz message,c callback){return new a(message,callback);}
    public wz z(){return message;}
    public int D(){return x;} public void m(int value){x=value;}
    public int E(){return y;} public void n(int value){y=value;}
    public int y(){return w;} public int w(){return h;}
    public void b(int width,int height){this.w=width;this.h=height;}
    public void a(int x,int y,int width,int height){this.x=x;this.y=y;this.w=width;this.h=height;}
    public void press(){callback.a(this);}
}
