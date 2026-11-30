package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

/** Расчёты для экрана: zoom, соотношение сторон, размытие. */
public final class Screens {
    public static final String[] ASPECTS = {"обычное", "16:9", "16:10", "4:3", "своё"};
    public static int blurRadius;
    private static float zoomNow = 1f, lastYaw, lastPitch, speed;
    private static long zoomTime, blurTime;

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

    /** Вызывается каждый кадр: чем быстрее крутится камера, тем сильнее размытие. */
    static boolean updateBlur(MinecraftClient mc) {
        long now = System.nanoTime();
        float seconds = MathHelper.clamp((now - blurTime) / 1e9f, 0.001f, 0.1f);
        blurTime = now;
        float yaw = mc.player.getYaw(), pitch = mc.player.getPitch();
        float turn = Math.abs(MathHelper.wrapDegrees(yaw - lastYaw)) + Math.abs(pitch - lastPitch);
        lastYaw = yaw;
        lastPitch = pitch;
        speed += (turn / seconds - speed) * Math.min(1f, seconds * 15f);
        int radius = (int) MathHelper.clamp((speed - 40f) / 300f * Config.I.blurStrength / 100f * 12f, 0f, 12f);
        blurRadius = Config.I.blur && mc.currentScreen == null ? radius : 0;
        return blurRadius > 0;
    }
}
