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
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.gui.Click;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.util.Identifier;

/** Colunas compactas. Esquerdo: ligar/ajustar. Direito: opções. Meio: tecla. Arraste o título. */
public final class ClickGui extends Screen {
    private static final String[] TITLES = { "Combat", "HUD", "Utility", "Visuals", "Performance", "Config" };
    private static final Module.Category[] CATEGORIES = { Module.Category.COMBAT, Module.Category.HUD,
        Module.Category.UTILITY, Module.Category.VISUALS, Module.Category.PERFORMANCE, null };
    private static final int[] ACCENTS = { -1, 0xE5304A, 0x4D7CFE, 0x3DDC84, 0xFFB020, 0x9D5CFF, 0xFFFFFF };
    private static final String[] ACCENT_NAMES = { "Do tema", "Vermelho", "Azul", "Verde", "Laranja", "Roxo", "Branco" };
    // posição relativa ao lugar padrão de cada coluna
    private static final int[] offsetX = new int[6], offsetY = new int[6];

    private record Row(int column, int x, int y, int w, int h, IntConsumer click, DoubleConsumer slide, String tooltip) {}

    private final List<Row> rows = new ArrayList<>();
    private final Map<String, Float> hover = new HashMap<>();
    private final int[] scroll = new int[6], contentHeight = new int[6];
    private String search = "", dropdown;
    private Module expanded, binding;
    private Row sliding;
    private int dragged = -1, column, mouseX, mouseY, cursorY, top;
    private double grabX, grabY;
    private float scale = 1, open, hoverStep;
    private boolean closing;
    private long lastFrame = System.nanoTime();

    public ClickGui() { super(Text.literal("RazeClient")); }

    private Themes.Look look() { return RazeClient.CONFIG.look; }
    private int rowHeight() { return look().style == 2 ? 11 : look().style == 1 ? 15 : 13; }
    private int columnWidth() { return look().style == 2 ? 90 : 100; }
    private int headerHeight() { return rowHeight() + 4; }
    private int argb(int rgb, double alpha) { return ((int) (Math.max(0, Math.min(1, alpha * open)) * 255) << 24) | rgb; }
    private double panelAlpha() { return look().opacity * (look().style == 3 ? 0.6 : 0.92); }
    private int columnX(int i) {
        int total = 6 * columnWidth() + 5 * look().spacing;
        return Math.max(2, (int) ((width / scale - total) / 2)) + i * (columnWidth() + look().spacing) + offsetX[i];
    }
    private int columnY(int i) { return 26 + offsetY[i]; }

    private void text(DrawContext g, String s, int x, int y, int rgb) {
        Text value = Text.literal(s);
        if (look().font == 1) value = value.copy().setStyle(value.getStyle().withFont(new StyleSpriteSource.Font(Identifier.of("minecraft", "uniform"))));
        // o Minecraft trata alfa muito baixo como opaco
        if (open > 0.05f) g.drawText(textRenderer, value, x, y, argb(rgb, 1), look().shadows);
    }

    @Override
    public void render(DrawContext g, int rawX, int rawY, float delta) {
        long now = System.nanoTime();
        double seconds = Math.min(0.1, (now - lastFrame) / 1e9);
        lastFrame = now;
        int speed = look().animationSpeed;
        open = speed == 0 ? (closing ? 0 : 1) : (float) Math.max(0, Math.min(1, open + (closing ? -1 : 1) * seconds * 8 * speed));
        if (closing && open <= 0) { super.close(); return; }
        hoverStep = speed == 0 ? 1 : (float) (seconds * 10 * speed);

        // o desfoque é aplicado em renderBackground
        g.fill(0, 0, width, height, argb(0, 0.55));

        double factor = client.getWindow().getScaleFactor();
        double wanted = 2.0 * look().scale / factor;
        double needed = 6 * columnWidth() + 5 * look().spacing + 8;
        scale = (float) Math.min(wanted, width / needed);
        mouseX = (int) (rawX / scale);
        mouseY = (int) (rawY / scale);

        g.getMatrices().pushMatrix();
        g.getMatrices().scale(scale, scale);
        g.getMatrices().translate(0, (1 - open) * 6);
        rows.clear();
        String hint = search.isEmpty() ? "Digite para buscar" : search + "_";
        text(g, "RazeClient", columnX(0) - offsetX[0], 10, look().accentColor());
        text(g, hint, columnX(0) - offsetX[0] + textRenderer.getWidth("RazeClient") + 10, 10, 0x8A8A96);
        for (column = 0; column < 6; column++) drawColumn(g);
        drawTooltip(g);
        g.getMatrices().popMatrix();
    }

