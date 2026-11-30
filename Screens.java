package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

/** Расчёты для экрана: zoom и соотношение сторон. */
public final class Screens {
    public static final String[] ASPECTS = {"обычное", "16:9", "16:10", "4:3", "своё"};
    private static float zoomNow = 1f;
    private static long zoomTime;

    private Screens() {}

    public static float zoom() {
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean held = mc.currentScreen == null && NedotrogaClient.zoomKey != null && NedotrogaClient.zoomKey.isPressed();
        float target = held ? Math.max(2, Config.I.zoom) : 1f;
        long now = System.nanoTime();
        float step = Math.min(1f, (now - zoomTime) / 1e9f * 12f);
        zoomTime = now;
        zoomNow += (target - zoomNow) * step;
        return zoomNow;
    }

    /** Во сколько раз растянуть картинку по горизонтали. */
    public static float stretch(int width, int height) {
        float wanted = switch (Math.floorMod(Config.I.aspect, 5)) {
            case 1 -> 16f / 9f;
            case 2 -> 16f / 10f;
            case 3 -> 4f / 3f;
            case 4 -> Config.I.aspectCustom / 100f;
            default -> 0f;
        };
        return wanted <= 0 || height <= 0 ? 1f : (width / (float) height) / wanted;
    }


}
