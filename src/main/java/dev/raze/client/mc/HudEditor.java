package dev.raze.client.mc;

import dev.raze.client.RazeClient;
import dev.raze.client.core.Module;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Arrastar move, scroll redimensiona, botão direito oculta, R restaura, G liga a grade. */
public final class HudEditor extends Screen {
    private final Map<Module, int[]> sizes = new HashMap<>();
    private Module dragging;
    private double grabX, grabY;
    private boolean grid = true;

    HudEditor() { super(Text.literal("Raze HUD Editor")); }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x80000000);
        if (client.player != null) {
            for (Module m : RazeClient.MODULES.all) {
                if (!m.hasHud || !m.enabled) continue;
                int[] s = Hud.draw(g, client, m, true);
                sizes.put(m, s);
                int x1 = (int) m.x - 1, y1 = (int) m.y - 1, x2 = (int) (m.x + s[0] * m.scale) + 1, y2 = (int) (m.y + s[1] * m.scale) + 1;
                int color = 0xFF000000 | RazeClient.CONFIG.look.accentColor();
                g.fill(x1, y1, x2, y1 + 1, color);
                g.fill(x1, y2 - 1, x2, y2, color);
                g.fill(x1, y1, x1 + 1, y2, color);
                g.fill(x2 - 1, y1, x2, y2, color);
            }
        }
        g.drawCenteredTextWithShadow(textRenderer, "Arraste | scroll: tamanho | botão direito: ocultar | R: restaurar | G: grade " + (grid ? "ligada" : "desligada"),
            width / 2, height - 14, 0xFFFFFFFF);
    }

    private Module at(double x, double y) {
        for (var e : sizes.entrySet()) {
            Module m = e.getKey();
            if (m.enabled && x >= m.x && y >= m.y && x < m.x + e.getValue()[0] * m.scale && y < m.y + e.getValue()[1] * m.scale) return m;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double x = click.x(), y = click.y();
        int button = click.button();
        Module m = at(x, y);
        if (m == null) return false;
        if (button == 1) m.enabled = false;
        else { dragging = m; grabX = x - m.x; grabY = y - m.y; }
        return true;
    }
    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        double x = click.x(), y = click.y();
        if (dragging == null) return false;
        double step = grid ? 4 : 1;
        dragging.x = Math.max(0, Math.min(width - 10, Math.round((x - grabX) / step) * step));
        dragging.y = Math.max(0, Math.min(height - 10, Math.round((y - grabY) / step) * step));
        return true;
    }
    @Override
    public boolean mouseReleased(Click click) { dragging = null; return true; }
    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        Module m = at(x, y);
        if (m != null) m.scale = Math.max(0.5, Math.min(3, m.scale + Math.signum(vertical) * 0.1));
        return true;
    }
    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (key == GLFW.GLFW_KEY_R) RazeClient.MODULES.all.forEach(Module::resetPosition);
        else if (key == GLFW.GLFW_KEY_G) grid = !grid;
        else return super.keyPressed(input);
        return true;
    }
    @Override
    public void close() { RazeClient.save(); client.setScreen(new ClickGui()); }
    @Override
    public void renderBackground(DrawContext g, int mouseX, int mouseY, float delta) { }
    @Override
    public boolean shouldPause() { return false; }
}