    private void drawColumn(DrawContext g) {
        int x = columnX(column), y = columnY(column), w = columnWidth(), header = headerHeight();
        g.fill(x, y, x + w, y + header, argb(look().current().background(), Math.min(1, panelAlpha() + 0.06)));
        text(g, TITLES[column], x + (w - textRenderer.getWidth(TITLES[column])) / 2, y + (header - 8) / 2, 0xFFFFFF);
        g.fill(x, y + header - 1, x + w, y + header, argb(look().accentColor(), 1));

        int available = (int) (height / scale) - (y + header) - 4;
        scroll[column] = Math.max(0, Math.min(scroll[column], contentHeight[column] - available));
        top = y + header;
        cursorY = top - scroll[column];
        if (CATEGORIES[column] == null) configRows(g, x);
        else moduleRows(g, x, CATEGORIES[column]);
        contentHeight[column] = cursorY + scroll[column] - top;
    }

    private void moduleRows(DrawContext g, int x, Module.Category category) {
        for (Module m : RazeClient.MODULES.all) {
            if (m.category != category || !m.name.toLowerCase().contains(search.toLowerCase())) continue;
            row(g, x, m.id, m.name, m.enabled, 0, button -> {
                if (button == 0) m.enabled = !m.enabled;
                else if (button == 1) { expanded = expanded == m ? null : m; dropdown = null; }
                else binding = m;
            }, m.description);
            if (expanded != m) continue;
            for (Setting s : m.settings) {
                String id = m.id + "." + s.name;
                if (s.type == Setting.Type.BOOL) toggle(g, x, id, s.name, s.on(), () -> s.cycle(1));
                else if (s.type == Setting.Type.NUMBER) slider(g, x, id, s.name, s.display(), (s.get() - s.min) / (s.max - s.min),
                    f -> s.set(s.min + f * (s.max - s.min)));
                else dropdown(g, x, id, s.name, s.modes, (int) s.get(), s::set);
            }
            String key = binding == m ? "..." : m.key < 0 ? "-" : InputUtil.Type.KEYSYM.createFromCode(m.key).getLocalizedText().getString();
            row(g, x, m.id + ".key", "Tecla: " + key, false, 1, b -> binding = m, "Clique e aperte uma tecla. Delete remove.");
        }
    }

