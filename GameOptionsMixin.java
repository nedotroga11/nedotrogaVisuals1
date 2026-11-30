package ru.nedotroga.nv.mixin;

import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.nedotroga.nv.Screens;

/** Сила размытия при повороте камеры. */
@Mixin(GameOptions.class)
public class GameOptionsMixin {
    @Inject(method = "getMenuBackgroundBlurrinessValue", at = @At("RETURN"), cancellable = true)
    private void nv$blur(CallbackInfoReturnable<Integer> cir) {
        if (Screens.blurRadius > 0) cir.setReturnValue(Screens.blurRadius);
    }
}
