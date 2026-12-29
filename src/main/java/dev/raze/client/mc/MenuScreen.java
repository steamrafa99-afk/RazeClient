package dev.raze.client.mc;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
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
    public void render(DrawContext g, int mouseX, int mouseY, float delta) { draw(g, mouseX, mouseY); }
    @Override
    public boolean mouseClicked(Click click, boolean doubled) { return press(click.x(), click.y(), click.button()); }
    @Override
    public boolean mouseDragged(Click click, double dx, double dy) { drag(click.x(), click.y()); return true; }
    @Override
    public boolean mouseReleased(Click click) { release(); return true; }
    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) { wheel(vertical); return true; }
    @Override
    public boolean keyPressed(KeyInput input) { return key(input.key()) || super.keyPressed(input); }
    @Override
    public boolean charTyped(CharInput input) { if (input.isValidChar()) typed(input.asString()); return true; }
    final void closeNow() { super.close(); }
    @Override
    public boolean shouldPause() { return false; }
}
