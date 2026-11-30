package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Random;

/** Новогоднее оформление экранов: хвойная гирлянда с лампочками и мягкий снегопад. */
public final class Festive {
    private static final int[] BULBS = {0xFF4A4A, 0xFFC23D, 0x46D96B, 0x4AA8FF, 0xFF6AD5};
    private static final int[] NEEDLES = {0xFF123D22, 0xFF1B5530, 0xFF27693B, 0xFF3C7D4C};

    private Festive() {}

    public static String countdown() {
        LocalDateTime now = LocalDateTime.now();
        if (now.getMonthValue() == 1 && now.getDayOfMonth() <= 8) return "С Новым годом!";
        Duration left = Duration.between(now, LocalDateTime.of(now.getYear() + 1, 1, 1, 0, 0));
        return "До Нового года: " + left.toDays() + " д " + left.toHoursPart() + " ч " + left.toMinutesPart() + " мин";
    }

    /** Снег и гирлянда поверх всего экрана. */
    public static void decorate(DrawContext g, int width, int height) {
        snow(g, width, height, Config.I.liteFestive ? 40 : 110);
        garland(g, 0, 0, width);
    }

    public static void snow(DrawContext g, int width, int height, int count) {
        double time = System.currentTimeMillis() / 1000.0;
        for (int i = 0; i < count; i++) {
            float depth = (i % 7 + 1) / 7f; // дальние снежинки мельче, тусклее и медленнее
            float size = 0.8f + depth * 2.4f;
            double x = (i * 83.17 + Math.sin(time * (0.4 + depth) + i) * 9 * depth + time * 4) % (width + 8) - 4;
            double y = (i * 47.31 + time * (9 + 24 * depth)) % (height + 8) - 4;
            int alpha = (int) (80 + 150 * depth);
            if (depth > 0.6f) dot(g, (float) x, (float) y, size, ((alpha / 5) << 24) | 0xDDEBFF, 5);
            dot(g, (float) x, (float) y, size / 2, (alpha << 24) | 0xFFFFFF, 5);
        }
    }

    /** Круг из нескольких полос: намного дешевле построчной заливки. */
    private static void dot(DrawContext g, float cx, float cy, float radius, int color, int strips) {
        int scale = Math.max(1, MinecraftClient.getInstance().getWindow().getScaleFactor());
        float r = radius * scale;
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(cx, cy);
        g.getMatrices().scale(1f / scale, 1f / scale);
        for (int i = 0; i < strips; i++) {
            int top = Math.round(-r + 2 * r * i / strips), bottom = Math.round(-r + 2 * r * (i + 1) / strips);
            double middle = (top + bottom) / 2.0 / Math.max(1f, r);
            int half = (int) Math.round(r * Math.sqrt(Math.max(0, 1 - middle * middle)));
            if (bottom > top && half > 0) g.fill(-half, top, half, bottom, color);
        }
        g.getMatrices().popMatrix();
    }

    private static float sag(float x) {
        return 3 + (float) Math.sin((x % 72) / 72f * Math.PI) * 11;
    }

    public static void garland(DrawContext g, float left, float top, float width) {
        Random random = new Random(2027); // одинаковая хвоя в каждом кадре
        boolean lite = Config.I.liteFestive;
        for (float x = 0; x < width; x += lite ? 3f : 1.2f) {
            needle(g, left + x, top + sag(x) + random.nextFloat() * 2 - 1, 0.35f + random.nextFloat() * 2.4f,
                    4 + random.nextFloat() * 5, NEEDLES[random.nextInt(NEEDLES.length)]);
            if (!lite && random.nextInt(9) == 0) {
                Ui.round(g, left + x, top + sag(x) - 1 + random.nextFloat() * 3, 2, 1.5f, 0.75f, 0xB0F4FAFF); // иней
            }
        }
        double time = System.currentTimeMillis() / 600.0;
        int index = 0;
        for (float x = 12; x < width - 6; x += 24, index++) {
            int color = BULBS[index % BULBS.length];
            float glow = 0.55f + 0.45f * (float) Math.sin(time + index * 1.7);
            float cx = left + x, cy = top + sag(x) + 7;
            for (int layer = 3; layer >= 1; layer--) { // мягкое свечение
                float r = 2.5f + layer * 2.6f;
                dot(g, cx, cy, r, ((int) (26 * glow) << 24) | color, 9);
            }
            Ui.round(g, cx - 1.5f, cy - 6, 3, 3, 0.8f, 0xFF8A7A55); // патрон
            Ui.round(g, cx - 3, cy - 4, 6, 9, 3, ((int) (150 + 105 * glow) << 24) | color);
            Ui.round(g, cx - 1.6f, cy - 2.5f, 1.5f, 3, 0.75f, 0xC0FFFFFF); // блик стекла
        }
    }

    private static void needle(DrawContext g, float x, float y, float angle, float length, int color) {
        int scale = Math.max(1, MinecraftClient.getInstance().getWindow().getScaleFactor());
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(x, y);
        g.getMatrices().rotate(angle);
        g.getMatrices().scale(1f / scale, 1f / scale);
        g.fill(0, 0, Math.round(length * scale), Math.max(1, scale / 2), color);
        g.getMatrices().popMatrix();
    }
}
