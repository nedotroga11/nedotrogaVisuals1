package ru.nedotroga.nv.mixin;

import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.nedotroga.nv.Extra;

/** Анимация смены перспективы. */
@Mixin(Camera.class)
public class CameraMixin {
    @Inject(method = "clipToSpace", at = @At("RETURN"), cancellable = true)
    private void nv$smooth(float distance, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(Extra.cameraDistance(cir.getReturnValue()));
    }
}
