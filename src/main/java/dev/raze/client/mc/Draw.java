package dev.raze.client.mc;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Desenho do menu nas diferenças desta versão do Minecraft. Coordenadas em "pixels de projeto". */
final class Draw {
    final DrawContext g;
    private final float k; // projeto -> GUI (o recorte desta versão não segue a matriz)

    Draw(DrawContext g, float k) { this.g = g; this.k = k; }

    void rect(int x1, int y1, int x2, int y2, int argb) { g.fill(x1, y1, x2, y2, argb); }
    void gradient(int x1, int y1, int x2, int y2, int top, int bottom) { g.fillGradient(x1, y1, x2, y2, top, bottom); }
    void texture(String name, int x, int y, int w, int h, int u, int v, int rw, int rh, int tw, int th, int argb) {
        RenderSystem.enableBlend();
        g.setShaderColor((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) / 255f);
        g.drawTexture(Identifier.of("razeclient", "textures/gui/" + name + ".png"), x, y, w, h, u, v, rw, rh, tw, th);
        g.setShaderColor(1, 1, 1, 1);
    }
    void push() { g.getMatrices().push(); }
    void pop() { g.getMatrices().pop(); }
    void translate(float x, float y) { g.getMatrices().translate(x, y, 0); }
    void scale(float s) { g.getMatrices().scale(s, s, 1); }
    /** Tudo desenhado depois fica por cima. */
    void layer() { g.getMatrices().push(); g.getMatrices().translate(0, 0, 200); }
    void endLayer() { g.getMatrices().pop(); }
    void clip(int x1, int y1, int x2, int y2) { g.enableScissor((int) (x1 * k), (int) (y1 * k), (int) Math.ceil(x2 * k), (int) Math.ceil(y2 * k)); }
    void unclip() { g.disableScissor(); }

    private static Text styled(String s, String font) {
        return font == null ? Text.literal(s) : Text.literal(s).setStyle(Style.EMPTY.withFont(Identifier.of("razeclient", font)));
    }
    int width(String s, String font) { return MinecraftClient.getInstance().textRenderer.getWidth(styled(s, font)); }
    void text(String s, String font, int x, int y, int argb, boolean shadow) {
        g.drawText(MinecraftClient.getInstance().textRenderer, styled(s, font), x, y, argb, shadow);
    }
    static String keyName(int key) { return InputUtil.fromKeyCode(key, 0).getLocalizedText().getString(); }
}
