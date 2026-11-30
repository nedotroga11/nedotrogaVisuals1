package ru.nedotroga.nv.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.nedotroga.nv.Config;
import ru.nedotroga.nv.Screens;

/** Приближение и соотношение сторон. */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void nv$noHurtCam(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
        if (Config.I.noHurtCam) ci.cancel();
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void nv$zoom(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        if (changingFov) cir.setReturnValue(cir.getReturnValue() / Screens.zoom());
    }

    @Inject(method = "getBasicProjectionMatrix", at = @At("RETURN"), cancellable = true)
    private void nv$aspect(float fov, CallbackInfoReturnable<Matrix4f> cir) {
        var window = MinecraftClient.getInstance().getWindow();
        float stretch = Screens.stretch(window.getFramebufferWidth(), window.getFramebufferHeight());
        if (stretch != 1f) {
            Matrix4f matrix = new Matrix4f(cir.getReturnValue());
            matrix.m00(matrix.m00() * stretch);
            cir.setReturnValue(matrix);
        }
    }
}
