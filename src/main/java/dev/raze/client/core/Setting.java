package dev.raze.client.core;

/** Opção de um módulo: liga/desliga, número com passo ou lista de modos. */
public final class Setting {
    public enum Type { BOOL, NUMBER, MODE }
    public final String name;
    public final Type type;
    public final double min, max, step;
    public final String[] modes;
    private final double initial;
    private double value;

    private Setting(String name, Type type, double initial, double min, double max, double step, String[] modes) {
        this.name = name; this.type = type; this.initial = initial; this.value = initial;
        this.min = min; this.max = max; this.step = step; this.modes = modes;
    }
    public static Setting bool(String n, boolean v) { return new Setting(n, Type.BOOL, v ? 1 : 0, 0, 1, 1, null); }
    public static Setting number(String n, double v, double min, double max, double step) { return new Setting(n, Type.NUMBER, v, min, max, step, null); }
    public static Setting mode(String n, String... modes) { return new Setting(n, Type.MODE, 0, 0, modes.length - 1, 1, modes); }

    public double get() { return value; }
    public boolean on() { return value != 0; }
    public String mode() { return modes[(int) value]; }
    public void set(double v) {
        if (Double.isNaN(v)) return;
        double snapped = min + Math.round((v - min) / step) * step;
        value = Math.round(Math.max(min, Math.min(max, snapped)) * 1000) / 1000.0;
    }
    /** direction = +1 ou -1; listas e booleanos dão a volta. */
    public void cycle(int direction) {
        if (type == Type.BOOL) value = on() ? 0 : 1;
        else if (type == Type.MODE) value = Math.floorMod((int) value + direction, modes.length);
        else set(value + step * direction);
    }
    public void reset() { value = initial; }
    public String display() {
        if (type == Type.BOOL) return on() ? "Sim" : "Não";
        if (type == Type.MODE) return mode();
        return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value);
    }
}
