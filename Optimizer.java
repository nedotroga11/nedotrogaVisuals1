package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.particle.ParticlesMode;

/** Меняет обычные настройки графики Minecraft на лёгкие. */
public final class Optimizer {
    private Optimizer() {}

    /** FPS Boost: включает лёгкую графику и возвращает ваши настройки при выключении. */
    public static void boost(boolean on) {
        var o = MinecraftClient.getInstance().options;
        Config c = Config.I;
        if (on) {
            c.saved = new int[]{o.getViewDistance().getValue(), o.getSimulationDistance().getValue(),
                    o.getParticles().getValue().ordinal(), o.getCloudRenderMode().getValue().ordinal(),
                    o.getEntityShadows().getValue() ? 1 : 0, (int) (o.getEntityDistanceScaling().getValue() * 100),
                    o.getBiomeBlendRadius().getValue(), o.getAo().getValue() ? 1 : 0, o.getEnableVsync().getValue() ? 1 : 0};
            apply(false);
        } else if (c.saved != null && c.saved.length == 9) {
            int[] s = c.saved;
            o.getViewDistance().setValue(s[0]);
            o.getSimulationDistance().setValue(s[1]);
            o.getParticles().setValue(ParticlesMode.values()[s[2]]);
            o.getCloudRenderMode().setValue(CloudRenderMode.values()[s[3]]);
            o.getEntityShadows().setValue(s[4] == 1);
            o.getEntityDistanceScaling().setValue(s[5] / 100.0);
            o.getBiomeBlendRadius().setValue(s[6]);
            o.getAo().setValue(s[7] == 1);
            o.getEnableVsync().setValue(s[8] == 1);
            o.write();
        }
        c.fpsBoost = on;
        Config.save();
    }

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
