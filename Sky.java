package ru.nedotroga.nv;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;

/** Плавное небо: цвет задаётся в каждой вершине, а видеокарта сглаживает переходы. */
public final class Sky {
    private static final int COLUMNS = 96, ROWS = 32;

    private Sky() {}

    public static void render(WorldRenderContext context) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int type = Math.floorMod(Config.I.sky, 6);
        if (type == 0 || mc.player == null || mc.world == null) return;
        float f = mc.getRenderTickCounter().getTickProgress(false);
        double time = (Effects.age + f) * 0.006;
        float radius = (float) Math.max(64, mc.options.getViewDistance().getValue() * 16 * 0.85);

        int[][] colors = new int[COLUMNS + 1][ROWS + 1];
        float[][][] points = new float[COLUMNS + 1][ROWS + 1][3];
        for (int i = 0; i <= COLUMNS; i++) {
            double a = (i % COLUMNS) * Math.PI * 2 / COLUMNS;
            for (int j = 0; j <= ROWS; j++) {
                double h = j / (double) ROWS; // 0 у горизонта, 1 в зените
                double e = Math.toRadians(2 + h * 87);
                double x = Math.cos(a) * Math.cos(e), y = Math.sin(e), z = Math.sin(a) * Math.cos(e);
                points[i][j] = new float[]{(float) x * radius, (float) y * radius, (float) z * radius};
                colors[i][j] = color(type, x, y, z, h, time);
            }
        }

        MatrixStack.Entry entry = context.matrices().peek();
        VertexConsumer buffer = context.consumers().getBuffer(RenderLayers.debugQuads());
        for (int i = 0; i < COLUMNS; i++) {
            for (int j = 0; j < ROWS; j++) {
                vertex(buffer, entry, points[i][j], colors[i][j]);
                vertex(buffer, entry, points[i + 1][j], colors[i + 1][j]);
                vertex(buffer, entry, points[i + 1][j + 1], colors[i + 1][j + 1]);
                vertex(buffer, entry, points[i][j + 1], colors[i][j + 1]);
            }
        }
    }

    private static void vertex(VertexConsumer buffer, MatrixStack.Entry entry, float[] p, int color) {
        buffer.vertex(entry, p[0], p[1], p[2]).color(color);
    }

    /** 1 туманность, 2 северное сияние, 3 галактика, 4 закат, 5 лава. */
    private static int color(int type, double x, double y, double z, double h, double t) {
        double edge = smooth(0, 0.08, h); // мягкий край у горизонта
        switch (type) {
            case 1: {
                double cloud = fbm(x * 2.2 + t, y * 2.2, z * 2.2 - t);
                double hue = fbm(x * 1.3 - t, y * 1.3 + 7, z * 1.3);
                int rgb = mix(mix(0x24105C, 0x8A2BD8, smooth(0.3, 0.7, cloud)), 0xFF6FB5, smooth(0.45, 0.75, hue));
                return argb(edge * (0.25 + 0.55 * smooth(0.35, 0.75, cloud)), rgb);
            }
            case 2: {
                double bend = fbm(x * 1.5 + t * 2, 0, z * 1.5) * 1.2;
                double center = 0.12 + bend * 0.3;
                double curtain = Math.exp(-Math.pow((h - center - 0.1) / (h < center + 0.1 ? 0.06 : 0.24), 2));
                double rays = 0.35 + 0.65 * fbm(x * 14 + t * 6, 3, z * 14 - t * 4);
                int rgb = mix(0x2BFF9E, 0x6A5CFF, smooth(center + 0.05, center + 0.4, h));
                return argb(edge * Math.min(0.85, curtain * rays * 1.2), rgb);
            }
            case 3: {
                double plane = Math.abs(x * 0.55 + y * -0.45 + z * 0.7);
                double band = Math.exp(-plane * plane * 14);
                double dust = fbm(x * 6 + t * 0.3, y * 6, z * 6);
                int rgb = mix(0x03040F, mix(0x4A3C8C, 0xE8D6FF, smooth(0.5, 0.8, dust)), band * (0.4 + dust * 0.8));
                return argb(edge * (0.7 + 0.2 * band), rgb);
            }
            case 4: {
                int rgb = h < 0.18 ? mix(0xFFC067, 0xFF7A59, h / 0.18)
                        : h < 0.45 ? mix(0xFF7A59, 0xB0518A, (h - 0.18) / 0.27) : mix(0xB0518A, 0x27305F, Math.min(1, (h - 0.45) / 0.4));
                double cloud = smooth(0.5, 0.75, fbm(x * 3 + t, y * 11, z * 3));
                return argb(edge * (0.75 - 0.25 * h), mix(rgb, 0xFFD2B0, cloud * (1 - h) * 0.7));
            }
            default: {
                double flow = fbm(x * 3 + t * 2, y * 3 - t * 3, z * 3);
                double hot = smooth(0.42, 0.72, flow);
                return argb(edge * (0.35 + 0.45 * hot), mix(mix(0x2A0200, 0xD8300A, smooth(0.25, 0.6, flow)), 0xFFC23A, hot * hot));
            }
        }
    }

    private static double smooth(double from, double to, double v) {
        double k = MathHelper.clamp((v - from) / (to - from), 0, 1);
        return k * k * (3 - 2 * k);
    }

    private static int argb(double alpha, int rgb) {
        return ((int) (MathHelper.clamp(alpha, 0, 1) * 255) << 24) | (rgb & 0xFFFFFF);
    }

    private static int mix(int a, int b, double k) {
        k = MathHelper.clamp(k, 0, 1);
        int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * k);
        int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * k);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * k);
        return (r << 16) | (g << 8) | bl;
    }

    private static double hash(int x, int y, int z) {
        int n = x * 374761393 + y * 668265263 + z * 1274126177;
        n = (n ^ (n >>> 13)) * 1103515245;
        return ((n ^ (n >>> 16)) & 0xFFFF) / 65535.0;
    }

    /** Плавный шум из трёх слоёв. */
    private static double fbm(double x, double y, double z) {
        double sum = 0, amplitude = 0.57;
        for (int octave = 0; octave < 3; octave++) {
            int xi = MathHelper.floor(x), yi = MathHelper.floor(y), zi = MathHelper.floor(z);
            double xf = x - xi, yf = y - yi, zf = z - zi;
            double u = xf * xf * (3 - 2 * xf), v = yf * yf * (3 - 2 * yf), w = zf * zf * (3 - 2 * zf);
            double low = lerp(v, lerp(u, hash(xi, yi, zi), hash(xi + 1, yi, zi)), lerp(u, hash(xi, yi + 1, zi), hash(xi + 1, yi + 1, zi)));
            double high = lerp(v, lerp(u, hash(xi, yi, zi + 1), hash(xi + 1, yi, zi + 1)),
                    lerp(u, hash(xi, yi + 1, zi + 1), hash(xi + 1, yi + 1, zi + 1)));
            sum += lerp(w, low, high) * amplitude;
            amplitude *= 0.5;
            x *= 2.03;
            y *= 2.03;
            z *= 2.03;
        }
        return sum;
    }

    private static double lerp(double k, double a, double b) {
        return a + (b - a) * k;
    }
}
