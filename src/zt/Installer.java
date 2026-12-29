package zt;

import java.awt.*;
import java.io.*;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import javax.swing.*;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;


/**
 * Double-click installer. Copies this jar to ~/.zerotelemetry and adds it to the
 * JAVA_TOOL_OPTIONS environment variable, which Java reads on every start.
 */
public final class Installer {
    static final String OURS = "ZeroTelemetry(-[0-9][0-9A-Za-z.-]*)?\\.jar";
    private static final String VAR = "JAVA_TOOL_OPTIONS";
    private static final String MARK = "# ZeroTelemetry";

    static File home() {
        return new File(System.getProperty("user.home"), ".zerotelemetry");
    }

    /** Versioned, so an update never has to overwrite a jar that a running game holds open. */
    static File installedJar() {
        return new File(home(), "ZeroTelemetry-" + Update.VERSION + ".jar");
    }

    /** Removes only our option, leaving anything else the user had. */
    static String without(String value) {
        return value == null ? "" : value
                .replaceAll("\"-javaagent:[^\"]*ZeroTelemetry(-[0-9][0-9A-Za-z.-]*)?\\.jar\"|-javaagent:\\S*ZeroTelemetry(-[0-9][0-9A-Za-z.-]*)?\\.jar", "")
                .trim();
    }

    static String with(String value, String jarPath) {
        return with(value, jarPath, true);
    }

    /** Quotes are needed for the variable; launcher arguments only need them for spaces. */
    static String with(String value, String jarPath, boolean alwaysQuote) {
        String option = "-javaagent:" + jarPath;
        if (alwaysQuote || jarPath.contains(" ")) option = "\"" + option + "\"";
        return (without(value) + " " + option).trim();
    }

    public static void main(String[] args) throws Exception {
        String mode = args.length == 0 ? "--settings" : args[0];
        if (mode.equals("--settings")) SwingUtilities.invokeLater(() -> window(null));
        else if (mode.equals("--install")) install();
        else if (mode.equals("--uninstall")) uninstall();
        else if (mode.equals("--check")) {
            Update.Release found = Update.check();            // silent unless there is news
            if (found != null) SwingUtilities.invokeLater(() -> window(found));
        } else if (mode.equals("--keygen")) {
            Update.keygen(Paths.get("."));
            System.out.println("Made private.key (keep secret, back it up) and public.key.");
        } else if (mode.equals("--sign") && args.length == 4) {
            Update.sign(Paths.get(args[1]), args[2], Paths.get(args[3]), Paths.get("version.txt"));
            System.out.println("Made version.txt for " + args[2]);
        } else {
            System.out.println("Options: --install, --uninstall, --keygen, --sign <jar> <version> <private.key>");
        }
    }

    // ---- installer window theme -------------------------------------------------
    private static final Color BG = new Color(246, 247, 249);
    private static final Color SURFACE = new Color(255, 255, 255);
    private static final Color CARD = new Color(255, 255, 255);
    private static final Color CARD_HOVER = new Color(240, 241, 244);
    private static final Color BORDER = new Color(224, 227, 232);
    private static final Color TEXT = new Color(33, 35, 40);
    private static final Color MUTED = new Color(94, 99, 108);
    private static final Color BRAND_RED = new Color(214, 32, 38);
    private static final Color BRAND_RED_DARK = new Color(170, 24, 30);
    private static final Color BRAND_RED_HOVER = new Color(236, 48, 52);
    private static final Color BRAND_TINT = new Color(253, 236, 236);
    private static final Color ACCENT = new Color(14, 125, 88);
    private static final Color ACCENT_DARK = new Color(10, 100, 70);
    private static final Color WARNING = new Color(150, 90, 6);
    private static volatile int lastInstallProfiles, lastUninstallProfiles;

    private static void window(Update.Release found) {
        installLookAndFeel();
        JFrame frame = new JFrame("ZeroTelemetry Installer");
        Image appIcon = loadBrandImage("/brand/zerotelemetry-icon.png");
        if (appIcon != null) frame.setIconImage(appIcon);
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(820, 600));
        frame.setSize(940, 720);
        frame.setLocationRelativeTo(null);
        frame.getContentPane().setBackground(BG);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(BG);
        JPanel tabs = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        tabs.setOpaque(false);
        tabs.setBorder(BorderFactory.createEmptyBorder(0, 20, 0, 20));

        CardLayout pageLayout = new CardLayout();
        JPanel pages = new JPanel(pageLayout);
        pages.setBackground(BG);
        JLabel pageTitle = label("Welcome to ZeroTelemetry", 20, TEXT, java.awt.Font.BOLD);
        JLabel pageSubtitle = label("A simple setup for a quieter Minecraft experience.", 12, MUTED, java.awt.Font.PLAIN);
        JLabel installedPill = pill(isInstalled() ? "INSTALLED" : "NOT INSTALLED",
                isInstalled() ? ACCENT : WARNING);

