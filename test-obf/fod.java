import java.util.ArrayList;
import java.util.List;

public class fod {
    public int m=840, n=450;
    protected final fhx o = new fhx();
    private final wz title;
    private final List<Object> widgets = new ArrayList<>();
    private boolean initialized;

    public fod(wz title){this.title=title;}
    protected void aT_(){widgets.clear();}

    // Official 1.21.1 Screen.init(Minecraft,int,int): first display calls the
    // subclass init method directly. It does NOT call rebuildWidgets/q().
    public final void b(fgo client, int width, int height){
        this.m=width; this.n=height;
        if (!initialized) {
            aT_();
            initialized=true;
        } else {
            c();
        }
    }

    // Official 1.21.1 Screen.clearAndInit()/rebuildWidgets().
    protected void q(){ aT_(); c(); }

    // OptionsScreen overrides c() as repositionElements(), called by resize.
    protected void c(){}

    // Official 1.21.1 Screen.resize(Minecraft,int,int).
    public void a(fgo client, int width, int height){
        this.m=width; this.n=height;
        c();
        {Runnable t=(Runnable)System.getProperties().get("zerotelemetry.ui.tick"); if(t!=null) t.run();}
    }

    @SuppressWarnings("unchecked") public <T extends fki> T c(T widget){widgets.add(widget);return widget;}
    public List<Object> aK_(){return widgets;}
    public void a(fhz graphics,int mouseX,int mouseY,float delta){}
    public void d(){}
}
