package dev.raze.client.mc;

import dev.raze.client.RazeClient;
import dev.raze.client.core.Module;
import dev.raze.client.core.Setting;
import dev.raze.client.core.Themes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Esquerdo: ligar ou aumentar. Direito: opções ou diminuir. Meio: definir tecla. Arraste o título. */
public final class ClickGui extends Screen {
    private static final int[] ACCENTS = { -1, 0xE5304A, 0x4D7CFE, 0x3DDC84, 0xFFB020, 0x9D5CFF, 0xFFFFFF };
    private static final int[] px = new int[6], py = new int[6];
    private static boolean placed;

    /** direction: 0 = botão esquerdo, 1 = direito, 2 = meio. */
    private interface Action { void run(int direction); }
    private record Row(int x, int y, int w, int h, Action action, String tooltip) {}

    private final List<Row> rows = new ArrayList<>();
    private final long opened = System.currentTimeMillis();
    private String search = "";
    private Module expanded, binding;
    private int scroll, dragged = -1;
    private double grabX, grabY;

    public ClickGui() { super(Text.literal("RazeClient")); }

    private Themes.Look look() { return RazeClient.CONFIG.look; }
    private int rowHeight() { return look().style == 2 ? 12 : look().style == 1 ? 18 : 15; }
    private int columnWidth() { return look().style == 2 ? 100 : 116; }
    private int argb(int rgb, double alpha) { return ((int) (alpha * 255) << 24) | rgb; }
    private double panelAlpha() { return look().opacity * (look().style == 3 ? 0.6 : 1); }

    private void layout() {
        if (placed) return;
        placed = true;
        for (int i = 0; i < 6; i++) { px[i] = 8 + i % 4 * (columnWidth() + 6); py[i] = 30 + i / 4 * 200; }
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        layout();
        float scale = (float) look().scale;
        int mx = (int) (mouseX / scale), my = (int) (mouseY / scale);
        double fade = Math.min(1, (System.currentTimeMillis() - opened) / 180.0);
        g.fill(0, 0, width, height, argb(0, 0.45 * fade));
        g.getMatrices().pushMatrix();
        g.getMatrices().scale(scale, scale);
        g.getMatrices().translate(0, (float) ((1 - fade) * 12));
        rows.clear();
        text(g, "Buscar: " + search + "_", 8, 10, look().current().text());

        Module.Category[] categories = Module.Category.values();
        for (int i = 0; i < 6; i++) {
            int x = px[i], y = py[i] + scroll, w = columnWidth(), h = rowHeight();
            String title = i < categories.length ? categories[i].name() : "CONFIG";
            g.fill(x, y, x + w, y + h + 2, argb(look().current().background(), 1));
            if (look().style != 4) g.fill(x, y + h, x + w, y + h + 2, argb(look().accentColor(), 1));
            text(g, title, x + 5, y + (h - 8) / 2 + 1, look().current().text());
            y += h + 2;
            if (i < categories.length) {
                for (Module m : RazeClient.MODULES.all) {
                    if (m.category != categories[i] || !m.name.toLowerCase().contains(search.toLowerCase())) continue;
                    y = row(g, x, y, m.name, m.enabled, d -> {
                        if (d == 0) m.enabled = !m.enabled;
                        else if (d == 1) expanded = expanded == m ? null : m;
                        else binding = m;
                    }, m.description);
                    if (expanded != m) continue;
                    for (Setting s : m.settings) y = row(g, x, y, "  " + s.name + ": " + s.display(), false, d -> s.cycle(d == 1 ? -1 : 1), "Esquerdo +, direito -");
                    String key = binding == m ? "..." : m.key < 0 ? "nenhuma" : InputUtil.Type.KEYSYM.createFromCode(m.key).getLocalizedText().getString();
                    y = row(g, x, y, "  Tecla: " + key, false, d -> binding = m, "Clique e aperte uma tecla. Delete remove.");
                }
            } else {
                Themes.Look l = look();
                y = row(g, x, y, "Tema: " + l.current().name(), false, d -> { l.theme = Math.floorMod(l.theme + (d == 1 ? -1 : 1), Themes.ALL.length); l.accent = -1; }, "Cores da interface e do HUD");
                y = row(g, x, y, "Estilo: " + Themes.STYLES[l.style], false, d -> l.style = Math.floorMod(l.style + (d == 1 ? -1 : 1), Themes.STYLES.length), "Formato da ClickGUI");
                y = row(g, x, y, "Destaque", true, d -> {
                    int at = 0;
                    for (int a = 0; a < ACCENTS.length; a++) if (ACCENTS[a] == l.accent) at = a;
                    l.accent = ACCENTS[Math.floorMod(at + (d == 1 ? -1 : 1), ACCENTS.length)];
                }, "Cor de destaque");
                y = row(g, x, y, "Opacidade: " + Math.round(l.opacity * 100) + "%", false, d -> { l.opacity += d == 1 ? -0.1 : 0.1; l.sanitize(); }, "Transparência dos painéis");
                y = row(g, x, y, "Escala: " + Math.round(l.scale * 100) + "%", false, d -> { l.scale += d == 1 ? -0.1 : 0.1; l.sanitize(); }, "Tamanho da ClickGUI");
                y = row(g, x, y, "Sombras: " + (l.shadows ? "Sim" : "Não"), false, d -> l.shadows = !l.shadows, "Sombra nos textos");
                y = row(g, x, y, "HUD Editor", false, d -> client.setScreen(new HudEditor()), "Mover e redimensionar o HUD");
                y = row(g, x, y, "Performance Center", false, d -> client.setScreen(new PerformanceScreen()), "FPS, frame time e presets");
                row(g, x, y, "Perfis: " + RazeClient.CONFIG.profile(), false, d -> client.setScreen(new ProfilesScreen()), "Perfis e temas");
            }
        }
        for (Row r : rows) {
            if (r.tooltip != null && mx >= r.x && mx < r.x + r.w && my >= r.y && my < r.y + r.h) {
                int w = textRenderer.getWidth(r.tooltip) + 8;
                g.getMatrices().pushMatrix();
                g.createNewRootLayer();
                g.fill(mx + 8, my + 8, mx + 8 + w, my + 22, argb(look().current().background(), 1));
                text(g, r.tooltip, mx + 12, my + 11, look().current().text());
                g.getMatrices().popMatrix();
                break;
            }
        }
        g.getMatrices().popMatrix();
    }

