package zt;

import java.io.*;
import java.lang.instrument.*;
import java.security.ProtectionDomain;
import java.util.*;
import java.util.function.Consumer;
import zt.asm.*;

/**
 * Switches off Minecraft Java Edition telemetry inside Mojang's authlib.
 * It may be loaded into EVERY Java program, so it stays silent unless it sees Minecraft.
 */
public final class Agent implements ClassFileTransformer {
    private static final String SESSION = "com/mojang/authlib/minecraft/TelemetrySession";
    private static final String SERVICE = "com/mojang/authlib/yggdrasil/YggdrasilUserApiService";
    private static final String GLFW = "org/lwjgl/glfw/GLFW";
    private static final String SDL = "org/lwjgl/sdl/SDLVideo";
    /** The only thing needed from the game's screen code is its class loader. Nothing there is changed. */
    private static volatile String minecraftClass = Names.current.internal(Names.MINECRAFT);

    /** Also used by tests to set up a version without launching it. */
    static void useNames(Game game, Names names) {
        Names.current = names;
        minecraftClass = names.internal(Names.MINECRAFT);
        Compat.game(game, names);
        Compat.step("Built-in settings screen", !names.usable
                ? "off (no name table); click the badge for the settings window" : "waiting for the menu");
    }

    private static boolean attaching;

    private static void retransform(Instrumentation inst, Class<?> type) {
        if (!inst.isModifiableClass(type)) return;
        try { inst.retransformClasses(type); }
        catch (Throwable problem) { log("Could not update " + type.getName() + ": " + problem); }
    }

    /** Used when the helper adds ZeroTelemetry to a game that is already starting. */
    public static void agentmain(String args, Instrumentation inst) {
        if (System.getProperties().containsKey("zerotelemetry.frame")) return;
        attaching = true;
        premain(args, inst);
        String game = Names.current.internal(Names.MINECRAFT).replace('/', '.');
        boolean late = false;
        for (Class<?> type : inst.getAllLoadedClasses()) {
            String name = type.getName();
            if (name.equals(game)) late = true;
            if (name.replace('.', '/').equals(GLFW) || name.replace('.', '/').equals(SDL) || name.equals(game))
                retransform(inst, type);
        }
        Compat.step("Attached", late ? "after the game had started; telemetry from its first moments may have been sent"
                : "while the game was starting");
        Diag.add(late ? "Attached late: earlier telemetry may have been sent." : "Attached during startup.");
    }

