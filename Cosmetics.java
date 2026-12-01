package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

/** Косметика 2.4 и падающие звёзды. */
public final class Cosmetics {
    public static final String[] HORNS = {"выкл", "демонские", "оленьи"};

    private Cosmetics() {}

    private static Vec3d ring(Vec3d center, double angle, double radius) {
        return center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }

    private static int solid(int rgb) {
        return 0xFF000000 | rgb;
    }

    /** Вызывается внутри области рисования гизмо. */
    static void frame(MinecraftClient mc, float f) {
        Config c = Config.I;
        double time = Effects.age + f;
        if (c.shootingStars) stars(mc, time);
        var p = mc.player;
        if (p.isInvisible() || p.isSpectator()) return;
        Vec3d base = p.getLerpedPos(f);
        double yaw = Math.toRadians(MathHelper.lerpAngleDegrees(f, p.lastBodyYaw, p.bodyYaw));
        Vec3d forward = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3d right = new Vec3d(-forward.z, 0, forward.x);
        Vec3d head = base.add(0, p.getHeight(), 0);
        int color = Effects.color();

        if (c.pet) pet(base, forward, right, color, time);
        if (mc.options.getPerspective().isFirstPerson()) return;
        if (c.halo) halo(head.add(0, 0.34 + Math.sin(time * 0.1) * 0.03, 0), time);
        if (c.crown) crown(head.add(0, 0.02, 0), time);
        if (c.horns == 1) demonHorns(head, forward, right);
        if (c.horns == 2) antlers(head, right);
        if (c.scarf) scarf(base.add(0, p.getHeight() - 0.42, 0), forward, right, time,
                Math.min(1, p.getVelocity().horizontalLength() * 4));
        if (c.orbit) orbit(base.add(0, 0.95, 0), color, time);
        if (c.katana) katana(base.add(0, p.getHeight() * 0.62, 0), forward, right);
        if (c.magicCircle) magicCircle(base.add(0, 0.04, 0), color, time);
        if (c.butterflies) butterflies(base.add(0, 1.2, 0), color, time);
    }

    private static void halo(Vec3d center, double time) {
        for (int i = 0; i < 32; i++) {
            double a = i * Math.PI / 16, b = (i + 1) * Math.PI / 16;
            Render.beam(ring(center, a, 0.3), ring(center, b, 0.3), 0.022, solid(0xFFE47A));
            Render.beam(ring(center, a, 0.3), ring(center, b, 0.3), 0.06, 0x38FFD94A);
        }
        for (int i = 0; i < 4; i++) GizmoDrawing.point(ring(center, time * 0.12 + i * Math.PI / 2, 0.3), 0xFFFFFFFF, 4f);
    }

