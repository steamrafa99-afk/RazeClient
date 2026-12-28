package dev.raze.client.mixin;

import dev.raze.client.RazeClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public class HeldItemRendererMixin {
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void raze$before(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swing,
            ItemStack item, float equip, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        matrices.push();
        boolean main = hand == Hand.MAIN_HAND;
        if (!RazeClient.on("viewmodel") || RazeClient.value("viewmodel", main ? "Mao principal" : "Mao secundaria") == 0) return;
        float side = main ? 1 : -1;
        matrices.translate(RazeClient.value("viewmodel", "X") * side, RazeClient.value("viewmodel", "Y"), RazeClient.value("viewmodel", "Z"));
        float s = (float) RazeClient.value("viewmodel", "Escala");
        // escala em torno da posição aproximada da mão
        matrices.translate(0.56 * side, -0.52, -0.72);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) RazeClient.value("viewmodel", "Rotacao") * side));
        matrices.scale(s, s, s);
        matrices.translate(-0.56 * side, 0.52, 0.72);
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void raze$after(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swing,
            ItemStack item, float equip, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        matrices.pop();
    }
}
