package zt;
public class Rules {
    public static void main(String[] a) {
        boolean ok = !Network.refuse(3, "sessionserver.mojang.com", true) && !Network.refuse(3, "textures.minecraft.net", true)
            && Network.refuse(3, "evilmojang.com", true) && !Network.refuse(3, "play.example.net", false)
            && Network.refuse(2, "o1.ingest.sentry.io", false) && !Network.refuse(2, "example.com", true) && !Network.refuse(1, "bstats.org", true);
        System.out.println(ok ? "PASS host rules" : "FAIL host rules");
    }
}