    private static void crown(Vec3d base, double time) {
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4, b = a + Math.PI / 4;
            Vec3d low1 = ring(base, a, 0.28), low2 = ring(base, b, 0.28);
            Vec3d high1 = low1.add(0, 0.1, 0), high2 = low2.add(0, 0.1, 0);
            Vec3d tip = ring(base, a + Math.PI / 8, 0.3).add(0, 0.26, 0);
            int gold = solid(i % 2 == 0 ? 0xF2C230 : 0xD9A514);
            Render.quad(low1, low2, high2, high1, gold);
            Render.quad(high1, high2, tip, tip, gold);
            GizmoDrawing.point(tip, solid(0xFFF6C0), 5f);
            GizmoDrawing.point(ring(base, a + Math.PI / 8, 0.285).add(0, 0.05, 0), solid(i % 2 == 0 ? 0xE0204A : 0x2AA8FF), 6f);
        }
    }

    private static void demonHorns(Vec3d head, Vec3d forward, Vec3d right) {
        for (int s = -1; s <= 1; s += 2) {
            Vec3d from = head.add(right.multiply(s * 0.16)).add(0, -0.02, 0);
            for (int i = 1; i <= 5; i++) {
                double k = i / 5.0;
                Vec3d to = head.add(right.multiply(s * (0.16 + 0.2 * Math.sin(k * 1.9))))
                        .add(forward.multiply(0.12 * k * k)).add(0, -0.02 + 0.32 * k, 0);
                Render.beam(from, to, 0.055 * (1.1 - k), solid(i < 4 ? 0x8E1420 : 0x2A0508));
                from = to;
            }
        }
    }

    private static void antlers(Vec3d head, Vec3d right) {
        for (int s = -1; s <= 1; s += 2) {
            Vec3d root = head.add(right.multiply(s * 0.14));
            Vec3d mid = root.add(right.multiply(s * 0.14)).add(0, 0.22, 0);
            Vec3d top = mid.add(right.multiply(s * 0.06)).add(0, 0.24, 0);
            Render.beam(root, mid, 0.032, solid(0x8A5A32));
            Render.beam(mid, top, 0.024, solid(0x9C6B40));
            Render.beam(mid, mid.add(right.multiply(s * 0.2)).add(0, 0.07, 0), 0.02, solid(0x9C6B40));
            Render.beam(root.lerp(mid, 0.6), root.lerp(mid, 0.6).add(right.multiply(-s * 0.07)).add(0, 0.18, 0), 0.018, solid(0x9C6B40));
        }
    }

    private static void scarf(Vec3d neck, Vec3d forward, Vec3d right, double time, double speed) {
        for (int i = 0; i < 20; i++) {
            double a = i * Math.PI / 10, b = a + Math.PI / 10;
            Vec3d one = neck.add(right.multiply(Math.cos(a) * 0.29)).add(forward.multiply(Math.sin(a) * 0.17));
            Vec3d two = neck.add(right.multiply(Math.cos(b) * 0.29)).add(forward.multiply(Math.sin(b) * 0.17));
            Render.quad(one, two, two.add(0, 0.12, 0), one.add(0, 0.12, 0), solid(i % 4 < 2 ? 0xC8102E : 0xF2F2F2));
        }
        Vec3d from = neck.add(right.multiply(0.14)).add(forward.multiply(-0.18)).add(0, 0.06, 0);
        for (int i = 1; i <= 8; i++) { // развевающийся конец
            double wave = Math.sin(time * 0.25 - i * 0.7) * 0.025 * i / 3;
            Vec3d to = neck.add(right.multiply(0.14 + wave))
                    .add(forward.multiply(-0.18 - i * (0.02 + 0.07 * speed)))
                    .add(0, 0.06 - i * (0.085 - 0.06 * speed), 0);
            Vec3d half = right.multiply(0.075);
            Render.quad(from.subtract(half), from.add(half), to.add(half), to.subtract(half), solid(i % 2 == 0 ? 0xF2F2F2 : 0xC8102E));
            from = to;
        }
    }

    private static void pet(Vec3d base, Vec3d forward, Vec3d right, int color, double time) {
        Vec3d at = base.add(right.multiply(0.8)).add(forward.multiply(-0.5)).add(0, 1.55 + Math.sin(time * 0.11) * 0.12, 0);
        Render.sphere(at, 0.12, 0xE0FFFFFF);
        Render.sphere(at, 0.19, 0x40000000 | color);
        for (int s = -1; s <= 1; s += 2) {
            GizmoDrawing.point(at.add(forward.multiply(0.125)).add(right.multiply(s * 0.05)).add(0, 0.02, 0), 0xFF14141C, 4f);
        }
        for (int i = 1; i <= 10; i++) { // светящийся хвостик
            Vec3d tail = at.add(forward.multiply(-i * 0.06)).add(0, Math.sin(time * 0.2 - i * 0.6) * 0.04 - i * 0.012, 0);
            GizmoDrawing.point(tail, ((200 - i * 18) << 24) | color, 10f - i * 0.8f);
        }
    }

    private static void orbit(Vec3d center, int color, double time) {
        for (int i = 0; i < 5; i++) {
            double a = time * 0.07 + i * Math.PI * 2 / 5;
            Vec3d at = ring(center, a, 0.75).add(0, Math.sin(time * 0.1 + i * 2) * 0.18, 0);
            Vec3d top = at.add(0, 0.13, 0), low = at.add(0, -0.13, 0);
            for (int side = 0; side < 4; side++) {
                Vec3d one = ring(at, a + side * Math.PI / 2, 0.07), two = ring(at, a + (side + 1) * Math.PI / 2, 0.07);
                Render.quad(top, one, two, top, side % 2 == 0 ? 0xD0000000 | color : 0x90FFFFFF);
                Render.quad(low, one, two, low, 0xB0000000 | color);
            }
        }
    }

    private static void katana(Vec3d back, Vec3d forward, Vec3d right) {
        Vec3d center = back.add(forward.multiply(-0.22));
        Vec3d along = right.multiply(0.55).add(0, 0.82, 0).normalize();
        Vec3d guard = center.add(along.multiply(0.36));
        Render.beam(center.add(along.multiply(-0.62)), guard, 0.035, solid(0x15151D));       // ножны
        Render.beam(center.add(along.multiply(-0.62)), center.add(along.multiply(-0.55)), 0.045, solid(0xD9A514));
        Render.beam(guard.add(along.multiply(-0.02)), guard.add(along.multiply(0.02)), 0.075, solid(0xD9A514)); // гарда
        for (int i = 0; i < 6; i++) { // рукоять с оплёткой
            Vec3d from = guard.add(along.multiply(0.02 + i * 0.05));
            Render.beam(from, from.add(along.multiply(0.05)), 0.028, solid(i % 2 == 0 ? 0x8E1420 : 0x1E1E26));
        }
    }

    private static void magicCircle(Vec3d center, int color, double time) {
        for (double radius : new double[]{0.95, 0.78, 0.4}) {
            for (int i = 0; i < 48; i++) {
                double a = i * Math.PI / 24, b = (i + 1) * Math.PI / 24;
                GizmoDrawing.line(ring(center, a, radius), ring(center, b, radius), 0xE0000000 | color, 2f);
            }
        }
        double turn = time * 0.025;
        for (int i = 0; i < 6; i++) { // шестиконечная звезда
            double a = turn + i * Math.PI / 3;
            GizmoDrawing.line(ring(center, a, 0.78), ring(center, a + Math.PI * 2 / 3, 0.78), 0xC0000000 | color, 2f);
        }
        for (int i = 0; i < 16; i++) { // «руны» между кольцами крутятся в другую сторону
            double a = -turn * 1.5 + i * Math.PI / 8;
            GizmoDrawing.line(ring(center, a, 0.81), ring(center, a + 0.09, 0.92), 0xFFFFFFFF, 2f);
            GizmoDrawing.line(ring(center, a + 0.09, 0.81), ring(center, a, 0.87), 0xFFFFFFFF, 2f);
        }
    }

    private static void butterflies(Vec3d center, int color, double time) {
        for (int i = 0; i < 4; i++) {
            double a = time * (0.035 + i * 0.006) + i * Math.PI / 2;
            Vec3d body = ring(center, a, 0.85 + 0.15 * Math.sin(time * 0.05 + i))
                    .add(0, Math.sin(time * 0.09 + i * 2) * 0.45, 0);
            Vec3d ahead = new Vec3d(-Math.sin(a), 0, Math.cos(a)), out = new Vec3d(Math.cos(a), 0, Math.sin(a));
            double flap = Math.sin(time * 0.9 + i) * 1.1;
            for (int s = -1; s <= 1; s += 2) {
                Vec3d spread = out.multiply(s * Math.cos(flap)).add(0, Math.abs(Math.sin(flap)), 0);
                Vec3d front = body.add(spread.multiply(0.15)).add(ahead.multiply(0.09));
                Vec3d rear = body.add(spread.multiply(0.11)).add(ahead.multiply(-0.09));
                Render.quad(body, front, rear, body, 0xD0000000 | color);
                GizmoDrawing.point(front, 0xFFFFFFFF, 3f);
            }
        }
    }

    /** Падающие звёзды ночью. */
    private static void stars(MinecraftClient mc, double time) {
        long day = mc.world.getTimeOfDay() % 24000;
        if (day < 13000 || day > 23000) return;
        for (int n = 0; n < 3; n++) {
            double period = 70 + n * 37, shifted = time + n * 29;
            double k = (shifted % period) / 16.0;
            if (k > 1) continue;
            long id = (long) (shifted / period) * 31 + n * 977;
            double a = (id % 628) / 100.0, move = a + 1.9;
            Vec3d start = mc.player.getEyePos().add(Math.cos(a) * 55, 28 + id % 17, Math.sin(a) * 55);
            Vec3d dir = new Vec3d(Math.cos(move), -0.45, Math.sin(move));
            Vec3d at = start.add(dir.multiply(k * 22));
            int alpha = (int) (255 * Math.sin(Math.max(0.05, k) * Math.PI));
            GizmoDrawing.line(at, at.subtract(dir.multiply(5)), (Math.max(8, alpha / 2) << 24) | 0xBFD8FF, 2f);
            GizmoDrawing.point(at, (Math.max(8, alpha) << 24) | 0xFFFFFF, 5f);
        }
    }
}
