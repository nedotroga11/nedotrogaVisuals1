package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Новый год в мире: объёмная ёлка, шапка и салют. Всё видно только вам. */
public final class Winter {
    private static final int[] LIGHTS = {0xFF4A4A, 0xFFC23D, 0x46D96B, 0x4AA8FF, 0xFF6AD5};
    private static final Random RANDOM = new Random();
    private static final List<Salute> SALUTES = new ArrayList<>();
    private static Object lastWorld;
    private static int wait = 40;

    private static final class Salute {
        final Vec3d center;
        final int color;
        int t;
        Salute(Vec3d center, int color) { this.center = center; this.color = color; }
    }

    private Winter() {}

    public static void tick(MinecraftClient mc) {
        if (lastWorld != mc.world) {
            SALUTES.clear();
            lastWorld = mc.world;
        }
        if (mc.isPaused()) return;
        SALUTES.removeIf(s -> ++s.t >= 40);
        if (Config.I.salute && --wait <= 0) {
            launch(mc);
            wait = 25 + RANDOM.nextInt(50);
        }
    }

    public static void launch(MinecraftClient mc) {
        if (mc.player == null || SALUTES.size() >= 6) return;
        double a = RANDOM.nextDouble() * Math.PI * 2, far = 18 + RANDOM.nextDouble() * 22;
        Vec3d center = new Vec3d(mc.player.getX() + Math.cos(a) * far, mc.player.getY() + 18 + RANDOM.nextDouble() * 14,
                mc.player.getZ() + Math.sin(a) * far);
        SALUTES.add(new Salute(center, LIGHTS[RANDOM.nextInt(LIGHTS.length)]));
    }

    /** Вызывается внутри области рисования гизмо. */
    static void frame(MinecraftClient mc, float f) {
        double time = Effects.age + f;
        for (Salute s : SALUTES) salute(s, f);
        Config c = Config.I;
        if (c.tree) {
            Vec3d base = new Vec3d(c.treeX, c.treeY, c.treeZ);
            if (mc.player.squaredDistanceTo(base.x, base.y, base.z) < 80 * 80) tree(base, time);
        }
        var p = mc.player;
        if (c.santaHat && !mc.options.getPerspective().isFirstPerson() && !p.isInvisible() && !p.isSpectator()) {
            double yaw = Math.toRadians(MathHelper.lerpAngleDegrees(f, p.lastBodyYaw, p.bodyYaw));
            santa(p.getLerpedPos(f).add(0, p.getHeight(), 0), new Vec3d(Math.cos(yaw), 0, Math.sin(yaw)), time);
        }
    }

