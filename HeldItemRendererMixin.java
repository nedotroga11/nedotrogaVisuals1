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
        if (hand == Hand.MAIN_HAND && swingProgress > 0f) {
            float wave = (float) Math.sin(swingProgress * Math.PI); // 0 → 1 → 0
            switch (Math.floorMod(c.attackAnim, 6)) {
                case 1 -> { // рубящий
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(45f * wave));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-50f * wave));
                }
                case 2 -> matrices.translate(-0.15f * wave, 0.1f * wave, -0.55f * wave); // выпад
                case 3 -> matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(360f * swingProgress)); // вращение
                case 4 -> { // удар сверху
                    matrices.translate(0f, 0.35f * wave, 0f);
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-95f * wave));
                }
                case 5 -> { // боковой взмах
                    matrices.translate(-0.45f * wave, 0f, 0f);
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(80f * wave));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(30f * wave));
                }
                default -> { }
            }
        }
        matrices.translate(-px, -py, -pz);
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void nv$after(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand,
                          float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                          OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        matrices.pop();
    }
}
