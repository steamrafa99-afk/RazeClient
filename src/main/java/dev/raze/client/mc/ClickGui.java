package dev.raze.client.mc;

import dev.raze.client.RazeClient;
import dev.raze.client.core.Module;
import dev.raze.client.core.Setting;
import dev.raze.client.core.Themes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

/**
 * Menu em cartões: barra de categorias embaixo, busca, favoritos e painel de opções lateral.
 * Esquerdo: ligar. Direito (ou seta): opções. Meio: tecla. Coração: favorito.
 */
public final class ClickGui extends MenuScreen {
    private static final String[] TABS = { "Todos", "HUD", "PvP", "Utility", "Visual", "Performance", "Favoritos" };
    private static final Module.Category[] CATEGORIES = { null, Module.Category.HUD, Module.Category.COMBAT,
        Module.Category.UTILITY, Module.Category.VISUALS, Module.Category.PERFORMANCE, null };
    private static final int FAVORITES = 6;
    private static final int[] AMBIENT = { 0x5B7BD8, 0x4F74D6, 0xC86A3C, 0x2FA36B, 0x2C9AA8, 0x8A5CD6, 0xD8486A };
    private static final int[] ACCENTS = { -1, 0xE5304A, 0x4D7CFE, 0x3DDC84, 0xFFB020, 0x9D5CFF, 0xFFFFFF };
    private static final String[] ACCENT_NAMES = { "Do tema", "Vermelho", "Azul", "Verde", "Laranja", "Roxo", "Branco" };
    private static int tab; // lembrado enquanto o jogo está aberto

    private record Item(String id, String name, String group, int color, String icon, Module module, Runnable action, int number) {}
    private record Zone(String id, int x, int y, int w, int h, IntConsumer click, DoubleConsumer slide) {}

    private final List<Zone> zones = new ArrayList<>();
    private final Map<String, Float> anim = new HashMap<>();
    private Draw d;
    private Module binding, sheetModule;
    private boolean sheetOpen, sheetAppearance, closing;
    private String search = "", dropdown;
    private Zone sliding;
    private float k = 1, open, sheetT, dt, ambientR = -1, ambientG, ambientB, dockX = -1, dockW;
    private double scroll, scrollTarget, maxScroll, sheetScroll, maxSheetScroll, layoutScale;
    private int designW = 1370, designH = 720, mx, my;
    private long lastFrame = System.nanoTime(), tabSince = System.nanoTime();

    public ClickGui() { layoutScale = look().scale; }

    private Themes.Look look() { return RazeClient.CONFIG.look; }

