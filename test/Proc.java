package zt;
public class Proc {
    public static void main(String[] a) {
        String win = "\"Minecraft.exe\",\"12\"\n\"javaw.exe\",\"5\"\n\"CurseForge.exe\",\"9\"\n\"CurseForge.exe\",\"10\"\n";
        boolean ok = Installer.running(win).toString().equals("[Minecraft.exe, CurseForge.exe]")
                && Installer.running("/usr/bin/prismlauncher\nbash\njava\n").toString().equals("[prismlauncher]");
        System.out.println((ok ? "PASS" : "FAIL") + " launcher detection");
    }
}
