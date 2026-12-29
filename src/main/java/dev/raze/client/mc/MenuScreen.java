package dev.raze.client.mc;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Adapta a entrada desta versão para métodos simples usados pela ClickGui. */
abstract class MenuScreen extends Screen {
    MenuScreen() { super(Text.literal("RazeClient")); }

    abstract void draw(DrawContext g, int mouseX, int mouseY);
    abstract boolean press(double x, double y, int button);
    abstract void drag(double x, double y);
    abstract void release();
    abstract void wheel(double amount);
    abstract boolean key(int key);
    abstract void typed(String text);

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        renderBackground(g, mouseX, mouseY, delta); // escurece e desfoca o mundo
        draw(g, mouseX, mouseY);
    }
    @Override
    public boolean mouseClicked(double x, double y, int button) { return press(x, y, button); }
    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) { drag(x, y); return true; }
    @Override
    public boolean mouseReleased(double x, double y, int button) { release(); return true; }
    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) { wheel(vertical); return true; }
    @Override
    public boolean keyPressed(int key, int scan, int mods) { return key(key) || super.keyPressed(key, scan, mods); }
    @Override
    public boolean charTyped(char c, int mods) { if (c >= ' ') typed(String.valueOf(c)); return true; }
    final void closeNow() { super.close(); }
    @Override
    public boolean shouldPause() { return false; }
}
