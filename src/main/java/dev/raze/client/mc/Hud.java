package dev.raze.client.mc;

import dev.raze.client.RazeClient;
import dev.raze.client.core.Module;
import dev.raze.client.core.Themes;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public final class Hud {
    public static void render(DrawContext g) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        Features.frame();
        Features.pollMouse(mc);
        if (mc.currentScreen instanceof HudEditor) return;
        for (Module m : RazeClient.MODULES.all) if (m.hasHud && m.enabled) draw(g, mc, m, false);
        if (RazeClient.on("memoryalert")) {
            Runtime r = Runtime.getRuntime();
            long used = (r.totalMemory() - r.freeMemory()) * 100 / r.maxMemory();
            if (used >= RazeClient.value("memoryalert", "Limite %")) g.drawCenteredTextWithShadow(mc.textRenderer,
                "Memória em " + used + "%", g.getScaledWindowWidth() / 2, 4, 0xFFFF5555);
        }
    }

    /** Desenha um elemento e devolve {largura, altura} sem escala. No editor mostra um exemplo se estiver vazio. */
    static int[] draw(DrawContext g, MinecraftClient mc, Module m, boolean preview) {
        g.getMatrices().pushMatrix();
        g.getMatrices().translate((float) m.x, (float) m.y);
        g.getMatrices().scale((float) m.scale, (float) m.scale);
        int[] size = content(g, mc, m.id);
        if (size == null) size = preview ? lines(g, mc, List.of(m.name)) : new int[] { 0, 0 };
        g.getMatrices().popMatrix();
        return size;
    }

    private record Cached(long at, List<String> lines) {}
    private static final Map<String, Cached> CACHE = new HashMap<>();

    private static List<String> cached(String id, long now, Supplier<List<String>> source) {
        Cached c = CACHE.get(id);
        if (c == null || now - c.at >= 100) CACHE.put(id, c = new Cached(now, source.get()));
        return c.lines;
    }

    private static int[] content(DrawContext g, MinecraftClient mc, String id) {
        long now = System.currentTimeMillis();
        switch (id) {
            case "fps": return lines(g, mc, cached(id, now, () -> List.of(mc.getCurrentFps() + " FPS")));
            case "frametime": return lines(g, mc, cached(id, now, () -> List.of(
                String.format("%.1f ms  média %.0f FPS", Features.FRAMES.frameMs, Features.FRAMES.averageFps),
                String.format("1%% %.0f  0.1%% %.0f  travadas %d", Features.FRAMES.low1, Features.FRAMES.low01, Features.FRAMES.stutters))));
            case "cps": return lines(g, mc, List.of(Features.LEFT.get(now) + " | " + Features.RIGHT.get(now) + " CPS"));
            case "clock": return lines(g, mc, cached(id, now, () -> List.of(String.format("%tR", LocalTime.now()))));
            case "coords": return lines(g, mc, cached(id, now, () -> List.of(String.format("XYZ %.0f %.0f %.0f", mc.player.getX(), mc.player.getY(), mc.player.getZ()))));
            case "memory": {
                Runtime r = Runtime.getRuntime();
                return lines(g, mc, List.of(((r.totalMemory() - r.freeMemory()) >> 20) + " / " + (r.maxMemory() >> 20) + " MB"));
            }
            case "ping": {
                PlayerListEntry e = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
                return e == null ? null : lines(g, mc, List.of(e.getLatency() + " ms"));
            }
            case "potions": {
                List<String> out = new ArrayList<>();
                for (StatusEffectInstance e : mc.player.getStatusEffects()) {
                    String time = e.isInfinite() ? "∞" : String.format("%d:%02d", e.getDuration() / 1200, e.getDuration() / 20 % 60);
                    out.add(e.getEffectType().value().getName().getString() + " " + (e.getAmplifier() + 1) + "  " + time);
                }
                return out.isEmpty() ? null : lines(g, mc, out);
            }
            case "serveraddress": return lines(g, mc, List.of(mc.getCurrentServerEntry() == null ? "Um jogador" : mc.getCurrentServerEntry().address));
            case "watermark": return lines(g, mc, cached(id, now, () -> List.of("RazeClient  " + mc.getCurrentFps() + " FPS")));
            case "saturation": return lines(g, mc, List.of(String.format("Saturação %.1f", mc.player.getHungerManager().getSaturationLevel())));
            case "speed": return lines(g, mc, cached(id, now, () -> List.of(String.format("%.1f blocos/s", Features.speed))));
            case "itemcount": {
                ItemStack held = mc.player.getMainHandStack();
                return held.isEmpty() ? null : lines(g, mc, List.of(held.getName().getString() + " x" + count(mc, held.getItem())));
            }
            case "totemcounter": return lines(g, mc, List.of("Totens: " + count(mc, Items.TOTEM_OF_UNDYING)));
            case "reach": return Features.target == null ? null : lines(g, mc, List.of(String.format("%.2f blocos", Features.reach)));
            case "combo": return Features.combo < 2 || now - Features.lastAttack > 3000 ? null : lines(g, mc, List.of(Features.combo + " combo"));
            case "target": {
                if (Features.target == null) return null;
                return lines(g, mc, List.of(Features.target.getName().getString(),
                    String.format("Vida %.1f / %.0f", Features.target.getHealth(), Features.target.getMaxHealth()),
                    String.format("Alcance %.2f", Features.reach)));
            }
            case "armor": {
                List<ItemStack> pieces = new ArrayList<>();
                for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
                    ItemStack s = mc.player.getEquippedStack(slot);
                    if (!s.isEmpty()) pieces.add(s);
                }
                if (pieces.isEmpty()) return null;
                int y = 0;
                for (ItemStack s : pieces) {
                    g.drawItem(s, 0, y);
                    if (s.getMaxDamage() > 0) g.drawText(mc.textRenderer, String.valueOf(s.getMaxDamage() - s.getDamage()), 19, y + 4, text(), RazeClient.CONFIG.look.shadows);
                    y += 17;
                }
                return new int[] { 46, y };
            }
            case "keystrokes": {
                box(g, mc, "W", 21, 0, 19, mc.options.forwardKey.isPressed());
                box(g, mc, "A", 0, 21, 19, mc.options.leftKey.isPressed());
                box(g, mc, "S", 21, 21, 19, mc.options.backKey.isPressed());
                box(g, mc, "D", 42, 21, 19, mc.options.rightKey.isPressed());
                box(g, mc, "LMB", 0, 42, 30, mc.options.attackKey.isPressed());
                box(g, mc, "RMB", 31, 42, 30, mc.options.useKey.isPressed());
                return new int[] { 61, 61 };
            }
            default: return null;
        }
    }

    private static int count(MinecraftClient mc, Item item) {
        int total = 0;
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            ItemStack s = mc.player.getInventory().getStack(i);
            if (s.isOf(item)) total += s.getCount();
        }
        return total;
    }
    private static int text() { return 0xFF000000 | RazeClient.CONFIG.look.current().text(); }
    private static int background() {
        Themes.Look l = RazeClient.CONFIG.look;
        return ((int) (l.opacity * 150) << 24) | l.current().background();
    }
    private static int[] lines(DrawContext g, MinecraftClient mc, List<String> lines) {
        int w = 0;
        for (String s : lines) w = Math.max(w, mc.textRenderer.getWidth(s));
        g.fill(0, 0, w + 6, lines.size() * 10 + 2, background());
        for (int i = 0; i < lines.size(); i++) g.drawText(mc.textRenderer, lines.get(i), 3, 2 + i * 10, text(), RazeClient.CONFIG.look.shadows);
        return new int[] { w + 6, lines.size() * 10 + 2 };
    }
    private static void box(DrawContext g, MinecraftClient mc, String label, int x, int y, int w, boolean down) {
        g.fill(x, y, x + w, y + 19, down ? 0xC0000000 | RazeClient.CONFIG.look.accentColor() : background());
        g.drawText(mc.textRenderer, label, x + (w - mc.textRenderer.getWidth(label)) / 2, y + 6, text(), RazeClient.CONFIG.look.shadows);
    }
}
