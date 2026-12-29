package zt;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.io.File;

public final class InstallerUi {
    private static void check(boolean ok, String description) {
        System.out.println((ok ? "PASS " : "FAIL ") + description);
        if (!ok) System.exit(1);
    }

    public static void main(String[] args) throws Exception {
        String installed = Installer.installSuccessMessage(2);
        check(installed.contains("Minecraft launcher profiles configured: 2"),
                "installation success message reports configured launcher profiles");
        check(installed.contains("WHAT TO DO NEXT") && installed.contains("Fully quit Minecraft Launcher"),
                "installation message gives branded next-step instructions");
        check(!installed.toLowerCase().contains("computer") && !installed.toLowerCase().contains("sign out"),
                "installation message never mentions restarting the computer or signing out");
        String noProfiles = Installer.installSuccessMessage(0);
        check(noProfiles.contains("No supported official Minecraft launcher profiles were found"),
                "installation message explains when no official profiles were discovered");
        String removed = Installer.uninstallSuccessMessage(3);
        check(removed.contains("removed from automatic startup")
                        && removed.contains("Launcher profiles cleaned: 3"),
                "uninstall message reports what was removed");
        check(removed.contains("SAFE CLEANUP") && removed.contains(".zerotelemetry folder and installed agent file are kept temporarily")
                        && removed.contains("Fully quit Minecraft and its launcher"),
                "uninstall message explains safe cleanup and launcher restart");
        check(Installer.class.getResource("/brand/zerotelemetry-wordmark.png") != null,
                "ZeroTelemetry wordmark is bundled in the installer");
        check(Installer.class.getResource("/brand/zerotelemetry-icon.png") != null,
                "ZeroTelemetry application icon is bundled in the installer");
        javax.swing.JPanel layoutProbe = new javax.swing.JPanel();
        layoutProbe.setPreferredSize(new java.awt.Dimension(320, 72));
        java.awt.Dimension originalMaximum = layoutProbe.getMaximumSize();
        Installer.fillWidth(layoutProbe);
        check(layoutProbe.getAlignmentX() == java.awt.Component.LEFT_ALIGNMENT,
                "full-width installer content is anchored to the left content edge");
        check(layoutProbe.getMaximumSize().width == Integer.MAX_VALUE
                        && layoutProbe.getMaximumSize().height == originalMaximum.height,
                "full-width layout helper expands horizontally while preserving vertical growth limits");
        javax.swing.JLabel copyProbe = Installer.label("Alignment", 12, java.awt.Color.WHITE,
                java.awt.Font.PLAIN);
        check(copyProbe.getAlignmentX() == java.awt.Component.LEFT_ALIGNMENT,
                "installer labels use left alignment inside vertical layouts");

        Path home = Paths.get(System.getProperty("user.home"));
        Path launcher = home.resolve(".minecraft").resolve("launcher_profiles.json");
        Files.createDirectories(launcher.getParent());
        String base = "{\"profiles\":{\"default\":{\"name\":\"Latest Release\",\"type\":\"latest-release\"},"
                + "\"modded\":{\"name\":\"Fabric\",\"type\":\"custom\"}}}";
        Files.write(launcher, base.getBytes(StandardCharsets.UTF_8));
        check(Profiles.count(launcher.toFile()) == 2, "launcher profile counter counts valid profiles");
        check(!Installer.isInstalled(), "uninstalled state is detected without an agent option");
        String configured = "{\"profiles\":{\"default\":{\"name\":\"Latest Release\",\"javaArgs\":\"-javaagent:C:/Users/test/.zerotelemetry/ZeroTelemetry-1.2.0.jar\"}}}";
        Files.write(launcher, configured.getBytes(StandardCharsets.UTF_8));
        check(Installer.isInstalled(), "installed state is detected from active launcher profile configuration");
        Files.deleteIfExists(launcher);
        Files.deleteIfExists(launcher.getParent());
    }
}
