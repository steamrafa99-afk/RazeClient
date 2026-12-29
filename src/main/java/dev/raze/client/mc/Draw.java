package dev.raze.client.mc;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Desenho do menu nas diferenças desta versão do Minecraft. Coordenadas em "pixels de projeto". */
final class Draw {
    final DrawContext g;

    Draw(DrawContext g, float k) { this.g = g; }

    void rect(int x1, int y1, int x2, int y2, int argb) { g.fill(x1, y1, x2, y2, argb); }
    void gradient(int x1, int y1, int x2, int y2, int top, int bottom) { g.fillGradient(x1, y1, x2, y2, top, bottom); }
    void texture(String name, int x, int y, int w, int h, int u, int v, int rw, int rh, int tw, int th, int argb) {
        g.drawTexture(RenderPipelines.GUI_TEXTURED, Identifier.of("razeclient", "textures/gui/" + name + ".png"),
            x, y, u, v, w, h, rw, rh, tw, th, argb);
    }
    void push() { g.getMatrices().pushMatrix(); }
    void pop() { g.getMatrices().popMatrix(); }
    void translate(float x, float y) { g.getMatrices().translate(x, y); }
    void scale(float s) { g.getMatrices().scale(s, s); }
    /** Tudo desenhado depois fica por cima. */
    void layer() { g.createNewRootLayer(); }
    void endLayer() { }
    void clip(int x1, int y1, int x2, int y2) { g.enableScissor(x1, y1, x2, y2); }
    void unclip() { g.disableScissor(); }

    private static Text styled(String s, String font) {
        return font == null ? Text.literal(s) : Text.literal(s).setStyle(Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("razeclient", font))));
    }
    int width(String s, String font) { return MinecraftClient.getInstance().textRenderer.getWidth(styled(s, font)); }
    void text(String s, String font, int x, int y, int argb, boolean shadow) {
        g.drawText(MinecraftClient.getInstance().textRenderer, styled(s, font), x, y, argb, shadow);
    }
    static String keyName(int key) { return InputUtil.Type.KEYSYM.createFromCode(key).getLocalizedText().getString(); }
}