    public static void premain(String args, Instrumentation inst) {
        if (System.getProperties().containsKey("zerotelemetry.frame")) return;
        // Hooks use JDK types only, so patched classes can reach them from any mod loader.
        Indicator indicator = new Indicator();
        System.getProperties().put("zerotelemetry.frame", indicator);
        System.getProperties().put("zerotelemetry.title", indicator.title());
        System.getProperties().put("zerotelemetry.ui.init", (Consumer<Object>) UiHooks::init);
        System.getProperties().put("zerotelemetry.ui.render", (Consumer<Object[]>) UiHooks::renderArgs);
        System.getProperties().put("zerotelemetry.ui.close", (Consumer<Object>) UiHooks::close);
        System.setProperty("zerotelemetry.active", Update.VERSION);
        // Block first: in a game that is already running, the name download below can take a while.
        System.getProperties().put("zerotelemetry.note", new Log());
        inst.addTransformer(new Agent(), true);
        if (attaching)
            for (Class<?> type : inst.getAllLoadedClasses())
                if (type.getName().startsWith("com.mojang.authlib.")) retransform(inst, type);
        Diag.start();
        if (Game.isMinecraft()) {
            Game game = Game.detect();
            Diag.add("Detected " + game + ".");
            useNames(game, Mappings.load(game));
        }
        ScreenWatch.start();
        Network.install(inst);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (State.seen && !State.blocked) log("WARNING: telemetry was NOT blocked this session.");
        }));
    }

    @Override
    public byte[] transform(ClassLoader loader, String name, Class<?> redefined,
                            ProtectionDomain domain, byte[] bytes) {
        if (name == null) return null;
        // Screen classes are only observed, never rewritten: rewriting them caused startup crashes.
        if (name.equals(minecraftClass)) {
            State.minecraftLoader = loader;
            return null;
        }
        boolean auth = name.startsWith("com/mojang/authlib/");
        if (!auth && !name.equals(GLFW) && !name.equals(SDL)) return null;
        try {
            if (auth) return patchAuth(loader, name, bytes);
            State.windowSeen = true;
            if (name.equals(GLFW)) State.glfwLoader = loader;
            Diag.add("Found window code: " + name);
            return patchWindow(name, bytes);
        } catch (Throwable t) {
            log("WARNING: could not patch " + name + ": " + t);
            return null;
        }
    }

    private interface Body { void write(MethodVisitor mv); }

    private static byte[] patchAuth(ClassLoader loader, String name, byte[] bytes) throws IOException {
        if (name.equals(SERVICE)) {
            State.seen = true;
            Diag.add("Found Minecraft's telemetry code (loader: " + (loader == null ? "boot" : loader.getClass().getName()) + ")");
        }
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        boolean[] changed = {false}, session = {false};
        boolean canDisable = hasDisabledSession(loader);

        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String method, String desc, String sig, String[] ex) {
                MethodVisitor out = super.visitMethod(access, method, desc, sig, ex);
                if ((access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) return out;
                if (method.equals("newTelemetrySession") && desc.endsWith(")L" + SESSION + ";")) {
                    if (!canDisable) return out;
                    changed[0] = session[0] = true;
                    return replace(out, mv -> {
                        mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/System", "getProperties",
                                "()Ljava/util/Properties;", false);
                        mv.visitLdcInsn("zerotelemetry.note");
                        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/util/Properties", "get",
                                "(Ljava/lang/Object;)Ljava/lang/Object;", false);
                        mv.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/Runnable");
                        mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/lang/Runnable", "run", "()V", true);
                        mv.visitFieldInsn(Opcodes.GETSTATIC, SESSION, "DISABLED", "L" + SESSION + ";");
                        mv.visitInsn(Opcodes.ARETURN);
                    });
                }
                if (name.endsWith("$Privileges") && method.equals("getTelemetry") && desc.equals("()Z")) {
                    changed[0] = true;
                    return replace(out, mv -> {
                        mv.visitInsn(Opcodes.ICONST_0);
                        mv.visitInsn(Opcodes.IRETURN);
                    });
                }
                return out;
            }
        }, 0);

        if (session[0]) {
            State.seen = State.blocked = true;
            log("Telemetry BLOCKED.");
            Log.add("Telemetry blocker active (ZeroTelemetry " + Update.VERSION + ", level " + State.level + ")");
            UiHooks.checkForUpdateAtStartup();
        } else if (name.equals(SERVICE)) {
            log("WARNING: Minecraft's telemetry code changed. NOT blocked. Check for an update.");
        }
        return changed[0] ? writer.toByteArray() : null;
    }

    /** Adds the badge hook (GLFW frame swap) and the window title hook (GLFW and SDL). */
    private static byte[] patchWindow(String name, byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        boolean[] changed = {false};
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String method, String desc, String sig, String[] ex) {
                MethodVisitor out = super.visitMethod(access, method, desc, sig, ex);
                boolean swap = name.equals(GLFW) && method.equals("glfwSwapBuffers") && desc.equals("(J)V");
                boolean title = (method.equals("glfwSetWindowTitle") || method.equals("SDL_SetWindowTitle"))
                        && desc.startsWith("(JLjava/lang/CharSequence;)");
                if (!swap && !title) return out;
                changed[0] = true;
                return new MethodVisitor(Opcodes.ASM9, out) {
                    @Override
                    public void visitCode() {
                        super.visitCode();
                        if (swap) {
                            hook("zerotelemetry.frame", "java/util/function/LongConsumer");
                            super.visitVarInsn(Opcodes.LLOAD, 0);
                            super.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/function/LongConsumer",
                                    "accept", "(J)V", true);
                        } else {
                            hook("zerotelemetry.title", "java/util/function/UnaryOperator");
                            super.visitVarInsn(Opcodes.ALOAD, 2);
                            super.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/function/UnaryOperator",
                                    "apply", "(Ljava/lang/Object;)Ljava/lang/Object;", true);
                            super.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/CharSequence");
                            super.visitVarInsn(Opcodes.ASTORE, 2);
                        }
                    }

                    private void hook(String key, String type) {
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/System", "getProperties",
                                "()Ljava/util/Properties;", false);
                        super.visitLdcInsn(key);
                        super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/util/Properties", "get",
                                "(Ljava/lang/Object;)Ljava/lang/Object;", false);
                        super.visitTypeInsn(Opcodes.CHECKCAST, type);
                    }
                };
            }
        }, 0);
        return changed[0] ? writer.toByteArray() : null;
    }


    private static MethodVisitor replace(MethodVisitor out, Body body) {
        return new MethodVisitor(Opcodes.ASM9) {
            @Override
            public void visitCode() {
                out.visitCode();
                body.write(out);
                out.visitMaxs(0, 0);
                out.visitEnd();
            }
        };
    }

    private static boolean hasDisabledSession(ClassLoader loader) throws IOException {
        String path = SESSION + ".class";
        try (InputStream in = loader == null ? ClassLoader.getSystemResourceAsStream(path)
                                             : loader.getResourceAsStream(path)) {
            if (in == null) {
                Diag.add("Loader did not expose TelemetrySession; using the known authlib layout.");
                return true;
            }
            boolean[] found = {false};
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public FieldVisitor visitField(int access, String field, String desc, String sig, Object value) {
                    if (field.equals("DISABLED") && desc.equals("L" + SESSION + ";")) found[0] = true;
                    return null;
                }
            }, ClassReader.SKIP_CODE);
            return found[0];
        }
    }

    static void log(String message) {
        Diag.add(message);
        System.out.println("[ZeroTelemetry] " + message);
    }
}