    // ---------- primitivas ----------
    int col(int rgb, double alpha) { return ((int) (Math.max(0, Math.min(1, alpha * open)) * 255) << 24) | (rgb & 0xFFFFFF); }
    static int mix(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) ((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = (int) ((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        return r << 16 | g << 8 | (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
    }
    private static int on(int rgb) { return (rgb >> 16 & 255) * 3 + (rgb >> 8 & 255) * 6 + (rgb & 255) > 1600 ? 0x101014 : 0xFFFFFF; }

    void rect(int x, int y, int w, int h, int argb) { if ((argb >>> 24) > 3) d.rect(x, y, x + w, y + h, argb); }
    void round(int x, int y, int w, int h, int r, int argb) {
        if ((argb >>> 24) <= 3 || w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w, h) / 2);
        if (r < 2) { rect(x, y, w, h, argb); return; }
        d.texture("circle", x, y, r, r, 0, 0, 24, 24, 48, 48, argb);
        d.texture("circle", x + w - r, y, r, r, 24, 0, 24, 24, 48, 48, argb);
        d.texture("circle", x, y + h - r, r, r, 0, 24, 24, 24, 48, 48, argb);
        d.texture("circle", x + w - r, y + h - r, r, r, 24, 24, 24, 24, 48, 48, argb);
        rect(x + r, y, w - 2 * r, r, argb);
        rect(x, y + r, w, h - 2 * r, argb);
        rect(x + r, y + h - r, w - 2 * r, r, argb);
    }
    void icon(String name, int x, int y, int size, int argb) {
        if ((argb >>> 24) > 3) d.texture("icons/" + name, x, y, size, size, 0, 0, 48, 48, 48, 48, argb);
    }
    private String font(String key) { return look().font == 1 ? null : key; }
    private static int fontSize(String key) { return Integer.parseInt(key.substring(1)); }
    int textWidth(String s, String key) {
        int w = d.width(s, font(key));
        return look().font == 1 ? Math.round(w * fontSize(key) / 9f) : w;
    }
    /** top = topo das letras maiúsculas. */
    void text(String s, String key, int x, int top, int argb) {
        if ((argb >>> 24) <= 7 || s.isEmpty()) return;
        int size = fontSize(key);
        if (look().font == 1) { // fonte do Minecraft, ampliada
            d.push();
            d.translate(x, top);
            d.scale(size / 9f);
            d.text(s, null, 0, 0, argb, look().shadows);
            d.pop();
        } else d.text(s, key, x, top + Math.round(size * 0.72f) - 7, argb, look().shadows);
    }
    private String trim(String s, String key, int width) {
        if (textWidth(s, key) <= width) return s;
        while (!s.isEmpty() && textWidth(s + "...", key) > width) s = s.substring(0, s.length() - 1);
        return s + "...";
    }

    /** Valor que caminha suavemente até o alvo. */
    private float ease(String id, float target, float rate) {
        float v = anim.getOrDefault(id, 0f);
        v = look().animationSpeed == 0 ? target : v + (target - v) * Math.min(1, dt * rate * look().animationSpeed);
        if (Math.abs(v - target) < 0.004f) v = target;
        anim.put(id, v);
        return v;
    }
    private boolean over(int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    private void zone(String id, int x, int y, int w, int h, IntConsumer click) { zones.add(new Zone(id, x, y, w, h, click, null)); }

    // ---------- quadro ----------
    @Override
    void draw(DrawContext g, int mouseX, int mouseY) {
        long now = System.nanoTime();
        dt = (float) Math.min(0.1, (now - lastFrame) / 1e9);
        lastFrame = now;
        int speed = look().animationSpeed;
        open = speed == 0 ? (closing ? 0 : 1) : Math.max(0, Math.min(1, open + (closing ? -1 : 1) * dt * 5 * speed));
        if (closing && open <= 0) { closeNow(); return; }

        if (sliding == null) layoutScale = look().scale; // a escala só muda quando o mouse solta
        int pw = client.getWindow().getFramebufferWidth(), ph = client.getWindow().getFramebufferHeight();
        double u = Math.max(0.75, Math.min(2, Math.min(pw / 1370.0, ph / 720.0))) * layoutScale;
        u = Math.min(u, Math.min(pw / 900.0, ph / 520.0));
        k = (float) (u / client.getWindow().getScaleFactor());
        designW = (int) (pw / u);
        designH = (int) (ph / u);
        mx = (int) (mouseX / k);
        my = (int) (mouseY / k);

        int ambient = AMBIENT[tab];
        float blend = ambientR < 0 ? 1 : Math.min(1, dt * 6);
        if (ambientR < 0) { ambientR = ambientG = ambientB = 0; }
        ambientR += ((ambient >> 16 & 255) - ambientR) * blend;
        ambientG += ((ambient >> 8 & 255) - ambientG) * blend;
        ambientB += ((ambient & 255) - ambientB) * blend;
        ambient = (int) ambientR << 16 | (int) ambientG << 8 | (int) ambientB;

        d = new Draw(g, k);
        zones.clear();
        d.push();
        d.scale(k);
        // abre crescendo do centro
        float grow = 0.96f + 0.04f * (1 - (1 - open) * (1 - open));
        d.translate(designW * (1 - grow) / 2, designH * (1 - grow) / 2);
        d.scale(grow);

        Themes.Theme theme = look().current();
        double opacity = look().opacity * (look().style == 3 ? 0.72 : 1);
        round(30, 30, designW - 60, designH - 60, 22, col(mix(theme.background(), 0x17171C, 0.6), opacity));
        d.texture("cloud", 31, 31, designW - 62, 190, 0, 0, 512, 128, 512, 128, col(ambient, 0.75 * opacity));

        List<Item> items = items();
        drawCards(items);
        drawHeader(items);
        d.layer();
        drawDock();
        d.endLayer();

        sheetT = ease("sheet", sheetOpen ? 1 : 0, 12);
        if (sheetT > 0.01f) {
            d.layer();
            drawSheet();
            d.endLayer();
        }
        d.pop();
    }

    // ---------- itens ----------
    private static String group(Module.Category c) {
        return switch (c) {
            case COMBAT -> "PVP";
            case HUD -> "HUD";
            case UTILITY -> "UTILITY";
            case VISUALS -> "VISUAL";
            default -> "PERFORMANCE";
        };
    }
    private static int color(Module.Category c) {
        return switch (c) {
            case COMBAT -> AMBIENT[2];
            case HUD -> AMBIENT[1];
            case UTILITY -> AMBIENT[3];
            case VISUALS -> AMBIENT[4];
            default -> AMBIENT[5];
        };
    }

    private List<Item> items() {
        List<Item> list = new ArrayList<>();
        int number = 0;
        for (Module m : RazeClient.MODULES.all) {
            number++;
            boolean inTab = tab == 0 || (tab == FAVORITES ? m.favorite : m.category == CATEGORIES[tab]);
            if (!search.isEmpty() ? m.name.toLowerCase().contains(search.toLowerCase()) : inTab)
                list.add(new Item(m.id, m.name, group(m.category), color(m.category), Previews.icon(m.id), m, null, number));
        }
        special(list, "appearance", "Aparência", "VISUAL", AMBIENT[4], "palette", 4, () -> openSheet(null), ++number);
        special(list, "hudeditor", "Editor de HUD", "HUD", AMBIENT[1], "move", 1, () -> client.setScreen(new HudEditor()), ++number);
        special(list, "perfcenter", "Perf. Center", "PERFORMANCE", AMBIENT[5], "gauge", 5, () -> client.setScreen(new PerformanceScreen()), ++number);
        special(list, "profiles", "Perfis", "UTILITY", AMBIENT[3], "layers", 3, () -> client.setScreen(new ProfilesScreen()), ++number);
        return list;
    }
    private void special(List<Item> list, String id, String name, String group, int color, String icon, int home, Runnable action, int number) {
        boolean show = search.isEmpty() ? tab == 0 || tab == home : name.toLowerCase().contains(search.toLowerCase());
        if (show) list.add(new Item(id, name, group, color, icon, null, action, number));
    }

    // ---------- cartões ----------
    private void drawCards(List<Item> items) {
        int top = 184, bottom = designH - 31, left = 77, width = designW - 154;
        int gap = look().spacing * 3, ch = look().style == 2 ? 112 : 207;
        int columns = Math.max(2, Math.min(7, (width + gap) / (234 + gap)));
        int cw = (width - (columns - 1) * gap) / columns;
        int rows = (items.size() + columns - 1) / columns;
        maxScroll = Math.max(0, rows * (ch + gap) + 80 - (bottom - top));
        scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
        scroll = look().animationSpeed == 0 ? scrollTarget : scroll + (scrollTarget - scroll) * Math.min(1, dt * 14);
        double since = (System.nanoTime() - tabSince) / 1e9 * Math.max(1, look().animationSpeed);

        d.clip(31, top, designW - 31, bottom);
        for (int i = 0; i < items.size(); i++) {
            int x = left + (i % columns) * (cw + gap);
            float appear = look().animationSpeed == 0 ? 1 : (float) Math.max(0, Math.min(1, (since - Math.min(i, 14) * 0.025) / 0.22));
            int y = top + 2 + (i / columns) * (ch + gap) - (int) Math.round(scroll) + (int) ((1 - appear) * (1 - appear) * 18);
            if (y + ch < top || y > bottom || appear <= 0) continue;
            card(items.get(i), x, y, cw, ch, appear, top, bottom);
        }
        d.unclip();
        if (items.isEmpty()) {
            String s = tab == FAVORITES && search.isEmpty() ? "Clique no coração de um mod para favoritar" : "Nenhum mod encontrado";
            text(s, "r16", (designW - textWidth(s, "r16")) / 2, top + 90, col(0x8E8E98, 1));
        }
    }

    private void card(Item item, int x, int y, int cw, int ch, float appear, int top, int bottom) {
        float before = open;
        open *= appear;
        Module m = item.module;
        boolean enabled = m != null && m.enabled;
        boolean hovered = !sheetOpen && my >= top && my < bottom && my < designH - 100 && over(x, y, cw, ch);
        float h = ease("hover." + item.id, hovered ? 1 : 0, 14);
        float t = ease("on." + item.id, enabled ? 1 : 0, 12);
        int accent = look().accentColor();
        int base = mix(mix(look().current().panel(), 0x2A2A31, 0.55), 0xFFFFFF, 0.02 + 0.07 * h);

        round(x, y, cw, ch, 16, col(base, 0.94 * look().opacity));
        float glow = m == null ? 0.8f : t;
        if (glow > 0) d.texture("cardglow", x, y, cw, ch, 0, 0, 234, 207, 234, 207, col(mix(item.color, 0xFFFFFF, 0.12), 0.55 * glow));

        round(x + 13, y + 13, 32, 32, 9, col(mix(0x34343C, accent, m == null ? 1 : t), 1));
        icon(item.icon, x + 20, y + 20, 18, col(m == null || enabled ? on(accent) : 0xD4D4DA, 1));
        text(trim(item.name, "r16", cw - 112), "r16", x + 55, y + 16, col(0xFFFFFF, 1));
        round(x + 56, y + 37, 5, 5, 2, col(item.color, 1));
        text(item.group + "  ·  " + String.format("%03d", item.number), "m11", x + 65, y + 36, col(0x9A9AA6, 1));

        if (ch > 150) {
            round(x + 13, y + 55, cw - 26, 96, 12, col(0x08080B, 0.34));
            Previews.draw(this, item.id, x + 13, y + 55, cw - 26, 96, hovered);
        }

        int px = x + 13, py = y + ch - 43, pw = cw - 26;
        if (m == null) {
            round(px, py, pw, 30, 15, col(mix(0x101014, 0xFFFFFF, 0.06 + 0.1 * h), 0.6));
            String s = "ABRIR";
            text(s, "m11", px + (pw - textWidth(s, "m11")) / 2, py + 11, col(0xFFFFFF, 1));
        } else {
            round(px, py, pw, 30, 15, col(mix(0x0C0C10, accent, t), 0.42 + 0.58 * t));
            int knob = px + 2 + Math.round(t * (pw - 30));
            round(knob, py + 2, 26, 26, 13, col(mix(0x3B3B44, 0x0B0B0F, t), 1));
            icon("power", knob + 6, py + 8, 14, col(mix(0xD0D0D6, accent, t), 1));
            if (t > 0.5f) text("ATIVADO", "m11", px + 14, py + 11, col(on(accent), (t - 0.5) * 2));
            else text("DESATIVADO", "m11", px + pw - 14 - textWidth("DESATIVADO", "m11"), py + 11, col(0xC4C4CC, 1 - t * 2));
        }

        int zy = Math.max(y, top), zh = Math.min(y + ch, bottom) - zy;
        if (zh > 0) zone("card:" + item.id, x, zy, cw, zh, button -> {
            if (m == null) item.action.run();
            else if (button == 0) m.enabled = !m.enabled;
            else { openSheet(m); if (button == 2) binding = m; }
        });
        if (m != null && y + 13 >= top && y + 37 < bottom) {
            if (h > 0.01f || m.favorite) icon(m.favorite ? "heart_full" : "heart", x + cw - 31, y + 20, 17,
                col(m.favorite ? accent : 0xC8C8D0, m.favorite ? 1 : h));
            zone("fav:" + item.id, x + cw - 36, y + 13, 27, 27, b -> m.favorite = !m.favorite);
            icon("open", x + cw - 56, y + 21, 15, col(0xC8C8D0, h));
            zone("opt:" + item.id, x + cw - 62, y + 13, 26, 27, b -> openSheet(m));
        }
        open = before;
    }

    // ---------- topo ----------
    private void drawHeader(List<Item> items) {
        int accent = look().accentColor();
        icon("logo", 77, 53, 19, col(accent, 1));
        text("RazeClient", "m13", 101, 57, col(0xFFFFFF, 1));
        int after = 101 + textWidth("RazeClient", "m13") + 14;
        rect(after, 56, 1, 13, col(0xFFFFFF, 0.25));
        text("MOD MENU", "m11", after + 14, 58, col(0xC9C9D2, 1));

        String title = search.isEmpty() ? TABS[tab] : "Busca";
        double since = (System.nanoTime() - tabSince) / 1e9;
        int letters = look().animationSpeed == 0 ? title.length() : (int) Math.min(title.length(), since * 30 * look().animationSpeed + 1);
        text(title.substring(0, letters), "l66", 75, 88, col(0xFFFFFF, 1));

        int active = 0, total = 0;
        for (Item i : items) if (i.module != null) { total++; if (i.module.enabled) active++; }
        round(78, 157, 5, 5, 2, col(accent, 1));
        text(String.format("%03d / %d ativos", active, total), "m11", 89, 156, col(0xD0D0D8, 1));

        String big = String.format("%03d", total);
        text(big, "l130", designW - 76 - textWidth(big, "l130"), 58, col(0xFFFFFF, 0.13));

        int sx = designW - 403;
        round(sx, 48, 280, 35, 17, col(0x0B0B10, 0.42));
        icon("search", sx + 13, 58, 15, col(0xB8B8C2, 1));
        boolean caret = !search.isEmpty() && System.currentTimeMillis() / 500 % 2 == 0;
        text(search.isEmpty() ? "Buscar " + RazeClient.MODULES.all.size() + " mods" : trim(search, "r13", 220) + (caret ? "|" : ""),
            "r13", sx + 36, 61, col(search.isEmpty() ? 0x9A9AA6 : 0xFFFFFF, 1));
        round(sx + 250, 56, 18, 19, 5, col(0xFFFFFF, 0.08));
        text("/", "m11", sx + 257, 61, col(0x9A9AA6, 1));

        int cx = designW - 112;
        float h = ease("close", !sheetOpen && over(cx, 48, 35, 35) ? 1 : 0, 14);
        round(cx, 48, 35, 35, 17, col(mix(0x0B0B10, accent, h), 0.42 + 0.5 * h));
        icon("close", cx + 10, 58, 15, col(0xFFFFFF, 1));
        zone("close", cx, 48, 35, 35, b -> close());
    }

    // ---------- barra de categorias ----------
    private void drawDock() {
        int[] counts = new int[TABS.length];
        for (Module m : RazeClient.MODULES.all) {
            counts[0]++;
            for (int i = 1; i < FAVORITES; i++) if (m.category == CATEGORIES[i]) counts[i]++;
            if (m.favorite) counts[FAVORITES]++;
        }
        int[] widths = new int[TABS.length];
        int total = 0;
        for (int i = 0; i < TABS.length; i++) total += widths[i] = textWidth(TABS[i], "m13") + textWidth("" + counts[i], "m11") + 27;
        String[] tools = { "move", "gauge", "layers", "palette" };
        total += 18 + tools.length * 32;
        int x = (designW - total - 16) / 2, y = designH - 94;
        round(x - 1, y - 1, total + 18, 44, 22, col(0xFFFFFF, 0.09));
        round(x, y, total + 16, 42, 21, col(0x0D0D11, 0.97));

        int tx = x + 8, selected = tx;
        for (int i = 0; i < tab; i++) selected += widths[i];
        if (dockX < 0 || look().animationSpeed == 0) { dockX = selected; dockW = widths[tab]; }
        dockX += (selected - dockX) * Math.min(1, dt * 16);
        dockW += (widths[tab] - dockW) * Math.min(1, dt * 16);
        round(Math.round(dockX), y + 5, Math.round(dockW), 32, 16, col(0xF4F4F6, 1));

        for (int i = 0; i < TABS.length; i++) {
            int index = i, w = widths[i];
            boolean inside = tx + w / 2 >= dockX && tx + w / 2 < dockX + dockW;
            float h = ease("tab." + i, !sheetOpen && over(tx, y, w, 42) ? 1 : 0, 14);
            int color = inside ? 0x121216 : mix(0xC0C0CA, 0xFFFFFF, h);
            text(TABS[i], "m13", tx + 12, y + 17, col(color, 1));
            text("" + counts[i], "m11", tx + 15 + textWidth(TABS[i], "m13"), y + 11, col(inside ? 0x6A6A74 : 0x7C7C86, 1));
            zone("tab:" + i, tx, y, w, 42, b -> selectTab(index));
            tx += w;
        }
        rect(tx + 8, y + 12, 1, 18, col(0xFFFFFF, 0.14));
        tx += 18;
        for (String tool : tools) {
            float h = ease("tool." + tool, !sheetOpen && over(tx, y + 5, 32, 32) ? 1 : 0, 14);
            round(tx, y + 5, 32, 32, 16, col(0xFFFFFF, 0.1 * h));
            icon(tool, tx + 8, y + 13, 16, col(mix(0x9C9CA8, 0xFFFFFF, h), 1));
            zone("tool:" + tool, tx, y + 5, 32, 32, b -> {
                switch (tool) {
                    case "move" -> client.setScreen(new HudEditor());
                    case "gauge" -> client.setScreen(new PerformanceScreen());
                    case "layers" -> client.setScreen(new ProfilesScreen());
                    default -> openSheet(null);
                }
            });
            tx += 32;
        }
    }

    private void selectTab(int index) {
        if (index == tab && search.isEmpty()) return;
        tab = index;
        search = "";
        scroll = scrollTarget = 0;
        tabSince = System.nanoTime();
    }

    // ---------- painel de opções ----------
    private void openSheet(Module m) {
        sheetModule = m;
        sheetAppearance = m == null;
        sheetOpen = true;
        dropdown = null;
        binding = null;
        sheetScroll = 0;
    }
    private void closeSheet() { sheetOpen = false; binding = null; dropdown = null; }

    private int rowY;

    private void drawSheet() {
        int w = 400, x = Math.round(designW - 30 - w * sheetT), y = 30, h = designH - 60;
        if (sheetOpen) zones.clear(); // o painel é modal
        round(30, 30, designW - 60, designH - 60, 22, col(0x000000, 0.5 * sheetT));
        if (sheetOpen) zone("outside", 0, 0, designW, designH, b -> closeSheet());
        float before = open;
        open *= sheetT;
        round(x, y, w, h, 22, col(mix(look().current().background(), 0x1A1A20, 0.75), 0.99));
        zone("sheet", x, y, w, h, b -> { });

        Module m = sheetModule;
        int accent = look().accentColor();
        round(x + 24, y + 24, 40, 40, 11, col(accent, 1));
        icon(sheetAppearance ? "palette" : Previews.icon(m.id), x + 33, y + 33, 22, col(on(accent), 1));
        text(sheetAppearance ? "Aparência" : m.name, "r16", x + 78, y + 30, col(0xFFFFFF, 1));
        text(sheetAppearance ? "VISUAL" : group(m.category), "m11", x + 78, y + 52, col(0x9A9AA6, 1));
        round(x + w - 56, y + 27, 32, 32, 16, col(0xFFFFFF, 0.08));
        icon("close", x + w - 47, y + 36, 14, col(0xFFFFFF, 1));
        if (sheetOpen) zone("sheetclose", x + w - 56, y + 27, 32, 32, b -> closeSheet());

        int line = y + 80;
        for (String s : wrap(sheetAppearance ? "Cores, transparência, desfoque e tamanho do menu." : m.description, w - 48)) {
            text(s, "r13", x + 24, line, col(0xB4B4BE, 1));
            line += 18;
        }

        int top = line + 10, bottom = y + h - 16;
        d.clip(x, top, x + w, bottom);
        rowY = top - (int) sheetScroll;
        int first = zones.size();
        if (sheetAppearance) appearanceRows(x + 24, w - 48);
        else moduleRows(m, x + 24, w - 48);
        maxSheetScroll = Math.max(0, rowY + (int) sheetScroll - bottom);
        sheetScroll = Math.min(sheetScroll, maxSheetScroll);
        d.unclip();
        // o que rolou para fora não recebe clique
        for (int i = zones.size() - 1; i >= first; i--) {
            Zone z = zones.get(i);
            if (!sheetOpen || z.y + z.h / 2 < top || z.y + z.h / 2 > bottom) zones.remove(i);
        }
        open = before;
    }

    private List<String> wrap(String s, int width) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : s.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (textWidth(next, "r13") > width && !line.isEmpty()) { lines.add(line); line = word; }
            else line = next;
        }
        lines.add(line);
        return lines;
    }

    private void moduleRows(Module m, int x, int w) {
        toggle("enabled", "Ativado", m.enabled, x, w, () -> m.enabled = !m.enabled);
        for (Setting s : m.settings) {
            String id = m.id + "." + s.name;
            if (s.type == Setting.Type.BOOL) toggle(id, s.name, s.on(), x, w, () -> s.cycle(1));
            else if (s.type == Setting.Type.NUMBER) slider(id, s.name, s.display(), (s.get() - s.min) / (s.max - s.min), x, w,
                f -> s.set(s.min + f * (s.max - s.min)));
            else dropdown(id, s.name, s.modes, (int) s.get(), x, w, s::set);
        }
        String key = binding == m ? "aperte uma tecla" : m.key < 0 ? "nenhuma" : Draw.keyName(m.key);
        button("key", "Tecla de atalho", key, x, w, () -> binding = m);
        if (binding == m) { text("Delete remove  ·  Esc cancela", "r11", x, rowY, col(0x8A8A94, 1)); rowY += 20; }
        if (m.hasHud) button("move", "Posição na tela", "Mover no HUD", x, w, () -> client.setScreen(new HudEditor()));
    }

    private void appearanceRows(int x, int w) {
        Themes.Look l = look();
        String[] themes = new String[Themes.ALL.length];
        for (int i = 0; i < themes.length; i++) themes[i] = Themes.ALL[i].name();
        int accent = 0;
        for (int i = 0; i < ACCENTS.length; i++) if (ACCENTS[i] == l.accent) accent = i;
        dropdown("theme", "Tema", themes, l.theme, x, w, v -> { l.theme = v; l.accent = -1; });
        dropdown("accent", "Cor de destaque", ACCENT_NAMES, accent, x, w, v -> l.accent = ACCENTS[v]);
        dropdown("style", "Estilo", Themes.STYLES, l.style, x, w, v -> l.style = v);
        dropdown("font", "Fonte", new String[] { "Poppins", "Minecraft" }, l.font, x, w, v -> l.font = v);
        slider("opacity", "Opacidade", Math.round(l.opacity * 100) + "%", (l.opacity - 0.3) / 0.7, x, w, f -> l.opacity = 0.3 + f * 0.7);
        slider("blur", "Desfoque", "" + l.blur, l.blur / 10.0, x, w, f -> l.blur = (int) Math.round(f * 10));
        slider("scale", "Escala do menu", Math.round(l.scale * 100) + "%", (l.scale - 0.6) / 0.9, x, w,
            f -> l.scale = Math.round((0.6 + f * 0.9) * 20) / 20.0);
        slider("spacing", "Espaçamento", "" + l.spacing, (l.spacing - 2) / 14.0, x, w, f -> l.spacing = (int) Math.round(2 + f * 14));
        slider("anim", "Animações", l.animationSpeed == 0 ? "desligadas" : l.animationSpeed + "x", l.animationSpeed / 3.0, x, w,
            f -> l.animationSpeed = (int) Math.round(f * 3));
        toggle("shadows", "Sombra no texto", l.shadows, x, w, () -> l.shadows = !l.shadows);
    }

    private void toggle(String id, String label, boolean value, int x, int w, Runnable flip) {
        float t = ease("switch." + id, value ? 1 : 0, 14);
        round(x, rowY, w, 38, 11, col(0xFFFFFF, over(x, rowY, w, 38) ? 0.085 : 0.045));
        text(label, "r13", x + 14, rowY + 15, col(0xECECF2, 1));
        round(x + w - 52, rowY + 9, 38, 20, 10, col(mix(0x3A3A44, look().accentColor(), t), 1));
        round(x + w - 50 + Math.round(t * 18), rowY + 11, 16, 16, 8, col(0xFFFFFF, 1));
        zone("row:" + id, x, rowY, w, 38, b -> flip.run());
        rowY += 44;
    }

    private void slider(String id, String label, String value, double fraction, int x, int w, DoubleConsumer set) {
        fraction = Math.max(0, Math.min(1, fraction));
        round(x, rowY, w, 50, 11, col(0xFFFFFF, over(x, rowY, w, 50) ? 0.085 : 0.045));
        text(label, "r13", x + 14, rowY + 12, col(0xECECF2, 1));
        text(value, "m13", x + w - 14 - textWidth(value, "m13"), rowY + 12, col(0xFFFFFF, 1));
        int tx = x + 14, tw = w - 28;
        round(tx, rowY + 33, tw, 5, 2, col(0x3A3A44, 1));
        round(tx, rowY + 33, (int) (tw * fraction), 5, 2, col(look().accentColor(), 1));
        round(tx + (int) (tw * fraction) - 6, rowY + 29, 13, 13, 6, col(0xFFFFFF, 1));
        zones.add(new Zone("row:" + id, tx, rowY, tw, 50, null, set));
        rowY += 56;
    }

    private void dropdown(String id, String label, String[] options, int selected, int x, int w, IntConsumer set) {
        button(id, label, options[selected], x, w, () -> dropdown = id.equals(dropdown) ? null : id);
        if (!id.equals(dropdown)) return;
        for (int i = 0; i < options.length; i++) {
            int choice = i;
            round(x + 10, rowY, w - 20, 28, 9, col(0xFFFFFF, i == selected ? 0.12 : over(x + 10, rowY, w - 20, 28) ? 0.08 : 0.025));
            if (i == selected) round(x + 20, rowY + 11, 6, 6, 3, col(look().accentColor(), 1));
            text(options[i], "r13", x + 34, rowY + 10, col(0xE4E4EA, 1));
            zone("opt:" + id + ":" + i, x + 10, rowY, w - 20, 28, b -> { set.accept(choice); dropdown = null; });
            rowY += 31;
        }
        rowY += 6;
    }

    private void button(String id, String label, String value, int x, int w, Runnable action) {
        round(x, rowY, w, 38, 11, col(0xFFFFFF, over(x, rowY, w, 38) ? 0.085 : 0.045));
        text(label, "r13", x + 14, rowY + 15, col(0xECECF2, 1));
        int vw = textWidth(value, "m11") + 24;
        round(x + w - vw - 10, rowY + 7, vw, 24, 12, col(0x000000, 0.35));
        text(value, "m11", x + w - vw + 2, rowY + 15, col(0xFFFFFF, 1));
        zone("row:" + id, x, rowY, w, 38, b -> action.run());
        rowY += 44;
    }

    // ---------- entrada ----------
    @Override
    boolean press(double rawX, double rawY, int button) {
        if (closing) return true;
        double x = rawX / k, y = rawY / k;
        for (int i = zones.size() - 1; i >= 0; i--) {
            Zone z = zones.get(i);
            // a barra de categorias fica por cima dos cartões
            if (x < z.x || x >= z.x + z.w || y < z.y || y >= z.y + z.h) continue;
            if (z.slide != null) { sliding = z; slide(x); }
            else { z.click.accept(button); look().sanitize(); RazeClient.save(); }
            return true;
        }
        return true;
    }
    private void slide(double x) {
        sliding.slide.accept(Math.max(0, Math.min(1, (x - sliding.x) / sliding.w)));
        look().sanitize();
    }
    @Override
    void drag(double x, double y) { if (sliding != null) slide(x / k); }
    @Override
    void release() {
        if (sliding != null) RazeClient.save();
        sliding = null;
    }
    @Override
    void wheel(double amount) {
        if (sheetOpen) sheetScroll = Math.max(0, Math.min(maxSheetScroll, sheetScroll - amount * 44));
        else scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget - amount * 90));
    }
    @Override
    boolean key(int key) {
        if (binding != null) {
            if (key != GLFW.GLFW_KEY_ESCAPE) binding.key = key == GLFW.GLFW_KEY_DELETE ? -1 : key;
            binding = null;
            RazeClient.save();
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (!search.isEmpty()) search = search.substring(0, search.length() - 1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (sheetOpen) closeSheet();
            else if (!search.isEmpty()) search = "";
            else close();
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) { close(); return true; }
        return false;
    }
    @Override
    void typed(String text) {
        if (binding != null || sheetOpen || search.length() >= 20 || (search.isEmpty() && (text.equals("/") || text.equals(" ")))) return;
        search += text;
        scroll = scrollTarget = 0;
    }
    @Override
    public void close() {
        RazeClient.save();
        closing = true; // a tela fecha quando a animação terminar
    }
}
