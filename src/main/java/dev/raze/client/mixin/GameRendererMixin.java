package dev.raze.client.mixin;

import dev.raze.client.RazeClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.InputUtil;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void raze$zoom(Camera camera, float tickDelta, boolean changingFov, CallbackInfoReturnable<Double> cir) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (changingFov && mc.currentScreen == null && RazeClient.on("zoom")
                && InputUtil.isKeyPressed(mc.getWindow().getHandle(), GLFW.GLFW_KEY_C)) {
            cir.setReturnValue(cir.getReturnValue() / RazeClient.value("zoom", "Fator"));
        }
    }

    @Inject(method = "getBasicProjectionMatrix", at = @At("RETURN"), cancellable = true)
    private void raze$rescale(double fov, CallbackInfoReturnable<Matrix4f> cir) {
        if (!RazeClient.on("rescale")) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        double target = switch ((int) RazeClient.value("rescale", "Proporcao")) {
            case 0 -> 4.0 / 3;
            case 1 -> 5.0 / 4;
            case 2 -> 16.0 / 9;
            case 3 -> 16.0 / 10;
            default -> RazeClient.value("rescale", "Custom");
        };
        double actual = (double) mc.getWindow().getFramebufferWidth() / Math.max(1, mc.getWindow().getFramebufferHeight());
        Matrix4f m = new Matrix4f(cir.getReturnValue());
        m.m00((float) (m.m00() * actual / target));
        cir.setReturnValue(m);
    }
}
