package zt;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.util.*;

/**
 * Catches games that started without ZeroTelemetry, such as a brand-new profile in a launcher that
 * is still holding old settings, or a launcher this installer does not know. Java lets a program of
 * the same user add an agent to a running Java process. A process's command line holds login
 * tokens, so it is only matched here and never stored or logged.
 */
final class Attach {
    private final Set<String> done = new HashSet<>();
    private final Map<String, Integer> tries = new HashMap<>();
    private final String self = ManagementFactory.getRuntimeMXBean().getName().split("@")[0];
    private boolean unavailable;

    static boolean looksLikeGame(String command) {
        return command.startsWith("net.minecraft.client.main.Main")
                || command.startsWith("org.prismlauncher.EntryPoint")
                || command.startsWith("org.multimc.EntryPoint")
                || command.contains("--accessToken ");
    }

    void scan(File jar) {
        if (unavailable) return;
        Class<?> machine;
        List<?> running;
        try {
            machine = Class.forName("com.sun.tools.attach.VirtualMachine");
            running = (List<?>) machine.getMethod("list").invoke(null);
        } catch (Throwable missing) {
            unavailable = true;
            Diag.add("This Java cannot attach to running games; only launcher profiles are covered.");
            return;
        }
        Set<String> alive = new HashSet<>();
        for (Object descriptor : running) {
            String id = null;
            try {
                Class<?> type = Class.forName("com.sun.tools.attach.VirtualMachineDescriptor");
                id = (String) type.getMethod("id").invoke(descriptor);
                alive.add(id);
                if (id.equals(self) || done.contains(id)) continue;
                if (!looksLikeGame((String) type.getMethod("displayName").invoke(descriptor))) continue;
                Object vm = machine.getMethod("attach", String.class).invoke(null, id);
                try {
                    Properties properties = (Properties) machine.getMethod("getSystemProperties").invoke(vm);
                    if (!properties.containsKey("zerotelemetry.active")) {
                        machine.getMethod("loadAgent", String.class).invoke(vm, jar.getAbsolutePath());
                        Diag.add("Attached to a Minecraft process that had started without ZeroTelemetry.");
                    }
                    done.add(id);
                } finally {
                    machine.getMethod("detach").invoke(vm);
                }
            } catch (Throwable problem) {
                // A game that is still starting may not answer yet, so try a few more times.
                if (id == null) continue;
                int count = tries.containsKey(id) ? tries.get(id) + 1 : 1;
                tries.put(id, count);
                if (count == 10) {
                    done.add(id);
                    Throwable cause = problem.getCause() != null ? problem.getCause() : problem;
                    Diag.add("Could not attach to a Minecraft process: " + cause.getClass().getSimpleName());
                }
            }
        }
        done.retainAll(alive); // process numbers get reused
        tries.keySet().retainAll(alive);
    }
}