    private static void quad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int rgb, int alpha) {
        DrawStyle style = DrawStyle.filled((alpha << 24) | rgb);
        GizmoDrawing.quad(a, b, c, d, style);
        GizmoDrawing.quad(d, c, b, a, style);
    }

    private static Vec3d around(Vec3d center, double angle, double radius) {
        return center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }

    private static int shade(int rgb, double k) {
        int r = MathHelper.clamp((int) (((rgb >> 16) & 255) * k), 0, 255);
        int g = MathHelper.clamp((int) (((rgb >> 8) & 255) * k), 0, 255);
        int b = MathHelper.clamp((int) ((rgb & 255) * k), 0, 255);
        return (r << 16) | (g << 8) | b;
    }

    private static void cone(Vec3d low, double radius, Vec3d top, int rgb, int sides) {
        for (int i = 0; i < sides; i++) {
            double a = i * Math.PI * 2 / sides, b = (i + 1) * Math.PI * 2 / sides;
            quad(around(low, a, radius), around(low, b, radius), top, top, shade(rgb, 0.8 + 0.25 * Math.cos(a - 0.8)), 255);
        }
    }

    private static void ball(Vec3d at, double radius, int rgb) {
        for (int i = 0; i < 4; i++) {
            double lat1 = -Math.PI / 2 + i * Math.PI / 4, lat2 = lat1 + Math.PI / 4;
            for (int j = 0; j < 6; j++) {
                double a = j * Math.PI / 3, b = a + Math.PI / 3;
                Vec3d low = at.add(0, Math.sin(lat1) * radius, 0), high = at.add(0, Math.sin(lat2) * radius, 0);
                quad(around(low, a, Math.cos(lat1) * radius), around(low, b, Math.cos(lat1) * radius),
                        around(high, b, Math.cos(lat2) * radius), around(high, a, Math.cos(lat2) * radius),
                        shade(rgb, 0.65 + i * 0.17), 255);
            }
        }
    }

    private static void tree(Vec3d base, double time) {
        cone(base, 0.16, base.add(0, 1.2, 0), 0x6B4326, 8);
        Random random = new Random(31);
        int tiers = 7;
        for (int tier = 0; tier < tiers; tier++) { // ярусы с неровными «лапами»
            double y = 0.45 + tier * 0.37, radius = 1.35 - tier * 0.165;
            Vec3d apex = base.add(0, y + 0.72, 0);
            int points = 22;
            Vec3d[] edge = new Vec3d[points];
            for (int i = 0; i < points; i++) {
                double reach = radius * (i % 2 == 0 ? 0.9 + random.nextDouble() * 0.18 : 0.62);
                edge[i] = around(base.add(0, y + (i % 2 == 0 ? -0.06 : 0.07), 0), i * Math.PI * 2 / points + tier * 0.4, reach);
            }
            for (int i = 0; i < points; i++) {
                Vec3d a = edge[i], b = edge[(i + 1) % points];
                double angle = i * Math.PI * 2 / points + tier * 0.4;
                quad(apex, a, b, apex, shade(0x1E6B38, 0.62 + 0.3 * Math.cos(angle - 0.8) + random.nextDouble() * 0.18), 255);
                if (i % 2 == 0) { // снег на кончиках веток
                    Vec3d in1 = a.lerp(apex, 0.2), mid = a.lerp(b, 0.35), prev = a.lerp(edge[(i + points - 1) % points], 0.35);
                    quad(a.add(0, 0.015, 0), mid.add(0, 0.015, 0), in1.add(0, 0.015, 0), prev.add(0, 0.015, 0), 0xEEF6FF, 235);
                }
                GizmoDrawing.line(a, a.add(a.x - base.x, -0.25, a.z - base.z).subtract(a).multiply(0.1).add(a), 0xFF2F7F47, 2f);
            }
        }
        for (int i = 0; i < 90; i++) { // гирлянда по спирали
            double k = i / 90.0, angle = k * Math.PI * 11;
            Vec3d at = around(base.add(0, 0.55 + k * 2.4, 0), angle, 1.28 * (1 - k) + 0.1);
            int rgb = LIGHTS[i % LIGHTS.length];
            double glow = (Math.sin(time * 0.18 + i * 1.3) + 1) / 2;
            GizmoDrawing.point(at, ((int) (50 + 60 * glow) << 24) | rgb, 13f);
            GizmoDrawing.point(at, ((int) (170 + 85 * glow) << 24) | rgb, 5f);
        }
        for (int i = 0; i < 18; i++) { // шары
            double k = i / 18.0, angle = i * 2.39996;
            ball(around(base.add(0, 0.62 + k * 2.1, 0), angle, 1.1 * (1 - k) + 0.12), 0.085, LIGHTS[(i * 2) % LIGHTS.length]);
        }
        Vec3d star = base.add(0, 3.5, 0);
        double turn = time * 0.04;
        Vec3d side = new Vec3d(Math.cos(turn), 0, Math.sin(turn));
        for (int i = 0; i < 5; i++) {
            double a = Math.PI / 2 + i * Math.PI * 2 / 5;
            Vec3d tip = star.add(side.multiply(Math.cos(a) * 0.27)).add(0, Math.sin(a) * 0.27, 0);
            Vec3d left = star.add(side.multiply(Math.cos(a + 0.63) * 0.11)).add(0, Math.sin(a + 0.63) * 0.11, 0);
            Vec3d right = star.add(side.multiply(Math.cos(a - 0.63) * 0.11)).add(0, Math.sin(a - 0.63) * 0.11, 0);
            quad(star, right, tip, left, 0xFFD94A, 255);
        }
        GizmoDrawing.point(star, 0x50FFE08A, 34f);
        for (int i = 0; i < 4; i++) { // подарки
            Vec3d at = around(base, i * 1.7 + 0.5, 1.05);
            double h = 0.22 + (i % 2) * 0.08, r = 0.2;
            for (int side4 = 0; side4 < 4; side4++) {
                double a = side4 * Math.PI / 2 + Math.PI / 4, b = a + Math.PI / 2;
                quad(around(at, a, r), around(at, b, r), around(at.add(0, h, 0), b, r), around(at.add(0, h, 0), a, r),
                        shade(LIGHTS[i], 0.6 + side4 * 0.12), 255);
            }
            Vec3d lid = at.add(0, h, 0);
            quad(around(lid, 0.785, r), around(lid, 2.356, r), around(lid, 3.927, r), around(lid, 5.498, r), shade(LIGHTS[i], 1.1), 255);
            GizmoDrawing.line(around(lid, 0, r * 0.7).add(0, 0.01, 0), around(lid, Math.PI, r * 0.7).add(0, 0.01, 0), 0xFFFFF2C0, 4f);
            GizmoDrawing.line(around(lid, 1.571, r * 0.7).add(0, 0.01, 0), around(lid, 4.712, r * 0.7).add(0, 0.01, 0), 0xFFFFF2C0, 4f);
        }
    }

    private static void santa(Vec3d head, Vec3d right, double time) {
        for (int i = 0; i < 22; i++) { // меховой отворот
            ball(around(head.add(0, 0.02, 0), i * Math.PI * 2 / 22, 0.29), 0.06, 0xF4F4F4);
        }
        Vec3d middle = head.add(right.multiply(0.1)).add(0, 0.32, 0);
        Vec3d tip = head.add(right.multiply(0.45)).add(0, 0.27 + Math.sin(time * 0.1) * 0.03, 0);
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8, b = a + Math.PI / 8;
            double light = 0.75 + 0.25 * Math.cos(a - 0.8);
            quad(around(head.add(0, 0.05, 0), a, 0.28), around(head.add(0, 0.05, 0), b, 0.28),
                    around(middle, b, 0.12), around(middle, a, 0.12), shade(0xC8102E, light), 255);
            quad(around(middle, a, 0.12), around(middle, b, 0.12), tip, tip, shade(0xC8102E, light), 255);
        }
        ball(tip, 0.085, 0xFFFFFF);
    }

    private static void salute(Salute s, float f) {
        double t = s.t + f, k = Math.min(1, t / 40);
        double radius = 7 * (1 - Math.pow(1 - k, 3));
        int alpha = (int) (255 * (1 - k * k));
        for (int i = 0; i < 90; i++) {
            double y = 1 - (i + 0.5) / 45.0, flat = Math.sqrt(1 - y * y), a = i * 2.39996;
            Vec3d dir = new Vec3d(Math.cos(a) * flat, y, Math.sin(a) * flat);
            Vec3d at = s.center.add(dir.multiply(radius)).add(0, -k * k * 2.5, 0);
            GizmoDrawing.point(at, (Math.max(8, alpha) << 24) | s.color, 6f);
            GizmoDrawing.line(at, at.subtract(dir.multiply(0.8 * (1 - k))), (Math.max(8, alpha / 2) << 24) | s.color, 2f);
        }
    }
}
