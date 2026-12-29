public class fgo {
    private static final fgo INSTANCE = new fgo();
    public fod current;
    public static fgo Q(){return INSTANCE;}
    public void a(fod screen){
        current=screen;
        if(screen!=null) screen.b(this, 840, 450);
        {Runnable t=(Runnable)System.getProperties().get("zerotelemetry.ui.tick"); if(t!=null) t.run();}
    }
}