    private void configRows(DrawContext g, int x) {
        Themes.Look l = look();
        String[] themes = new String[Themes.ALL.length];
        for (int i = 0; i < themes.length; i++) themes[i] = Themes.ALL[i].name().replace("Raze ", "");
        int accent = 0;
        for (int i = 0; i < ACCENTS.length; i++) if (ACCENTS[i] == l.accent) accent = i;
        dropdown(g, x, "theme", "Tema", themes, l.theme, v -> { l.theme = v; l.accent = -1; });
        dropdown(g, x, "accent", "Cor", ACCENT_NAMES, accent, v -> l.accent = ACCENTS[v]);
        dropdown(g, x, "style", "Estilo", Themes.STYLES, l.style, v -> l.style = v);
        dropdown(g, x, "font", "Fonte", new String[] { "Padrão", "Uniforme" }, l.font, v -> l.font = v);
        slider(g, x, "opacity", "Opacidade", Math.round(l.opacity * 100) + "%", (l.opacity - 0.3) / 0.7, f -> l.opacity = 0.3 + f * 0.7);
        slider(g, x, "blur", "Blur", "" + l.blur, l.blur / 10.0, f -> l.blur = (int) Math.round(f * 10));
        slider(g, x, "scale", "Escala", Math.round(l.scale * 100) + "%", (l.scale - 0.6) / 0.9, f -> l.scale = Math.round((0.6 + f * 0.9) * 20) / 20.0);
        slider(g, x, "spacing", "Espaço", "" + l.spacing, (l.spacing - 2) / 14.0, f -> l.spacing = (int) Math.round(2 + f * 14));
        slider(g, x, "anim", "Animação", l.animationSpeed == 0 ? "off" : l.animationSpeed + "x", l.animationSpeed / 3.0,
            f -> l.animationSpeed = (int) Math.round(f * 3));
        toggle(g, x, "shadows", "Sombras", l.shadows, () -> l.shadows = !l.shadows);
        row(g, x, "hud", "HUD Editor", false, 0, b -> client.setScreen(new HudEditor()), "Mover e redimensionar o HUD");
        row(g, x, "perf", "Perf. Center", false, 0, b -> client.setScreen(new PerformanceScreen()), "FPS, frame time e presets");
        row(g, x, "profiles", "Perfis", false, 0, b -> client.setScreen(new ProfilesScreen()), "Perfil atual: " + RazeClient.CONFIG.profile());
    }

    /** Fundo de uma linha, com hover suave e seleção na cor de destaque. Devolve false se rolou para fora. */
    private boolean base(DrawContext g, int x, String id, boolean active, int h) {
        int w = columnWidth(), y = cursorY;
        cursorY += h;
        if (y < top) return false;
        boolean over = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        float value = hover.getOrDefault(id, 0f);
        value = Math.max(0, Math.min(1, value + (over ? hoverStep : -hoverStep)));
        hover.put(id, value);
        g.fill(x, y, x + w, y + h, argb(look().current().panel(), panelAlpha()));
        if (active) g.fill(x, y, x + w, y + h, argb(look().accentColor(), 0.85));
        if (value > 0) g.fill(x, y, x + w, y + h, argb(0xFFFFFF, 0.07 * value));
        return true;
    }

    private void row(DrawContext g, int x, String id, String label, boolean active, int indent, IntConsumer click, String tooltip) {
        int y = cursorY, h = rowHeight();
        if (!base(g, x, id, active, h)) return;
        int color = active ? 0xFFFFFF : indent > 0 ? 0xA8A8B2 : look().current().text();
        text(g, textRenderer.trimToWidth(label, columnWidth() - 8 - indent * 4), x + 5 + indent * 4, y + (h - 8) / 2, color);
        rows.add(new Row(column, x, y, columnWidth(), h, click, null, tooltip));
    }

    private void toggle(DrawContext g, int x, String id, String label, boolean on, Runnable flip) {
        int y = cursorY, h = rowHeight(), w = columnWidth();
        row(g, x, id, label, false, 1, b -> flip.run(), null);
        if (y < top) return;
        g.fill(x + w - 16, y + h / 2 - 3, x + w - 4, y + h / 2 + 3, argb(on ? look().accentColor() : 0x3A3A44, 1));
        int knob = on ? x + w - 10 : x + w - 16;
        g.fill(knob, y + h / 2 - 3, knob + 6, y + h / 2 + 3, argb(0xFFFFFF, 1));
    }

    private void slider(DrawContext g, int x, String id, String label, String value, double fraction, DoubleConsumer set) {
        int y = cursorY, h = rowHeight() + 3, w = columnWidth();
        if (!base(g, x, id, false, h)) return;
        text(g, label, x + 9, y + 2, 0xA8A8B2);
        text(g, value, x + w - 5 - textRenderer.getWidth(value), y + 2, 0xFFFFFF);
        g.fill(x + 9, y + h - 4, x + w - 5, y + h - 2, argb(0x3A3A44, 1));
        g.fill(x + 9, y + h - 4, x + 9 + (int) ((w - 14) * Math.max(0, Math.min(1, fraction))), y + h - 2, argb(look().accentColor(), 1));
        rows.add(new Row(column, x, y, w, h, null, set, null));
    }

