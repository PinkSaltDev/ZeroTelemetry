package com.mojang.authlib.minecraft;
public interface TelemetrySession {
    TelemetrySession DISABLED = () -> "disabled";
    String send();
}
