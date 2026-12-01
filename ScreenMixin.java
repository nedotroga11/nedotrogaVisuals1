package ru.nedotroga.nv.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.nedotroga.nv.Config;
import ru.nedotroga.nv.Festive;

/** Вместо панорамы в главном меню и списке серверов — новогодняя ночь. */
@Mixin(Screen.class)
public class ScreenMixin {
    @Inject(method = "renderPanoramaBackground", at = @At("HEAD"), cancellable = true)
    private void nv$newYear(DrawContext context, float deltaTicks, CallbackInfo ci) {
        if (!Config.I.newYear || !Config.I.nyMenu) return;
        Screen screen = (Screen) (Object) this;
        Festive.scene(context, screen.width, screen.height);
        ci.cancel();
    }
}
