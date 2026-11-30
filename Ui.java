package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Общие плавные фигуры. */
public final class Ui {
    private Ui() {}

    /** Прямоугольник со скруглёнными сглаженными краями, рисуется в настоящих пикселях экрана. */
    public static void round(DrawContext g, float x, float y, float w, float h, float radius, int color) {
        int scale = Math.max(1, MinecraftClient.getInstance().getWindow().getScaleFactor());
        int pw = Math.round(w * scale), ph = Math.round(h * scale), alpha = color >>> 24;
        if (pw <= 0 || ph <= 0 || alpha == 0) return;
        int r = Math.min(Math.round(radius * scale), Math.min(pw, ph) / 2);
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(x, y);
        g.getMatrices().scale(1f / scale, 1f / scale);
        g.fill(0, r, pw, ph - r, color);
        for (int row = 0; row < r; row++) {
            double dy = r - row - 0.5;
            double inset = r - Math.sqrt(r * r - dy * dy);
            int whole = (int) inset;
            int edge = ((int) (alpha * (1 - (inset - whole))) << 24) | (color & 0xFFFFFF);
            for (int line : new int[]{row, ph - 1 - row}) {
                g.fill(whole, line, whole + 1, line + 1, edge);
                g.fill(whole + 1, line, pw - whole - 1, line + 1, color);
                g.fill(pw - whole - 1, line, pw - whole, line + 1, edge);
            }
        }
        g.getMatrices().popMatrix();
    }
}
