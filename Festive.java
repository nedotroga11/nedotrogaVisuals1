package ru.nedotroga.nv;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Новогоднее оформление экранов. Пейзаж и гирлянда — готовые картинки,
 * поэтому почти не нагружают игру.
 */
public final class Festive {
    private static final Identifier SCENE = texture("ny_bg"), GARLAND = texture("ny_garland"),
            FLAKE = texture("ny_flake"), GLOW = texture("ny_glow");
    /** Лампочки ёлки на картинке: x, y (доли) и цвет. */
    private static final float[][] LIGHTS = {{0.7857f, 0.4651f, 0xFF4646}, {0.7965f, 0.4875f, 0x46D96B}, {0.8074f, 0.496f, 0xFF6AD5}, {0.8183f, 0.4878f, 0xFFC43D}, {0.7792f, 0.5299f, 0xFFC43D}, {0.7938f, 0.5523f, 0x4AA8FF}, {0.8083f, 0.5608f, 0xFF4646}, {0.8229f, 0.5526f, 0x46D96B}, {0.7728f, 0.5947f, 0x46D96B}, {0.791f, 0.6171f, 0xFF6AD5}, {0.8092f, 0.6257f, 0xFFC43D}, {0.8275f, 0.6174f, 0x4AA8FF}, {0.7663f, 0.6595f, 0x4AA8FF}, {0.7882f, 0.6819f, 0xFF4646}, {0.8102f, 0.6905f, 0x46D96B}, {0.8321f, 0.6822f, 0xFF6AD5}, {0.7598f, 0.7243f, 0xFF6AD5}, {0.7855f, 0.7468f, 0xFFC43D}, {0.8111f, 0.7553f, 0x4AA8FF}, {0.8367f, 0.747f, 0xFF4646}, {0.7533f, 0.7892f, 0xFF4646}, {0.7827f, 0.8116f, 0x46D96B}, {0.812f, 0.8201f, 0xFF6AD5}, {0.8414f, 0.8119f, 0xFFC43D}};
    private static final int[] BULBS = {0xFF4646, 0xFFC43D, 0x46D96B, 0x4AA8FF, 0xFF6AD5};

    private Festive() {}

    private static Identifier texture(String name) {
        return Identifier.of("nedotroga_nv", "textures/gui/" + name + ".png");
    }

    public static String countdown() {
        LocalDateTime now = LocalDateTime.now();
        if (now.getMonthValue() == 1 && now.getDayOfMonth() <= 8) return "С Новым годом!";
        Duration left = Duration.between(now, LocalDateTime.of(now.getYear() + 1, 1, 1, 0, 0));
        return "До Нового года: " + left.toDays() + " д " + left.toHoursPart() + " ч " + left.toMinutesPart() + " мин";
    }

    private static void sprite(DrawContext g, Identifier id, float x, float y, int size, int argb) {
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(x - size / 2f, y - size / 2f); // дробный сдвиг: движение без рывков
        g.drawTexture(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0f, 0f, size, size, size, size, argb);
        g.getMatrices().popMatrix();
    }

    /** Зимняя ночь на весь экран: ёлка мигает, идёт снег. */
    public static void scene(DrawContext g, int width, int height) {
        scene(g, width, height, true);
    }

    public static void scene(DrawContext g, int width, int height, boolean snow) {
        float scale = Math.max(width / 16f, height / 9f);
        int w = (int) Math.ceil(scale * 16), h = (int) Math.ceil(scale * 9);
        int x = (width - w) / 2, y = height - h;
        g.drawTexture(RenderPipelines.GUI_TEXTURED, SCENE, x, y, 0f, 0f, w, h, w, h);
        double time = System.currentTimeMillis() / 1000.0;
        boolean lite = Config.I.liteFestive;
        if (!lite) {
            for (int i = 0; i < LIGHTS.length; i++) {
                int alpha = (int) (60 + 150 * (0.5 + 0.5 * Math.sin(time * 2.4 + i * 1.9)));
                sprite(g, GLOW, x + LIGHTS[i][0] * w, y + LIGHTS[i][1] * h, Math.max(6, w / 70),
                        (alpha << 24) | (int) LIGHTS[i][2]);
            }
        }
        int flakes = !snow ? 0 : lite ? 18 : 50;
        for (int i = 0; i < flakes; i++) {
            float depth = (i % 5 + 1) / 5f;
            double fx = (i * 83.17 + Math.sin(time * 0.7 + i) * 10 * depth) % width;
            double fy = (i * 47.31 + time * (10 + 22 * depth)) % (height + 12) - 6;
            sprite(g, FLAKE, (float) fx, (float) fy, 2 + (int) (depth * 4), ((int) (90 + 140 * depth) << 24) | 0xFFFFFF);
        }
    }

    public static void garland(DrawContext g, int left, int top, int width) {
        for (int x = 0; x < width; x += 256) {
            g.drawTexture(RenderPipelines.GUI_TEXTURED, GARLAND, left + x, top, 0f, 0f, Math.min(256, width - x), 32, 256, 32);
        }
        if (Config.I.liteFestive) return;
        double time = System.currentTimeMillis() / 600.0;
        for (int x = 13, i = 0; x < width - 4; x += 26, i++) {
            float onTile = (x % 256) * 2f;
            float y = (8 + (float) Math.sin((onTile % 128) / 128f * Math.PI) * 18 + 17) / 2f;
            int alpha = (int) (20 + 120 * (0.5 + 0.5 * Math.sin(time + i * 1.7)));
            sprite(g, GLOW, left + x, top + y, 22, (alpha << 24) | BULBS[(x % 256 / 26) % BULBS.length]);
        }
    }
}
