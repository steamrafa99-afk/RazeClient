package dev.raze.client.mc;

import dev.raze.client.RazeClient;
import dev.raze.client.core.Module;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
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
                g.drawBorder((int) m.x - 1, (int) m.y - 1, (int) (s[0] * m.scale) + 2, (int) (s[1] * m.scale) + 2,
                    0xFF000000 | RazeClient.CONFIG.look.accentColor());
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
    public boolean mouseClicked(double x, double y, int button) {
        Module m = at(x, y);
        if (m == null) return false;
        if (button == 1) m.enabled = false;
        else { dragging = m; grabX = x - m.x; grabY = y - m.y; }
        return true;
    }
    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (dragging == null) return false;
        double step = grid ? 4 : 1;
        dragging.x = Math.max(0, Math.min(width - 10, Math.round((x - grabX) / step) * step));
        dragging.y = Math.max(0, Math.min(height - 10, Math.round((y - grabY) / step) * step));
        return true;
    }
    @Override
    public boolean mouseReleased(double x, double y, int button) { dragging = null; return true; }
    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        Module m = at(x, y);
        if (m != null) m.scale = Math.max(0.5, Math.min(3, m.scale + Math.signum(vertical) * 0.1));
        return true;
    }
    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_R) RazeClient.MODULES.all.forEach(Module::resetPosition);
        else if (key == GLFW.GLFW_KEY_G) grid = !grid;
        else return super.keyPressed(key, scan, mods);
        return true;
    }
    @Override
    public void close() { RazeClient.save(); client.setScreen(new ClickGui()); }
    @Override
    public boolean shouldPause() { return false; }
}
