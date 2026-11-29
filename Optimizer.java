package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.particle.ParticlesMode;

/** Меняет обычные настройки графики Minecraft на лёгкие. */
public final class Optimizer {
    private Optimizer() {}

    public static void apply(boolean extreme) {
        var o = MinecraftClient.getInstance().options;
        o.getViewDistance().setValue(extreme ? 4 : 8);
        o.getSimulationDistance().setValue(5);
        o.getParticles().setValue(extreme ? ParticlesMode.MINIMAL : ParticlesMode.DECREASED);
        o.getCloudRenderMode().setValue(CloudRenderMode.OFF);
        o.getEntityShadows().setValue(false);
        o.getEntityDistanceScaling().setValue(extreme ? 0.5 : 0.75);
        o.getBiomeBlendRadius().setValue(0);
        o.getAo().setValue(!extreme);
        o.getEnableVsync().setValue(false);
        o.write();
    }
}
