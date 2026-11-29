package ru.nedotroga.nv.mixin;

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
import ru.nedotroga.nv.Config;

@Mixin(HeldItemRenderer.class)
public class HeldItemRendererMixin {
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void nv$before(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand,
                           float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                           OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        Config c = Config.I;
        int side = hand == Hand.MAIN_HAND ? 1 : -1;
        matrices.push();
        // поворот и размер вокруг точки, где находится рука
        float px = side * 0.56f, py = -0.52f, pz = -0.72f;
        matrices.translate(px + side * c.handX / 100f, py + c.handY / 100f, pz + c.handZ / 100f);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(c.handRotX));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * c.handRotY));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * c.handRotZ));
        float s = c.handScale / 100f;
        matrices.scale(s, s, s);
        matrices.translate(-px, -py, -pz);
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void nv$after(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand,
                          float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                          OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        matrices.pop();
    }
}