        JPanel header = new JPanel(new BorderLayout(12, 4));
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(16, 24, 14, 24));
        JPanel heading = new JPanel();
        heading.setOpaque(false);
        heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
        heading.add(pageTitle);
        heading.add(Box.createVerticalStrut(5));
        heading.add(pageSubtitle);
        header.add(heading, BorderLayout.CENTER);

        JPanel main = new JPanel(new BorderLayout());
        main.setOpaque(false);
        main.add(header, BorderLayout.NORTH);

        JPanel brandBar = new JPanel(new BorderLayout(24, 0));
        brandBar.setOpaque(false);
        brandBar.setBorder(BorderFactory.createEmptyBorder(20, 24, 16, 24));
        JPanel logoHolder = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        logoHolder.setOpaque(false);
        logoHolder.add(new Wordmark(loadBrandImage("/brand/zerotelemetry-wordmark.png"), 340));
        JPanel pillHolder = new JPanel(new GridBagLayout());
        pillHolder.setOpaque(false);
        pillHolder.add(installedPill);
        brandBar.add(logoHolder, BorderLayout.CENTER);
        brandBar.add(pillHolder, BorderLayout.EAST);
        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(SURFACE);
        top.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER));
        top.add(brandBar, BorderLayout.NORTH);
        top.add(tabs, BorderLayout.SOUTH);
        main.add(pages, BorderLayout.CENTER);

        final Runnable[] refreshOverview = new Runnable[1];
        final String[] currentPage = {"Overview"};
        java.util.Map<String, JButton> nav = new java.util.LinkedHashMap<>();
        String[] navNames = {"Overview", "Settings", "Activity", "Updates", "About"};
        for (int i = 0; i < navNames.length; i++) {
            final String name = navNames[i];
            JButton b = new NavButton(name);
            b.addActionListener(e -> {
                currentPage[0] = name;
                pageLayout.show(pages, name);
                for (java.util.Map.Entry<String, JButton> entry : nav.entrySet())
                    ((NavButton) entry.getValue()).setSelected(entry.getKey().equals(name));
                updateHeader(name, pageTitle, pageSubtitle, installedPill);
                if (name.equals("Overview") && refreshOverview[0] != null) refreshOverview[0].run();
            });
            nav.put(name, b);
            tabs.add(b);
        }

        // Settings page controls.
        JComboBox<String> level = new JComboBox<>(new String[]{
                "Standard  ·  Minecraft telemetry",
                "Extended  ·  Minecraft + common mod analytics",
                "Strict  ·  Minecraft + most game web requests"});
        level.setSelectedIndex(Math.max(0, Math.min(2, Network.level() - 1)));
        styleCombo(level);
        level.setAlignmentX(Component.LEFT_ALIGNMENT);
        JCheckBox show = themedCheck("Show the in-game indicator", !new File(home(), "hide-indicator").exists());
        JCheckBox auto = themedCheck("Check for updates when Minecraft starts", new File(home(), "check-updates").exists());
        JCheckBox cover = themedCheck("Cover new profiles and other launchers (small sign-in helper)", !Watch.optOut().exists());
        cover.addActionListener(e -> {
            try {
                home().mkdirs();
                if (cover.isSelected()) {
                    Files.deleteIfExists(Watch.optOut().toPath());
                    if (installedJar().isFile()) Watch.enable(installedJar());
                } else {
                    Files.write(Watch.optOut().toPath(), new byte[0]);
                    Watch.disable();
                }
            } catch (Exception problem) {
                Diag.add("Could not change the profile helper: " + problem.getMessage());
            }
        });
        JLabel restart = label("Protection-level changes take effect after Minecraft restarts.", 11, WARNING, java.awt.Font.PLAIN);
        JLabel settingsStatus = label(" ", 11, ACCENT, java.awt.Font.BOLD);
        JButton save = primaryButton("Save settings");
        JPanel settingsPage = pageBody();
        settingsPage.add(sectionTitle("Protection level", "Choose how much optional telemetry and analytics ZeroTelemetry blocks."));
        JPanel protectionCard = cardPanel();
        protectionCard.setLayout(new BoxLayout(protectionCard, BoxLayout.Y_AXIS));
        protectionCard.add(label("BLOCKING PRESET", 10, MUTED, java.awt.Font.BOLD));
        protectionCard.add(Box.createVerticalStrut(10));
        level.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        protectionCard.add(level);
        protectionCard.add(Box.createVerticalStrut(9));
        protectionCard.add(wrappedLabel("Standard blocks Minecraft telemetry. Extended also targets common analytics services. Strict applies broader web-request restrictions and may affect online mod features.", 11, MUTED));
        settingsPage.add(protectionCard);
        settingsPage.add(Box.createVerticalStrut(18));
        settingsPage.add(sectionTitle("Indicator & updates", "Control the small in-game status indicator and optional update checks."));
        JPanel optionsCard = cardPanel();
        optionsCard.setLayout(new BoxLayout(optionsCard, BoxLayout.Y_AXIS));
        show.setAlignmentX(Component.LEFT_ALIGNMENT);
        auto.setAlignmentX(Component.LEFT_ALIGNMENT);
        optionsCard.add(show);
        optionsCard.add(Box.createVerticalStrut(12));
        optionsCard.add(auto);
        optionsCard.add(Box.createVerticalStrut(8));
        optionsCard.add(cover);
        settingsPage.add(optionsCard);
        settingsPage.add(Box.createVerticalStrut(15));
        settingsPage.add(restart);
        settingsPage.add(Box.createVerticalStrut(8));
        settingsPage.add(save);
        settingsPage.add(Box.createVerticalStrut(8));
        settingsPage.add(settingsStatus);
        save.addActionListener(e -> {
            try {
                save(level, show, auto);
                Signals.touch(Signals.saved());
                restart.setText(restartNote(level.getSelectedIndex() + 1, logText()));
                settingsStatus.setText("Settings saved. Changes available immediately have been applied.");
                popup(frame, "ZeroTelemetry settings saved");
            } catch (IOException failed) {
                showResultDialog(frame, false, "Settings couldn't be saved", failed.getMessage());
            }
        });

        // Activity page.
        JTextArea view = new JTextArea();
        view.setEditable(false);
        view.setLineWrap(true);
        view.setWrapStyleWord(true);
        view.setFont(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.PLAIN, 11));
        view.setForeground(TEXT);
        view.setBackground(new Color(250, 250, 251));
        view.setCaretColor(ACCENT);
        view.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        JScrollPane logScroll = new JScrollPane(view);
        logScroll.setBorder(BorderFactory.createLineBorder(BORDER));
        logScroll.setPreferredSize(new Dimension(620, 220));
        logScroll.setMinimumSize(new Dimension(420, 220));
        logScroll.getViewport().setBackground(new Color(250, 250, 251));
        JPanel activityPage = pageBody();
        JPanel logCard = cardPanel();
        logCard.setLayout(new BorderLayout(0, 10));
        logCard.add(label("LIVE DIAGNOSTIC LOG", 10, MUTED, java.awt.Font.BOLD), BorderLayout.NORTH);
        logCard.add(logScroll, BorderLayout.CENTER);
        activityPage.add(logCard);
        activityPage.add(Box.createVerticalStrut(8));
        activityPage.add(wrappedLabel("The activity view reports what the agent can observe. It is not a packet capture and cannot prove that every third-party mod is telemetry-free.", 11, MUTED));
        javax.swing.Timer timer = new javax.swing.Timer(1000, e -> {
            String text = logText();
            if (!text.equals(view.getText())) {
                view.setText(text);
                view.setCaretPosition(text.length());
            }
        });
        timer.setInitialDelay(0);
        timer.start();

        // Updates and About pages.
        JPanel updatesPage = makeUpdatesPage(frame, found);
        JPanel aboutPage = makeAboutPage();

        // Overview / actual installer landing page.
        JButton installButton = primaryButton(isInstalled() ? "Repair / reinstall" : "Install ZeroTelemetry");
        JButton uninstallButton = secondaryButton("Uninstall");
        JLabel overviewStatus = label(" ", 11, MUTED, java.awt.Font.PLAIN);
        JLabel overviewState = label("○  Not installed yet", 12, ACCENT, java.awt.Font.BOLD);
        JPanel overviewPage = pageBody();
        JPanel hero = new HeroCard();
        hero.setLayout(new BorderLayout(20, 12));
        hero.setBorder(BorderFactory.createEmptyBorder(24, 25, 24, 25));
        JPanel heroCopy = new JPanel();
        heroCopy.setOpaque(false);
        heroCopy.setLayout(new BoxLayout(heroCopy, BoxLayout.Y_AXIS));
        heroCopy.add(label(isInstalled() ? "Your privacy layer is installed." : "Take control of Minecraft telemetry.", 21, TEXT, java.awt.Font.BOLD));
        heroCopy.add(Box.createVerticalStrut(9));
        heroCopy.add(wrappedLabel("Install the Java agent once. No mods-folder placement is required. Compatibility is validated separately for each Minecraft version and mod loader.", 12, MUTED));
        heroCopy.add(Box.createVerticalStrut(13));
        overviewState.setMinimumSize(new Dimension(200, 18));
        overviewState.setMaximumSize(new Dimension(Integer.MAX_VALUE, 22));
        heroCopy.add(overviewState);
        hero.add(heroCopy, BorderLayout.CENTER);
        JPanel heroActions = new JPanel();
        heroActions.setOpaque(false);
        heroActions.setLayout(new BoxLayout(heroActions, BoxLayout.Y_AXIS));
        heroActions.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 4));
        installButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        uninstallButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        heroActions.add(installButton);
        heroActions.add(Box.createVerticalStrut(9));
        heroActions.add(uninstallButton);
        hero.add(heroActions, BorderLayout.EAST);
        fillWidth(hero);
        hero.setMaximumSize(new Dimension(Integer.MAX_VALUE, 220));
        overviewPage.add(hero);
        overviewPage.add(Box.createVerticalStrut(17));
        JPanel setupHeading = sectionTitle("How setup works", "Three quick steps.");
        fillWidth(setupHeading);
        setupHeading.setMaximumSize(new Dimension(Integer.MAX_VALUE, setupHeading.getPreferredSize().height));
        overviewPage.add(setupHeading);
        JPanel steps = new JPanel(new GridLayout(1, 3, 10, 0));
        steps.setOpaque(false);
        steps.add(stepCard("01", "Install", "Add the agent to supported Minecraft launch configurations."));
        steps.add(stepCard("02", "Reopen launcher", "Fully quit and reopen your Minecraft launcher."));
        steps.add(stepCard("03", "Play", "Launch a compatible Java Edition version and check the indicator."));
        fillWidth(steps);
        steps.setMaximumSize(new Dimension(Integer.MAX_VALUE, Math.max(105, steps.getPreferredSize().height)));
        overviewPage.add(steps);
        overviewPage.add(Box.createVerticalStrut(15));
        JPanel details = cardPanel();
        details.setLayout(new BoxLayout(details, BoxLayout.Y_AXIS));
        details.add(label("INSTALLATION DETAILS", 10, MUTED, java.awt.Font.BOLD));
        details.add(Box.createVerticalStrut(8));
        details.add(wrappedLabel("Agent file: ZeroTelemetry-" + Update.VERSION + ".jar  ·  Stored in: " + home().getAbsolutePath(), 11, TEXT));
        details.add(Box.createVerticalStrut(5));
        details.add(label("Minecraft launcher configuration files found: " + Profiles.files().size(), 11, TEXT, java.awt.Font.PLAIN));
        details.add(Box.createVerticalStrut(8));
        details.add(overviewStatus);
        details.setPreferredSize(new Dimension(0, 120));
        details.setMaximumSize(new Dimension(Integer.MAX_VALUE, 130));
        fillWidth(details);
        overviewPage.add(details);

        refreshOverview[0] = () -> {
            boolean installed = isInstalled();
            installedPill.setText(installed ? "INSTALLED" : "NOT INSTALLED");
            installedPill.setForeground(installed ? ACCENT : WARNING);
            overviewState.setForeground(installed ? ACCENT : MUTED);
            overviewState.setText(installed ? "●  Agent configured for launcher / Java startup" : "○  Not installed yet");
            installButton.setText(installed ? "Repair / reinstall" : "Install ZeroTelemetry");
            uninstallButton.setEnabled(installed || hasLauncherAgent());
        };
        refreshOverview[0].run();

        installButton.addActionListener(e -> {
            if (!launchersClosed(frame)) return;
            if (!confirmDialog(frame, "Install ZeroTelemetry",
                    "This will update supported Minecraft Launcher profiles and configure the Java startup option for your account.\n\nA small helper will start when you sign in. It adds ZeroTelemetry to launcher profiles you create later, and to Minecraft games that start without it. You can turn it off on the Settings page.\n\nZeroTelemetry will not be placed in your mods folder.",
                    "Install")) return;
            runOperation(frame, installButton, "Installing…", () -> {
                save(level, show, auto);
                install();
                return installSuccessMessage(lastInstallProfiles);
            }, () -> {
                overviewStatus.setText("Installation completed. See the confirmation for next steps.");
                refreshOverview[0].run();
            });
        });
        uninstallButton.addActionListener(e -> {
            if (!confirmDialog(frame, "Uninstall ZeroTelemetry",
                    "Remove ZeroTelemetry from Minecraft launcher profiles and automatic Java startup?\n\nYour settings and diagnostic files will remain in the .zerotelemetry folder.",
                    "Uninstall")) return;
            runOperation(frame, uninstallButton, "Uninstalling…", () -> {
                uninstall();
                return uninstallSuccessMessage(lastUninstallProfiles);
            }, () -> {
                overviewStatus.setText("Uninstallation completed. See the confirmation for cleanup details.");
                refreshOverview[0].run();
            });
        });

        pages.add(scrolling(overviewPage), "Overview");
        pages.add(scrolling(settingsPage), "Settings");
        pages.add(scrolling(activityPage), "Activity");
        pages.add(scrolling(updatesPage), "Updates");
        pages.add(scrolling(aboutPage), "About");
        root.add(top, BorderLayout.NORTH);
        root.add(main, BorderLayout.CENTER);
        frame.setContentPane(root);
        updateHeader("Overview", pageTitle, pageSubtitle, installedPill);
        ((NavButton) nav.get("Overview")).setSelected(true);
        pageLayout.show(pages, "Overview");
        if (found != null) {
            pageLayout.show(pages, "Updates");
            currentPage[0] = "Updates";
            ((NavButton) nav.get("Overview")).setSelected(false);
            ((NavButton) nav.get("Updates")).setSelected(true);
            updateHeader("Updates", pageTitle, pageSubtitle, installedPill);
        }
        frame.setVisible(true);
    }

    private static void installLookAndFeel() {
        try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); }
        catch (Exception ignored) { }
        UIManager.put("Label.foreground", TEXT);
        UIManager.put("Panel.background", BG);
        UIManager.put("CheckBox.background", CARD);
        UIManager.put("CheckBox.foreground", TEXT);
        UIManager.put("ComboBox.background", SURFACE);
        UIManager.put("ComboBox.foreground", TEXT);
        UIManager.put("ComboBox.selectionBackground", BRAND_RED_DARK);
        UIManager.put("ComboBox.selectionForeground", Color.WHITE);
        UIManager.put("ScrollBar.thumb", BORDER);
        UIManager.put("ScrollBar.track", SURFACE);
    }

    private static void updateHeader(String page, JLabel title, JLabel subtitle, JLabel status) {
        String t, s;
        if (page.equals("Overview")) { t = "Welcome to ZeroTelemetry"; s = "Install, repair or remove your Minecraft privacy layer."; }
        else if (page.equals("Settings")) { t = "Protection & settings"; s = "Choose a protection level and configure your in-game indicator."; }
        else if (page.equals("Activity")) { t = "Protection activity"; s = "Review the local diagnostic events recorded by this installation."; }
        else if (page.equals("Updates")) { t = "Updates"; s = "Check for a verified ZeroTelemetry release."; }
        else { t = "About ZeroTelemetry"; s = "Version, installation location and compatibility information."; }
        title.setText(t); subtitle.setText(s);
        status.setText(isInstalled() ? "INSTALLED" : "NOT INSTALLED");
        status.setForeground(isInstalled() ? ACCENT : WARNING);
    }

    private static JPanel pageBody() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        // Keep the content column visually balanced against the navigation rail.
        p.setBorder(BorderFactory.createEmptyBorder(0, 24, 28, 24));
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        return p;
    }

    /** Align a vertical-page child to the content column's left edge and let it use the available width. */
    static void fillWidth(JComponent component) {
        component.setAlignmentX(Component.LEFT_ALIGNMENT);
        Dimension maximum = component.getMaximumSize();
        // Expand horizontally without freezing the preferred height or clipping wrapped text.
        component.setMaximumSize(new Dimension(Integer.MAX_VALUE, Math.max(1, maximum.height)));
    }

    private static JPanel cardPanel() {
        JPanel p = new RoundedPanel(CARD, 15);
        p.setBorder(BorderFactory.createEmptyBorder(17, 19, 17, 19));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        return p;
    }

    private static JPanel sectionTitle(String title, String subtitle) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(label(title, 15, TEXT, java.awt.Font.BOLD));
        p.add(Box.createVerticalStrut(4));
        p.add(wrappedLabel(subtitle, 11, MUTED));
        p.add(Box.createVerticalStrut(10));
        return p;
    }

    private static JPanel stepCard(String number, String title, String body) {
        JPanel p = cardPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        JLabel n = label(number, 11, BRAND_RED, java.awt.Font.BOLD);
        p.add(n); p.add(Box.createVerticalStrut(7));
        p.add(label(title, 13, TEXT, java.awt.Font.BOLD));
        p.add(Box.createVerticalStrut(6));
        p.add(wrappedLabel(body, 10, MUTED));
        return p;
    }

    static JLabel label(String text, int size, Color color, int style) {
        JLabel l = new JLabel(text);
        l.setFont(new java.awt.Font("Dialog", style, size));
        l.setForeground(color);
        // JLabel defaults to centered BoxLayout alignment; installer copy is consistently left aligned.
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private static JLabel wrappedLabel(String text, int size, Color color) {
        JLabel l = new JLabel("<html><div style='width:100%'>" + html(text) + "</div></html>");
        l.setFont(new java.awt.Font("Dialog", java.awt.Font.PLAIN, size));
        l.setForeground(color);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private static String html(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
    }

    private static JLabel pill(String text, Color color) {
        JLabel l = label(text, 9, color, java.awt.Font.BOLD);
        l.setOpaque(true);
        l.setBackground(SURFACE);
        l.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(7, 11, 7, 11)));
        return l;
    }

    private static JCheckBox themedCheck(String text, boolean selected) {
        JCheckBox c = new JCheckBox(text, selected);
        c.setFont(new java.awt.Font("Dialog", java.awt.Font.PLAIN, 12));
        c.setForeground(TEXT);
        c.setBackground(CARD);
        c.setFocusPainted(false);
        c.setOpaque(false);
        return c;
    }

    private static void styleCombo(JComboBox<String> combo) {
        combo.setFont(new java.awt.Font("Dialog", java.awt.Font.PLAIN, 12));
        combo.setForeground(TEXT);
        combo.setBackground(SURFACE);
        combo.setFocusable(false);
        combo.setBorder(BorderFactory.createLineBorder(BORDER));
        combo.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean selected, boolean focus) {
                JLabel l = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focus);
                l.setOpaque(true); l.setBackground(selected ? BRAND_RED_DARK : SURFACE);
                l.setForeground(selected ? Color.WHITE : TEXT); l.setBorder(BorderFactory.createEmptyBorder(7, 9, 7, 9));
                return l;
            }
        });
    }

    private static JButton primaryButton(String text) { return new AppButton(text, true); }
    private static JButton secondaryButton(String text) { return new AppButton(text, false); }

    private static JPanel makeUpdatesPage(JFrame frame, Update.Release found) {
        JPanel page = pageBody();
        page.add(sectionTitle("Keep ZeroTelemetry up to date", "Updates are verified before installation. Nothing is downloaded unless you request it."));
        JPanel card = cardPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        JLabel status = label(!Update.configured() ? "Update delivery is not configured in this development build."
                : found != null ? "Version " + found.version + " is available." : "Installed version: " + Update.VERSION, 13, TEXT, java.awt.Font.BOLD);
        card.add(label("CURRENT VERSION", 10, MUTED, java.awt.Font.BOLD));
        card.add(Box.createVerticalStrut(8));
        card.add(label("ZeroTelemetry " + Update.VERSION, 18, BRAND_RED, java.awt.Font.BOLD));
        card.add(Box.createVerticalStrut(12));
        card.add(status);
        card.add(Box.createVerticalStrut(16));
        JButton check = secondaryButton("Check for updates");
        JButton update = primaryButton("Download and install update");
        JButton quit = secondaryButton("Close Minecraft now");
        check.setEnabled(Update.configured());
        update.setEnabled(found != null && Update.configured());
        quit.setVisible(false);
        Update.Release[] release = {found};
        check.addActionListener(e -> background(check, status, "Checking for updates…", () -> {
            release[0] = Update.check();
            String text = release[0] == null ? "You're up to date." : "Version " + release[0].version + " is available.";
            SwingUtilities.invokeLater(() -> update.setEnabled(release[0] != null));
            return text;
        }));
        update.addActionListener(e -> background(update, status, "Downloading and verifying…", () -> {
            Update.apply(release[0]);
            SwingUtilities.invokeLater(() -> quit.setVisible(Signals.fresh(Signals.running(), 3000)));
            return "Updated to " + release[0].version + ". Fully close Minecraft and reopen your launcher to load it.";
        }));
        quit.addActionListener(e -> {
            Signals.touch(Signals.quit());
            quit.setEnabled(false);
            status.setText("Minecraft has been asked to close. Quit your launcher too, then reopen it.");
        });
        check.setAlignmentX(Component.LEFT_ALIGNMENT);
        update.setAlignmentX(Component.LEFT_ALIGNMENT);
        quit.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(check); card.add(Box.createVerticalStrut(9)); card.add(update);
        card.add(Box.createVerticalStrut(9)); card.add(quit);
        page.add(card);
        page.add(Box.createVerticalStrut(12));
        page.add(wrappedLabel("The update checker contacts the configured release host. Automatic checks at Minecraft startup remain optional and are controlled from Settings.", 11, MUTED));
        return page;
    }

    private static JPanel makeAboutPage() {
        JPanel page = pageBody();
        JPanel card = cardPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.add(label("ZEROTELEMETRY " + Update.VERSION, 17, BRAND_RED, java.awt.Font.BOLD));
        card.add(Box.createVerticalStrut(12));
        card.add(wrappedLabel("ZeroTelemetry targets Minecraft telemetry and selected optional analytics/network activity. It is not a firewall and cannot guarantee that every mod's custom networking is blocked.", 12, TEXT));
        card.add(Box.createVerticalStrut(14));
        card.add(label("Installation folder", 10, MUTED, java.awt.Font.BOLD));
        card.add(Box.createVerticalStrut(4));
        card.add(wrappedLabel(home().getAbsolutePath(), 11, TEXT));
        card.add(Box.createVerticalStrut(12));
        card.add(label("Diagnostic log", 10, MUTED, java.awt.Font.BOLD));
        card.add(Box.createVerticalStrut(4));
        card.add(wrappedLabel(Log.file().getAbsolutePath(), 11, TEXT));
        card.add(Box.createVerticalStrut(13));
        card.add(wrappedLabel("Compatibility is validated per Minecraft version and loader. A working Java Agent does not automatically mean every game version, loader or renderer is supported.", 11, WARNING));
        card.add(Box.createVerticalStrut(14));
        JButton github = secondaryButton("GitHub");
        github.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        github.addActionListener(e -> {
            try {
                java.awt.Desktop.getDesktop().browse(java.net.URI.create(UiHooks.PROJECT_PAGE));
            } catch (Exception failure) { // no browser available from Java, so give the address to copy
                JOptionPane.showInputDialog(page, "Open this address in your browser:", UiHooks.PROJECT_PAGE);
            }
        });
        card.add(github);
        page.add(card);
        return page;
    }

    static boolean isInstalled() {
        if (hasLauncherAgent()) return true;
        String value = System.getenv(VAR);
        if (os().startsWith("windows")) {
            try { value = windowsValue(); } catch (Exception ignored) { }
        } else if (os().startsWith("mac")) {
            if (Files.exists(plist())) return true;
        } else {
            Path conf = Paths.get(System.getProperty("user.home"), ".config", "environment.d", "zerotelemetry.conf");
            Path profile = Paths.get(System.getProperty("user.home"), ".profile");
            try {
                if (Files.exists(conf) && new String(Files.readAllBytes(conf), StandardCharsets.UTF_8).contains("ZeroTelemetry")) return true;
                if (Files.exists(profile) && new String(Files.readAllBytes(profile), StandardCharsets.UTF_8).contains(MARK)) return true;
            } catch (IOException ignored) { }
        }
        return value != null && value.contains("ZeroTelemetry") && value.contains("-javaagent:");
    }

    private static boolean hasLauncherAgent() {
        for (File f : Profiles.files()) {
            try {
                String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                if (text.contains("ZeroTelemetry")) return true;
            } catch (IOException ignored) { }
        }
        return false;
    }

    static String installSuccessMessage(int profiles) {
        StringBuilder b = new StringBuilder();
        b.append("ZeroTelemetry is installed and ready.\n\n");
        b.append("INSTALLATION SUMMARY\n");
        if (profiles > 0) {
            b.append("• Minecraft launcher profiles configured: ").append(profiles).append("\n");
        } else {
            b.append("• No supported official Minecraft launcher profiles were found.\n");
            b.append("• Third-party launchers may need the ZeroTelemetry JVM argument added in their own settings.\n");
        }
        b.append("• Account-level Java startup option: configured\n\n");
        b.append("WHAT TO DO NEXT\n");
        b.append("1. Fully quit Minecraft Launcher, including its system-tray process.\n");
        b.append("2. Open the launcher again.\n");
        b.append("3. Start a compatible Minecraft Java Edition profile.");
        return b.toString();
    }

    static String uninstallSuccessMessage(int profiles) {
        StringBuilder b = new StringBuilder();
        b.append("ZeroTelemetry has been removed from automatic startup.\n\n");
        b.append("REMOVAL SUMMARY\n");
        if (profiles > 0) b.append("• Launcher profiles cleaned: ").append(profiles).append("\n");
        else b.append("• No supported launcher profile arguments needed removal.\n");
        b.append("• Account-level Java startup option: removed\n\n");
        b.append("WHAT TO DO NEXT\n");
        b.append("1. Fully quit Minecraft and its launcher.\n");
        b.append("2. Open the launcher again before starting another game.\n\n");
        b.append("SAFE CLEANUP\n");
        b.append("The .zerotelemetry folder and installed agent file are kept temporarily. This prevents already-running Java applications from being left pointing to a deleted file. After all Minecraft games, launchers and other Java applications have closed, you can delete the .zerotelemetry folder if you no longer need its settings or diagnostics.");
        return b.toString();
    }

    private interface Operation { String run() throws Exception; }

    private static void runOperation(JFrame frame, JButton button, String busy, Operation operation, Runnable onDone) {
        String original = button.getText();
        button.setText(busy);
        button.setEnabled(false);
        Thread worker = new Thread(() -> {
            String result = null;
            Exception failure = null;
            try { result = operation.run(); } catch (Exception e) { failure = e; }
            final String message = result;
            final Exception error = failure;
            SwingUtilities.invokeLater(() -> {
                button.setText(original);
                button.setEnabled(true);
                if (onDone != null && error == null) onDone.run();
                if (error == null) showResultDialog(frame, true,
                        original.toLowerCase().contains("uninstall") ? "Uninstallation complete" : "Installation complete", message);
                else showResultDialog(frame, false, "ZeroTelemetry couldn't complete that action", error.getMessage());
            });
        }, "ZeroTelemetry-Installer-Operation");
        worker.setDaemon(true);
        worker.start();
    }

    private static boolean confirmDialog(JFrame owner, String title, String message, String action) {
        final boolean[] accepted = {false};
        JDialog dialog = new JDialog(owner, "ZeroTelemetry", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(SURFACE);
        root.setBorder(BorderFactory.createLineBorder(BORDER));
        JPanel heading = new JPanel(new BorderLayout());
        heading.setOpaque(false);
        heading.setBorder(BorderFactory.createEmptyBorder(20, 23, 10, 23));
        heading.add(label(title, 18, TEXT, java.awt.Font.BOLD), BorderLayout.CENTER);
        root.add(heading, BorderLayout.NORTH);
        JTextArea body = new JTextArea(message);
        body.setEditable(false); body.setFocusable(false); body.setLineWrap(true); body.setWrapStyleWord(true);
        body.setFont(new java.awt.Font("Dialog", java.awt.Font.PLAIN, 12));
        body.setForeground(TEXT); body.setBackground(SURFACE);
        body.setBorder(BorderFactory.createEmptyBorder(8, 24, 16, 24));
        root.add(body, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 13));
        actions.setBackground(BG);
        JButton cancel = secondaryButton("Cancel");
        cancel.addActionListener(e -> dialog.dispose());
        JButton proceed = primaryButton(action);
        proceed.addActionListener(e -> { accepted[0] = true; dialog.dispose(); });
        actions.add(cancel); actions.add(proceed); root.add(actions, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.setSize(535, 250);
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
        return accepted[0];
    }

    private static void showResultDialog(JFrame owner, boolean success, String title, String message) {
        JDialog dialog = new JDialog(owner, "ZeroTelemetry", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(SURFACE);
        root.setBorder(BorderFactory.createLineBorder(BORDER));
        JPanel top = new JPanel(new BorderLayout(13, 0));
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(22, 24, 14, 24));
        JLabel icon = label(success ? "✓" : "!", 24, success ? ACCENT : WARNING, java.awt.Font.BOLD);
        JPanel iconCircle = new RoundedPanel(new Color(231, 245, 238), 30);
        iconCircle.setPreferredSize(new Dimension(48, 48));
        iconCircle.setLayout(new GridBagLayout()); iconCircle.add(icon);
        top.add(iconCircle, BorderLayout.WEST);
        top.add(label(title, 18, TEXT, java.awt.Font.BOLD), BorderLayout.CENTER);
        root.add(top, BorderLayout.NORTH);
        JTextArea body = new JTextArea(message == null ? "No additional information was provided." : message);
        body.setEditable(false); body.setLineWrap(true); body.setWrapStyleWord(true);
        body.setFont(new java.awt.Font("Dialog", java.awt.Font.PLAIN, 12)); body.setForeground(TEXT);
        body.setBackground(SURFACE); body.setBorder(BorderFactory.createEmptyBorder(4, 25, 18, 25));
        body.setFocusable(false);
        root.add(body, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 13));
        actions.setBackground(BG);
        JButton done = primaryButton("Got it");
        done.addActionListener(e -> dialog.dispose());
        actions.add(done); root.add(actions, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.setSize(570, success ? 330 : 260);
        dialog.setMinimumSize(new Dimension(500, 230));
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    private static Image loadBrandImage(String resource) {
        try (InputStream in = Installer.class.getResourceAsStream(resource)) {
            return in == null ? null : ImageIO.read(in);
        } catch (IOException ignored) { return null; }
    }

    /** The logo, scaled at paint time so it stays sharp on high-DPI screens. */
    private static final class Wordmark extends JComponent {
        private final Image image;
        Wordmark(Image image, int width) {
            this.image = image;
            int height = image == null ? 30 : Math.round(width * image.getHeight(null) / (float) image.getWidth(null));
            setPreferredSize(new Dimension(width, height));
            setToolTipText("ZeroTelemetry");
        }
        @Override protected void paintComponent(Graphics g) {
            if (image == null) return;
            Graphics2D g2 = (Graphics2D) g.create();
            double scale = g2.getTransform().getScaleX();
            int w = (int) Math.ceil(getWidth() * scale), h = (int) Math.ceil(getHeight() * scale);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2.drawImage(image.getScaledInstance(Math.max(1, w), Math.max(1, h), Image.SCALE_AREA_AVERAGING),
                    0, 0, getWidth(), getHeight(), this);
            g2.dispose();
        }
    }

    /** A page that fills the window's width and scrolls only when it is too short. */
    private static final class Page extends JPanel implements Scrollable {
        Page(JComponent body) { super(new BorderLayout()); setOpaque(false); add(body); }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 120; }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() {
            return getParent() != null && getParent().getHeight() > getPreferredSize().height;
        }
    }

    private static JScrollPane scrolling(JComponent body) {
        JScrollPane pane = new JScrollPane(new Page(body), ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        pane.setBorder(null);
        pane.getVerticalScrollBar().setPreferredSize(new Dimension(10, 0));
        pane.getVerticalScrollBar().setUI(new javax.swing.plaf.basic.BasicScrollBarUI() {
            @Override protected void configureScrollBarColors() { thumbColor = new Color(196, 200, 208); trackColor = BG; }
            @Override protected JButton createDecreaseButton(int o) { return none(); }
            @Override protected JButton createIncreaseButton(int o) { return none(); }
            private JButton none() { JButton b = new JButton(); b.setPreferredSize(new Dimension(0, 0)); return b; }
            @Override protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
                g.setColor(thumbColor); g.fillRoundRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 6, 6);
            }
        });
        pane.getViewport().setBackground(BG);
        return pane;
    }

    private static class RoundedPanel extends JPanel {
        private final Color fill; private final int radius;
        RoundedPanel(Color fill, int radius) { this.fill=fill; this.radius=radius; setOpaque(false); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2=(Graphics2D)g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fill); g2.fillRoundRect(0,0,getWidth(),getHeight(),radius,radius);
            if (fill.equals(CARD)) { g2.setColor(BORDER); g2.drawRoundRect(0,0,getWidth()-1,getHeight()-1,radius,radius); }
            g2.dispose(); super.paintComponent(g);
        }
    }

    /** White card with a red edge: the one place the page asks for action. */
    private static final class HeroCard extends JPanel {
        HeroCard() { setOpaque(false); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2=(Graphics2D)g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(BRAND_RED); g2.fillRoundRect(0,0,getWidth(),getHeight(),16,16);
            g2.setColor(SURFACE); g2.fillRoundRect(5,0,getWidth()-5,getHeight(),12,12);
            g2.setColor(BORDER); g2.drawRoundRect(0,0,getWidth()-1,getHeight()-1,16,16);
            g2.dispose(); super.paintComponent(g);
        }
    }

    private static final class NavButton extends JButton {
        private boolean selected;
        NavButton(String text) {
            super(text);
            setFont(new java.awt.Font("Dialog", java.awt.Font.BOLD, 12)); setForeground(MUTED);
            setBorder(BorderFactory.createEmptyBorder(10, 14, 13, 14));
            setContentAreaFilled(false); setFocusPainted(false); setBorderPainted(false); setOpaque(false);
            setFocusable(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
        @Override public void setSelected(boolean v) { selected=v; setForeground(v ? TEXT : MUTED); repaint(); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2=(Graphics2D)g.create();
            if (getModel().isRollover()) { g2.setColor(CARD_HOVER); g2.fillRect(0,0,getWidth(),getHeight()); }
            if (selected) { g2.setColor(BRAND_RED); g2.fillRect(8,getHeight()-3,getWidth()-16,3); }
            g2.dispose(); super.paintComponent(g);
        }
    }

    private static final class AppButton extends JButton {
        private final boolean primary;
        AppButton(String text, boolean primary) {
            super(text); this.primary=primary;
            setFont(new java.awt.Font("Dialog", java.awt.Font.BOLD, 12));
            setForeground(primary ? Color.WHITE : TEXT);
            setBorder(BorderFactory.createEmptyBorder(11, 16, 11, 16));
            setContentAreaFilled(false); setFocusPainted(false); setBorderPainted(false); setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(primary ? 190 : 150, 42));
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2=(Graphics2D)g.create(); g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color c = primary ? (getModel().isPressed() ? BRAND_RED_DARK : getModel().isRollover() ? BRAND_RED_HOVER : BRAND_RED)
                    : (getModel().isPressed() ? BORDER : getModel().isRollover() ? CARD_HOVER : SURFACE);
            if (!isEnabled()) c = new Color(232,234,238);
            setForeground(!isEnabled() ? MUTED : primary ? Color.WHITE : TEXT);
            g2.setColor(c); g2.fillRoundRect(0,0,getWidth(),getHeight(),10,10);
            if (!primary) { g2.setColor(BORDER); g2.drawRoundRect(0,0,getWidth()-1,getHeight()-1,10,10); }
            g2.dispose(); super.paintComponent(g);
        }
    }

    /** Says so only if the running (or last) game used a different blocking level. */
    static String restartNote(int level, String log) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("active \\(.*level (\\d)").matcher(log);
        return m.find() && Integer.parseInt(m.group(1)) != level
                ? "If Minecraft is open, restart it to use the new blocking level." : " ";
    }

    /** Bottom-right note that goes away after five seconds. */
    private static void popup(JFrame frame, String text) {
        JWindow note = new JWindow(frame);
        JPanel surface = new RoundedPanel(SURFACE, 12);
        surface.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(ACCENT_DARK),
                BorderFactory.createEmptyBorder(11, 16, 11, 16)));
        surface.setLayout(new BorderLayout(10, 0));
        surface.add(label("✓", 16, ACCENT, java.awt.Font.BOLD), BorderLayout.WEST);
        surface.add(label(text, 12, TEXT, java.awt.Font.BOLD), BorderLayout.CENTER);
        note.setContentPane(surface);
        note.pack();
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        note.setLocation(screen.x + screen.width - note.getWidth() - 18,
                screen.y + screen.height - note.getHeight() - 18);
        note.setVisible(true);
        javax.swing.Timer close = new javax.swing.Timer(5000, e -> note.dispose());
        close.setRepeats(false);
        close.start();
    }

    static String logText() {
        try {
            return new String(Files.readAllBytes(Log.file().toPath()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "Nothing yet. Start Minecraft.\n";
        }
    }

    private interface Job { String run() throws Exception; }

    /** Network work off the window's thread, so it does not freeze. */
    private static void background(JButton button, JLabel status, String busy, Job job) {
        button.setEnabled(false);
        status.setText(busy);
        new Thread(() -> {
            String result;
            boolean failed = false;
            try { result = job.run(); } catch (Exception e) { result = "Failed: " + e.getMessage(); failed = true; }
            String text = result;
            boolean again = failed;
            SwingUtilities.invokeLater(() -> {
                status.setText(text);
                if (again || button.getText().startsWith("Check")) button.setEnabled(true);
            });
        }).start();
    }

    private static void save(JComboBox<String> level, JCheckBox show, JCheckBox auto) throws IOException {
        home().mkdirs();
        write(Network.file().toPath(), String.valueOf(level.getSelectedIndex() + 1));
        File flag = new File(home(), "hide-indicator");
        if (show.isSelected()) flag.delete(); else flag.createNewFile();
        File check = new File(home(), "check-updates");
        if (auto.isSelected()) check.createNewFile(); else check.delete();
    }

    private static String os() {
        return System.getProperty("os.name").toLowerCase();
    }

    private static final String[] LAUNCHERS = {
        "Minecraft.exe", "MinecraftLauncher.exe", "prismlauncher", "CurseForge", "Modrinth App",
        "ATLauncher", "MultiMC", "GDLauncher", "TLauncher", "minecraft-launcher"};

    /** Which known launchers appear in a process list. */
    static java.util.List<String> running(String processes) {
        java.util.List<String> found = new java.util.ArrayList<>();
        for (String line : processes.split("\\R")) {
            String name = line.startsWith("\"") ? line.substring(1, line.indexOf('"', 1)) : line.trim();
            name = name.substring(name.lastIndexOf('/') + 1);
            for (String known : LAUNCHERS)
                if ((name.equalsIgnoreCase(known) || name.equalsIgnoreCase(known + ".exe")) && !found.contains(name))
                    found.add(name);
        }
        return found;
    }

    /** A launcher that is already open would keep the old setting. Ask rather than force it closed. */
    private static boolean launchersClosed(JFrame frame) {
        while (true) {
            java.util.List<String> open;
            try {
                String[] command = os().startsWith("windows")
                        ? new String[]{"tasklist", "/FO", "CSV", "/NH"} : new String[]{"ps", "-A", "-o", "comm="};
                open = running(read(new ProcessBuilder(command).start().getInputStream()));
            } catch (IOException cannotTell) {
                return true;
            }
            if (open.isEmpty()) return true;
            int answer = JOptionPane.showConfirmDialog(frame, "Still open: " + String.join(", ", open)
                    + "\nQuit it completely (check the system tray), then click OK.",
                    "Close your launcher", JOptionPane.OK_CANCEL_OPTION);
            if (answer != JOptionPane.OK_OPTION) return false;
        }
    }

    /**
     * Cleans out leftovers. Old jars are overwritten with this version, not deleted:
     * a program still pointing at one would otherwise fail to start Java.
     */
    private static void clean(Path current) throws IOException {
        for (File f : new File[]{Signals.saved(), Signals.running(), Signals.quit(), Log.file(), Diag.file()})
            f.delete();
        File[] old = home().listFiles((dir, name) -> name.matches(OURS) || name.startsWith("update-"));
        if (old == null) return;
        for (File f : old) {
            if (f.getName().equals(current.getFileName().toString())) continue;
            try {
                if (f.getName().startsWith("update-")) f.delete();
                else Files.copy(current, f.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException inUse) {
                Diag.add("Left an old file in use: " + f.getName());
            }
        }
    }

    static void install() throws Exception {
        home().mkdirs();
        Watch.stop(); // it holds the installed jar open
        Path target = installedJar().toPath();
        Path self = Paths.get(Installer.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        boolean same = Files.exists(target) && java.util.Arrays.equals(
                Files.readAllBytes(self), Files.readAllBytes(target));
        if (!same) {
            try {
                Files.copy(self, target, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException inUse) {
                throw new IOException("The old copy is in use. Close Minecraft and your launcher, then retry.");
            }
        }
        // The update runs from a temporary file, which the cleanup must not treat as current.
        clean(target);
        int profileCount = 0;
        for (File file : Profiles.files()) {
            int found = Profiles.count(file);
            int changed = Profiles.update(file, target.toString());
            profileCount += found;
            Diag.add("Launcher installations found: " + found + "; updated: " + changed);
        }
        lastInstallProfiles = profileCount;
        String path = target.toString();
        if (os().startsWith("windows")) {
            String value = with(windowsValue(), path);
            if (value.length() > 1024) throw new IOException(VAR + " is too long to edit safely.");
            exec("setx", VAR, value.replace("\"", "\\\""));
            if (!windowsValue().equals(value))
                throw new IOException("The setting did not save correctly. Click Uninstall to remove it.");
        } else if (os().startsWith("mac")) {
            String value = with(System.getenv(VAR), path);
            Files.createDirectories(plist().getParent());
            write(plist(), "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plist version=\"1.0\"><dict>\n"
                    + "<key>Label</key><string>zerotelemetry</string>\n<key>ProgramArguments</key><array>"
                    + "<string>/bin/launchctl</string><string>setenv</string><string>" + VAR + "</string><string>"
                    + xml(value) + "</string></array>\n<key>RunAtLoad</key><true/>\n</dict></plist>\n");
            exec("launchctl", "setenv", VAR, value);
        } else {
            unix(path);
        }
        try {
            if (Watch.optOut().exists()) Watch.disable();
            else Watch.enable(target.toFile());
        } catch (Exception e) {
            Diag.add("The helper for new launcher profiles did not start: " + e.getMessage());
        }
    }

    static void uninstall() throws Exception {
        Watch.disable(); // first, or it would add us straight back
        int profileCount = 0;
        for (File file : Profiles.files()) profileCount += Profiles.update(file, null);
        lastUninstallProfiles = profileCount;
        if (os().startsWith("windows")) {
            String value = windowsValue(), rest = without(value);
            if (!value.isEmpty()) {
                if (rest.isEmpty()) exec("reg", "delete", "HKCU\\Environment", "/v", VAR, "/f");
                else exec("setx", VAR, rest.replace("\"", "\\\""));
            }
        } else if (os().startsWith("mac")) {
            Files.deleteIfExists(plist());
            String rest = without(System.getenv(VAR));
            if (rest.isEmpty()) exec("launchctl", "unsetenv", VAR);
            else exec("launchctl", "setenv", VAR, rest);
        } else {
            unix(null);
        }
        // The jar stays: programs already running still point at it until the restart.
    }

    private static Path plist() {
        return Paths.get(System.getProperty("user.home"), "Library", "LaunchAgents", "zerotelemetry.plist");
    }

    /** Linux: graphical sessions (environment.d) and login shells (.profile). */
    private static void unix(String jarPath) throws IOException {
        String user = System.getProperty("user.home");
        Path conf = Paths.get(user, ".config", "environment.d", "zerotelemetry.conf");
        Path profile = Paths.get(user, ".profile");
        String old = Files.exists(profile) ? new String(Files.readAllBytes(profile), StandardCharsets.UTF_8) : "";
        String clean = old.replaceAll("(?m)^.*" + MARK + "\\R?", "");
        if (jarPath == null) {
            Files.deleteIfExists(conf);
            if (!clean.equals(old)) write(profile, clean);
            return;
        }
        if (jarPath.matches(".*[\"'$`\\\\].*")) throw new IOException("Unsupported character in home folder path.");
        String option = "\"-javaagent:" + jarPath + "\"";
        Files.createDirectories(conf.getParent());
        write(conf, VAR + "='${" + VAR + ":-} " + option + "'\n");
        if (!clean.isEmpty() && !clean.endsWith("\n")) clean += "\n";
        write(profile, clean + "export " + VAR + "=\"${" + VAR + ":-} \"'" + option + "' " + MARK + "\n");
    }

    private static String windowsValue() throws Exception {
        Process p = new ProcessBuilder("reg", "query", "HKCU\\Environment", "/v", VAR).start();
        String out = read(p.getInputStream());
        if (p.waitFor() != 0) return "";
        for (String line : out.split("\\R")) {
            String[] part = line.trim().split("\\s+REG(?:_EXPAND)?_SZ\\s+", 2);
            if (part.length == 2 && part[0].equalsIgnoreCase(VAR)) return part[1];
        }
        return "";
    }

    private static void exec(String... command) throws Exception {
        Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
        String out = read(p.getInputStream());
        if (p.waitFor() != 0) throw new IOException(command[0] + " failed: " + out.trim());
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        for (int n; (n = in.read(buffer)) >= 0; ) out.write(buffer, 0, n);
        return new String(out.toByteArray(), Charset.defaultCharset());
    }

    private static void write(Path file, String text) throws IOException {
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    private static String xml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
