package dev.raze.client.mixin;

import dev.raze.client.RazeClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameOverlayRenderer.class)
public class InGameOverlayRendererMixin {
    @Inject(method = "renderFireOverlay", at = @At("HEAD"))
    private static void raze$before(MatrixStack matrices, VertexConsumerProvider vertices, Sprite sprite, CallbackInfo ci) {
        matrices.push();
        if (RazeClient.on("lowfire")) matrices.translate(0, -RazeClient.value("lowfire", "Altura"), 0);
    }

    @Inject(method = "renderFireOverlay", at = @At("RETURN"))
    private static void raze$after(MatrixStack matrices, VertexConsumerProvider vertices, Sprite sprite, CallbackInfo ci) {
        matrices.pop();
    }
}