    private void text(DrawContext g, String s, int x, int y, int rgb) { g.drawText(textRenderer, s, x, y, 0xFF000000 | rgb, look().shadows); }

    private int row(DrawContext g, int x, int y, String label, boolean active, Action action, String tooltip) {
        int w = columnWidth(), h = rowHeight();
        g.fill(x, y, x + w, y + h, argb(look().current().panel(), panelAlpha()));
        if (active) g.fill(x, y, x + (look().style == 4 ? 2 : w), y + h, argb(look().accentColor(), 0.75));
        text(g, textRenderer.trimToWidth(label, w - 8), x + 5, y + (h - 8) / 2 + 1, look().current().text());
        rows.add(new Row(x, y, w, h, action, tooltip));
        return y + h;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mouseX = click.x(), mouseY = click.y();
        int button = click.button();
        double x = mouseX / look().scale, y = mouseY / look().scale;
        for (int i = 0; i < 6; i++) {
            if (x >= px[i] && x < px[i] + columnWidth() && y >= py[i] + scroll && y < py[i] + scroll + rowHeight() + 2) {
                dragged = i; grabX = x - px[i]; grabY = y - py[i];
                return true;
            }
        }
        for (Row r : List.copyOf(rows)) {
            if (x >= r.x && x < r.x + r.w && y >= r.y && y < r.y + r.h) {
                r.action.run(button);
                RazeClient.save();
                return true;
            }
        }
        return false;
    }
    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        double mouseX = click.x(), mouseY = click.y();
        if (dragged < 0) return false;
        px[dragged] = (int) (mouseX / look().scale - grabX);
        py[dragged] = (int) (mouseY / look().scale - grabY);
        return true;
    }
    @Override
    public boolean mouseReleased(Click click) { dragged = -1; return true; }
    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        scroll = Math.min(0, Math.max(-600, scroll + (int) (vertical * 20)));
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
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) { close(); return true; }
        return super.keyPressed(input);
    }
    @Override
    public boolean charTyped(CharInput input) {
        String c = input.asString();
        if (binding == null && search.length() < 20 && input.isValidChar()) search += c;
        return true;
    }
    @Override
    public void close() { RazeClient.save(); super.close(); }
    @Override
    public boolean shouldPause() { return false; }
}