    private void dropdown(DrawContext g, int x, String id, String label, String[] options, int selected, IntConsumer set) {
        row(g, x, id, label + ": " + options[selected], false, 1, b -> dropdown = id.equals(dropdown) ? null : id, "Clique para escolher");
        if (!id.equals(dropdown)) return;
        for (int i = 0; i < options.length; i++) {
            int choice = i;
            row(g, x, id + "#" + i, options[i], false, 2, b -> { set.accept(choice); dropdown = null; }, null);
            if (i == selected && cursorY - rowHeight() >= top) g.fill(x, cursorY - rowHeight(), x + 2, cursorY, argb(look().accentColor(), 1));
        }
    }

    private void drawTooltip(DrawContext g) {
        for (Row r : rows) {
            if (r.tooltip == null || mouseX < r.x || mouseX >= r.x + r.w || mouseY < r.y || mouseY >= r.y + r.h) continue;
            int w = textRenderer.getWidth(r.tooltip) + 8;
            int x = (int) Math.min(mouseX + 8, width / scale - w - 2), y = mouseY + 10;
            g.createNewRootLayer();
            g.fill(x, y, x + w, y + 13, argb(0x08080C, 0.95));
            g.fill(x, y, x + 1, y + 13, argb(look().accentColor(), 1));
            text(g, r.tooltip, x + 5, y + 3, 0xD8D8DE);
            
            return;
        }
    }

    private void slide(Row r, double x) { r.slide.accept(Math.max(0, Math.min(1, (x - r.x - 9) / (r.w - 14.0)))); look().sanitize(); }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double rawX = click.x(), rawY = click.y();
        int button = click.button();
        if (closing) return true;
        double x = rawX / scale, y = rawY / scale;
        for (int i = 0; i < 6; i++) {
            if (x >= columnX(i) && x < columnX(i) + columnWidth() && y >= columnY(i) && y < columnY(i) + headerHeight()) {
                dragged = i; grabX = x - offsetX[i]; grabY = y - offsetY[i];
                return true;
            }
        }
        for (Row r : List.copyOf(rows)) {
            if (x >= r.x && x < r.x + r.w && y >= r.y && y < r.y + r.h) {
                if (r.slide != null) { sliding = r; slide(r, x); }
                else { r.click.accept(button); look().sanitize(); RazeClient.save(); }
                return true;
            }
        }
        return false;
    }
    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        double rawX = click.x(), rawY = click.y();
        double x = rawX / scale, y = rawY / scale;
        if (sliding != null) slide(sliding, x);
        else if (dragged >= 0) { offsetX[dragged] = (int) (x - grabX); offsetY[dragged] = Math.max(-24, (int) (y - grabY)); }
        else return false;
        return true;
    }
    @Override
    public boolean mouseReleased(Click click) {
        if (sliding != null) RazeClient.save();
        sliding = null;
        dragged = -1;
        return true;
    }
    @Override
    public boolean mouseScrolled(double rawX, double rawY, double horizontal, double vertical) {
        double x = rawX / scale;
        for (int i = 0; i < 6; i++) if (x >= columnX(i) && x < columnX(i) + columnWidth()) scroll[i] -= (int) (vertical * rowHeight() * 2);
        return true;
    }
    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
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
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT || key == GLFW.GLFW_KEY_ESCAPE) { close(); return true; }
        return super.keyPressed(input);
    }
    @Override
    public boolean charTyped(CharInput input) {
        if (binding == null && search.length() < 20 && input.isValidChar()) search += input.asString();
        return true;
    }
    @Override
    public void close() {
        RazeClient.save();
        closing = true; // a tela fecha quando o fade terminar
    }
    @Override
    public boolean shouldPause() { return false; }
    @Override
    public void renderBackground(DrawContext g, int x, int y, float delta) {
        if (RazeClient.CONFIG.look.blur > 0) applyBlur(g);
    }
}
