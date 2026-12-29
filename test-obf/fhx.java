public class fhx {
    // 1.21.1 official mappings: a(String) is bidirectionalShaping; b(String) is width.
    public String a(String value) { return value; }
    public int b(String value) { return value.length() * 6; }
}
