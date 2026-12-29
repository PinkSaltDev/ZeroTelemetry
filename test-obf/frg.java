public class frg extends fod {
    private final fod parent;
    public boolean repositionCompleted;
    public boolean initCompleted;

    public frg(fod parent){super(wz.b("Options"));this.parent=parent;}

    @Override protected void aT_(){
        super.aT_();
        initCompleted=true;
        int rowY = n < 300 ? n - 55 : 260;
        c(new fim(wz.b("Telemetry Data..."), b -> {}, Math.max(8, m/2-210), rowY, 190, 20));
        c(new fim(wz.b("Credits & Attribution..."), b -> {}, Math.min(m-198, m/2+18), rowY, 190, 20));
        c(new fim(wz.b("Done"), b -> {}, m/2-100, n-34, 200, 20));
    }

    // Official 1.21.1 OptionsScreen.c() = repositionElements(). This layout
    // pass resets native controls; the agent's post-return hook then moves its
    // already-existing ZeroTelemetry button into the newly available layout.
    @Override protected void c(){
        repositionCompleted=true;
        int rowY = n < 300 ? n - 55 : 260;
        for(Object child:aK_()) if(child instanceof fim){
            fim button=(fim)child;
            String label=button.z().getString();
            if("Telemetry Data...".equals(label)) button.a(Math.max(8,m/2-210),rowY,190,20);
            else if("Credits & Attribution...".equals(label)) button.a(Math.min(m-198,m/2+18),rowY,190,20);
            else if("Done".equals(label)) button.a(m/2-100,n-34,200,20);
        }
    }

    @Override public void d(){fgo.Q().a(parent);}
}
