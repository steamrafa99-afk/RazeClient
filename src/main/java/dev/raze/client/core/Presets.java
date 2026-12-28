package dev.raze.client.core;

/** Presets mexem só nas opções de desempenho do RazeClient, nunca nas configurações do Minecraft. */
public final class Presets {
    /** explosions: 0 todas, 1 reduzidas, 2 nenhuma. distance: alcance dos objetos decorativos. */
    public record Preset(String name, boolean particles, int density, int maxPerTick, int explosions, boolean hideSmoke,
                         boolean culling, int distance, boolean adaptive, int targetFps) {}

    public static final Preset[] ALL = {
        new Preset("Desligado", false, 100, 2000, 0, false, false, 128, false, 120),
        new Preset("Balanced", true, 80, 600, 0, false, true, 96, false, 120),
        new Preset("Competitive", true, 60, 400, 1, false, true, 64, true, 144),
        new Preset("Stable FPS", true, 60, 300, 1, false, true, 64, true, 100),
        new Preset("Crystal PvP Extreme", true, 30, 200, 2, true, true, 48, true, 144),
        new Preset("BoxPvP Extreme", true, 30, 150, 1, true, true, 32, true, 120),
        new Preset("Low-End Hardware", true, 30, 150, 1, true, true, 32, true, 60),
        new Preset("Maximum FPS", true, 10, 100, 2, true, true, 24, false, 120),
        new Preset("Extreme Performance", true, 20, 120, 2, true, true, 32, true, 144),
    };
    public static final String[] CULLED = { "Orbes de XP", "Suportes de armadura", "Molduras", "Quadros" };

    public static void apply(Preset p, Modules m) {
        Module particles = m.get("particlecontrol"), cull = m.get("entityculling"), smart = m.get("smartfps");
        particles.enabled = p.particles();
        particles.setting("Densidade").set(p.density());
        particles.setting("Max por tick").set(p.maxPerTick());
        particles.setting("Explosoes").set(p.explosions());
        particles.setting("Ocultar fumaca").set(p.hideSmoke() ? 1 : 0);
        cull.enabled = p.culling();
        for (String name : CULLED) cull.setting(name).set(p.distance());
        smart.enabled = p.adaptive();
        smart.setting("Alvo FPS").set(p.targetFps());
    }

    /** Nome do preset que corresponde às opções atuais, ou "Custom". */
    public static String current(Modules m) {
        for (Preset p : ALL) {
            Modules probe = new Modules();
            apply(p, probe);
            boolean same = true;
            for (String id : new String[] { "particlecontrol", "entityculling", "smartfps" }) {
                Module a = m.get(id), b = probe.get(id);
                same &= a.enabled == b.enabled;
                for (Setting s : a.settings) same &= !a.enabled || s.get() == b.setting(s.name).get();
            }
            if (same) return p.name();
        }
        return "Custom";
    }
}
