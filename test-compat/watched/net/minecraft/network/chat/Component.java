package net.minecraft.network.chat;
import java.util.*;
public interface Component { String getString(); static Component literal(String s){return () -> s;} }
