package zt;

import java.io.File;
import java.lang.instrument.*;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.ProtectionDomain;
import java.util.function.UnaryOperator;
import zt.asm.*;

/**
 * Levels 2 and 3: filter Java's name lookups. A refused name is swapped for one that
 * can never resolve, so the caller just sees an ordinary "unknown host" error.
 */
final class Network implements UnaryOperator<Object>, ClassFileTransformer {
    static final int MINECRAFT = 1, MODS = 2, STRICT = 3;
    static final String BLOCKED = "blocked.invalid";

    private static final String[] ANALYTICS = {
        "bstats.org", "sentry.io", "posthog.com", "google-analytics.com",
        "analytics.google.com", "mixpanel.com", "amplitude.com", "segment.io"};
    private static final String[] GAME = {
        "mojang.com", "minecraft.net", "minecraftservices.com", "xboxlive.com",
        "microsoft.com", "microsoftonline.com", "live.com"};

    private final int level;
    private Network(int level) { this.level = level; }

    static File file() { return new File(Installer.home(), "level"); }

    static int level() {
        try {
            int n = Integer.parseInt(new String(Files.readAllBytes(file().toPath()), StandardCharsets.UTF_8).trim());
            return n >= MINECRAFT && n <= STRICT ? n : MINECRAFT;
        } catch (Exception e) {
            return MINECRAFT;
        }
    }

    static void install(Instrumentation inst) {
        int level = level();
        State.level = level;
        if (level == MINECRAFT) return;
        Network network = new Network(level);
        System.getProperties().put("zerotelemetry.lookup", network);
        try {
            inst.addTransformer(network, true);
            inst.retransformClasses(InetAddress.class);
        } catch (Throwable t) {
            State.level = MINECRAFT;
            Agent.log("WARNING: network filter failed (" + t + "). Only Minecraft telemetry is blocked.");
        }
    }

    static boolean matches(String host, String[] domains) {
        for (String d : domains)
            if (host.equals(d) || host.endsWith("." + d)) return true;
        return false;
    }

    /** web = the lookup comes from an HTTP client, not from joining a server. */
    static boolean refuse(int level, String host, boolean web) {
        String h = host.toLowerCase(java.util.Locale.ROOT);
        if (h.endsWith(".")) h = h.substring(0, h.length() - 1);
        if (h.equals("localhost") || h.equals("127.0.0.1") || h.equals("::1")) return false;
        if (level >= MODS && matches(h, ANALYTICS)) return true;
        return level == STRICT && web && !matches(h, GAME);
    }

    private static boolean fromWebClient() {
        for (StackTraceElement frame : new Throwable().getStackTrace()) {
            String c = frame.getClassName();
            if (c.startsWith("sun.net.") || c.startsWith("jdk.internal.net.http.")
                    || c.startsWith("okhttp3.") || c.contains("org.apache.http.")
                    || c.contains("org.apache.hc.")) return true;
        }
        return false;
    }

    @Override
    public Object apply(Object value) {
        if (value == null || !State.seen || BLOCKED.equals(value)) return value;      // only ever inside Minecraft
        if (!refuse(level, value.toString(), level == STRICT && fromWebClient())) return value;
        Log.add("Refused connection to " + value);
        return BLOCKED;
    }

    @Override
    public byte[] transform(ClassLoader loader, String name, Class<?> redefined,
                            ProtectionDomain domain, byte[] bytes) {
        if (!"java/net/InetAddress".equals(name)) return null;
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String method, String desc, String sig, String[] ex) {
                MethodVisitor out = super.visitMethod(access, method, desc, sig, ex);
                if (!(method.equals("getByName") || method.equals("getAllByName"))
                        || !desc.startsWith("(Ljava/lang/String;)")) return out;
                return new MethodVisitor(Opcodes.ASM9, out) {
                    @Override
                    public void visitCode() {
                        super.visitCode();
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/System", "getProperties",
                                "()Ljava/util/Properties;", false);
                        super.visitLdcInsn("zerotelemetry.lookup");
                        super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/util/Properties", "get",
                                "(Ljava/lang/Object;)Ljava/lang/Object;", false);
                        super.visitTypeInsn(Opcodes.CHECKCAST, "java/util/function/UnaryOperator");
                        super.visitVarInsn(Opcodes.ALOAD, 0);
                        super.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/function/UnaryOperator",
                                "apply", "(Ljava/lang/Object;)Ljava/lang/Object;", true);
                        super.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/String");
                        super.visitVarInsn(Opcodes.ASTORE, 0);
                    }
                };
            }
        }, 0);
        return writer.toByteArray();
    }
}
