package dev.raze.client.core;

import java.util.ArrayList;
import java.util.List;

public final class Module {
    public enum Category { COMBAT, VISUALS, HUD, UTILITY, PERFORMANCE }
    public final String id, name, description;
    public final Category category;
    public final boolean hasHud;
    public final List<Setting> settings = new ArrayList<>();
    public boolean enabled, favorite;
    public int key = -1;              // tecla GLFW; -1 = nenhuma
    public double x, y, scale = 1;    // posição do elemento de HUD
    private final double homeX, homeY;

    Module(String id, String name, Category category, String description, boolean hasHud, double x, double y) {
        this.id = id; this.name = name; this.category = category; this.description = description;
        this.hasHud = hasHud; this.x = homeX = x; this.y = homeY = y;
    }
    Module with(Setting... s) { settings.addAll(List.of(s)); return this; }
    public Setting setting(String n) {
        for (Setting s : settings) if (s.name.equals(n)) return s;
        throw new IllegalArgumentException(id + " não tem a opção " + n);
    }
    public void resetPosition() { x = homeX; y = homeY; scale = 1; }
    public void reset() { enabled = false; favorite = false; key = -1; resetPosition(); settings.forEach(Setting::reset); }
}
