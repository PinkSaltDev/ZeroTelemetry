package com.mojang.authlib.yggdrasil;
import com.mojang.authlib.minecraft.TelemetrySession;
import java.util.concurrent.Executor;
public class YggdrasilUserApiService {
    public static class Privileges { public boolean getTelemetry() { return true; } }
    public TelemetrySession newTelemetrySession(Executor e) {
        if (e == null) { return () -> "SENT-A"; }
        return () -> "SENT-B";
    }
}
