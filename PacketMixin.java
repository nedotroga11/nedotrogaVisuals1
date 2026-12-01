package ru.nedotroga.nv.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.nedotroga.nv.Combat;

/** Замечает срабатывание тотема (сообщение сервера, которое и так видит каждый клиент). */
@Mixin(ClientPlayNetworkHandler.class)
public class PacketMixin {
    @Inject(method = "onEntityStatus", at = @At("TAIL"))
    private void nv$totem(EntityStatusS2CPacket packet, CallbackInfo ci) {
        var world = MinecraftClient.getInstance().world;
        if (packet.getStatus() == 35 && world != null) Combat.popped(packet.getEntity(world));
    }
}
