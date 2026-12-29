public class wz {
    private final String value;
    public wz(String value){ this.value=value; }
    public static wz b(String value){ return new wz(value); }
    public String getString(){ return value; }
}
