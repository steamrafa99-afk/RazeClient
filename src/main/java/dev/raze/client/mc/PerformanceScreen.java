package dev.raze.client.mc;

import com.sun.management.OperatingSystemMXBean;
import dev.raze.client.RazeClient;
import dev.raze.client.core.Presets;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Métricas atuais, escolha de preset e comparação antes de aplicar. */
public final class PerformanceScreen extends Screen {
    private Presets.Preset selected = Presets.ALL[0];
    private final List<String> stats = new ArrayList<>();
    private long updated;

    PerformanceScreen() { super(Text.literal("Raze Performance Center")); }

    @Override
    protected void init() {
        for (int i = 0; i < Presets.ALL.length; i++) {
            Presets.Preset p = Presets.ALL[i];
            addDrawableChild(ButtonWidget.builder(Text.literal(p.name()), b -> selected = p)
                .dimensions(8, 24 + i * 21, 120, 19).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Aplicar preset"), b -> {
            Presets.apply(selected, RazeClient.MODULES);
            Features.QUALITY.reset();
            RazeClient.save();
            updated = 0;
        }).dimensions(8, 24 + Presets.ALL.length * 21 + 4, 120, 20).build());
    }

    private void refresh() {
        stats.clear();
        Runtime r = Runtime.getRuntime();
        double cpu = ManagementFactory.getPlatformMXBean(OperatingSystemMXBean.class).getProcessCpuLoad();
        stats.add("FPS atual: " + client.getCurrentFps() + String.format("   média: %.0f", Features.FRAMES.averageFps));
        stats.add(String.format("Frame time: %.1f ms   1%% low: %.0f   0.1%% low: %.0f", Features.FRAMES.frameMs, Features.FRAMES.low1, Features.FRAMES.low01));
        stats.add("Travadas na amostra: " + Features.FRAMES.stutters);
        stats.add("RAM: " + ((r.totalMemory() - r.freeMemory()) >> 20) + " / " + (r.maxMemory() >> 20) + " MB");
        stats.add("CPU do jogo: " + (cpu < 0 ? "indisponível" : Math.round(cpu * 100) + "%"));
        stats.add("Render distance: " + client.options.getViewDistance().getValue() + " chunks");
        stats.add("Partículas ativas: " + client.particleManager.getDebugString());
        stats.add("Entidades desenhadas: " + Features.entitiesDrawn);
        stats.add("Modo: " + Presets.current(RazeClient.MODULES) + String.format("   qualidade dinâmica: %.0f%%", Features.QUALITY.quality() * 100));
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        if (System.currentTimeMillis() - updated > 500) { updated = System.currentTimeMillis(); refresh(); }
        g.drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xFFFFFFFF);
        int x = 140, y = 26;
        for (String line : stats) { g.drawTextWithShadow(textRenderer, line, x, y, 0xFFDDDDDD); y += 11; }
        y += 8;
        compare(g, x, y, "Opção", "Atual", selected.name(), 0xFFFFD050);
        var particles = RazeClient.MODULES.get("particlecontrol");
        var cull = RazeClient.MODULES.get("entityculling");
        var smart = RazeClient.MODULES.get("smartfps");
        String[] explosions = { "Todas", "Reduzidas", "Nenhuma" };
        compare(g, x, y += 12, "Partículas", particles.enabled ? particles.setting("Densidade").display() + "%" : "desligado",
            selected.particles() ? selected.density() + "%" : "desligado", 0xFFFFFFFF);
        compare(g, x, y += 11, "Máx. por tick", particles.enabled ? particles.setting("Max por tick").display() : "-",
            selected.particles() ? "" + selected.maxPerTick() : "-", 0xFFFFFFFF);
        compare(g, x, y += 11, "Explosões", particles.enabled ? particles.setting("Explosoes").mode() : "Todas", explosions[selected.explosions()], 0xFFFFFFFF);
        compare(g, x, y += 11, "Fumaça", particles.enabled && particles.setting("Ocultar fumaca").on() ? "oculta" : "visível",
            selected.hideSmoke() ? "oculta" : "visível", 0xFFFFFFFF);
        compare(g, x, y += 11, "Decoração até", cull.enabled ? cull.setting("Molduras").display() + " blocos" : "sem limite",
            selected.culling() ? selected.distance() + " blocos" : "sem limite", 0xFFFFFFFF);
        compare(g, x, y += 11, "Smart FPS", smart.enabled ? smart.setting("Alvo FPS").display() : "desligado",
            selected.adaptive() ? "" + selected.targetFps() : "desligado", 0xFFFFFFFF);
    }

    private void compare(DrawContext g, int x, int y, String name, String now, String preset, int color) {
        g.drawTextWithShadow(textRenderer, name, x, y, color);
        g.drawTextWithShadow(textRenderer, now, x + 85, y, color);
        g.drawTextWithShadow(textRenderer, preset, x + 165, y, color);
    }

    @Override
    public void close() { client.setScreen(new ClickGui()); }
}
