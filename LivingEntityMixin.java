package ru.nedotroga.nv.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.nedotroga.nv.Config;

/** Скорость анимации взмаха только у своего игрока. */
@Mixin(LivingEntity.class)
public class LivingEntityMixin {
    @Inject(method = "getHandSwingDuration", at = @At("RETURN"), cancellable = true)
    private void nv$swing(CallbackInfoReturnable<Integer> cir) {
        if ((Object) this == MinecraftClient.getInstance().player && Config.I.swingSpeed != 100) {
            cir.setReturnValue(Math.max(2, cir.getReturnValue() * 100 / Math.max(30, Config.I.swingSpeed)));
        }
    }
}
