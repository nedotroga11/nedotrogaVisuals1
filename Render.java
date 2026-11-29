package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Всё объёмное рисование в мире, каждый кадр. */
public final class Render {
    private static final Vec3d LIGHT = new Vec3d(0.35, 0.85, 0.4).normalize();
    private static final Vec3d UP = new Vec3d(0, 1, 0);

    private record Face(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int color) {
        Vec3d middle() { return a.add(b).add(c).add(d).multiply(0.25); }
    }

    private Render() {}

    public static void frame() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return;
        float f = mc.getRenderTickCounter().getTickProgress(false);
        try (var scope = mc.worldRenderer.startDrawingGizmos()) {
            if (Config.I.hitbox) hitboxes(mc, f);
            if (Config.I.targetRing) targetRing(f);
            cosmetics(mc, f);
            trail();
            rings(f);
            for (Effects.Drone d : Effects.DRONES) shahed(mc, d, f);
        }
    }

    private static void quad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int argb) {
        DrawStyle style = DrawStyle.filled(argb);
        GizmoDrawing.quad(a, b, c, d, style);
        GizmoDrawing.quad(d, c, b, a, style); // видно с обеих сторон
    }

    private static int argb(int alpha, int rgb) {
        return (alpha << 24) | (rgb & 0xFFFFFF);
    }

    private static int mix(int a, int b, double t) {
        int r = (int) MathHelper.lerp(t, (a >> 16) & 255, (b >> 16) & 255);
        int g = (int) MathHelper.lerp(t, (a >> 8) & 255, (b >> 8) & 255);
        int bl = (int) MathHelper.lerp(t, a & 255, b & 255);
        return (r << 16) | (g << 8) | bl;
    }

    private static Vec3d around(Vec3d center, double angle, double radius) {
        return center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }

    /** Плоское кольцо. */
    private static void band(Vec3d center, double inner, double outer, int color) {
        for (int i = 0; i < 40; i++) {
            double a = i * Math.PI * 2 / 40, b = (i + 1) * Math.PI * 2 / 40;
            quad(around(center, a, inner), around(center, a, outer), around(center, b, outer), around(center, b, inner), color);
        }
    }

    // ---------- хитбоксы ----------

    /** Зелёный: сущность видна, в радиусе удара и удар заряжен. */
    private static void hitboxes(MinecraftClient mc, float f) {
        var me = mc.player;
        double reach = me.getEntityInteractionRange();
        boolean charged = me.getAttackCooldownProgress(0f) >= 0.9f;
        Vec3d eye = me.getLerpedPos(f).add(0, me.getEyePos().y - me.getY(), 0);
        for (Entity e : mc.world.getEntities()) {
            if (e == me || !e.isAlive() || !e.canHit() || e.isInvisible() || e.isSpectator()) continue;
            if (me.squaredDistanceTo(e) > 24 * 24 || !me.canSee(e)) continue;
            Box box = e.getBoundingBox().offset(e.getLerpedPos(f).subtract(new Vec3d(e.getX(), e.getY(), e.getZ())));
            Vec3d nearest = new Vec3d(MathHelper.clamp(eye.x, box.minX, box.maxX),
                    MathHelper.clamp(eye.y, box.minY, box.maxY), MathHelper.clamp(eye.z, box.minZ, box.maxZ));
            boolean canHit = charged && eye.squaredDistanceTo(nearest) <= reach * reach;
            GizmoDrawing.box(box, DrawStyle.stroked(canHit ? 0xFF22FF55 : 0xFFFFFFFF, canHit ? 3f : 1.5f));
        }
    }

    // ---------- косметика ----------

    private static void targetRing(float f) {
        Entity e = Effects.lastTarget;
        if (e == null) return;
        double time = (Effects.age + f) * 0.15;
        Vec3d base = e.getLerpedPos(f);
        double radius = e.getBoundingBox().getLengthX() * 0.8;
        for (int i = 0; i < 5; i++) { // кольцо со шлейфом, ездит вверх-вниз
            double h = (Math.sin(time - i * 0.18) + 1) / 2 * e.getHeight();
            band(base.add(0, h, 0), radius, radius + 0.06, argb(220 - i * 40, Effects.color()));
        }
    }

    private static void cosmetics(MinecraftClient mc, float f) {
        Config c = Config.I;
        var p = mc.player;
        if (mc.options.getPerspective().isFirstPerson() || p.isInvisible() || p.isSpectator()) return;
        double time = Effects.age + f;
        Vec3d base = p.getLerpedPos(f);
        double yaw = Math.toRadians(MathHelper.lerpAngleDegrees(f, p.lastBodyYaw, p.bodyYaw));
        Vec3d forward = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3d right = new Vec3d(-forward.z, 0, forward.x);
        int color = Effects.color();

        if (c.hat) { // полупрозрачный конус с переливом
            Vec3d brim = base.add(0, p.getHeight() + 0.02, 0);
            Vec3d top = brim.add(0, 0.32, 0);
            for (int i = 0; i < 48; i++) {
                double a = i * Math.PI * 2 / 48, b = (i + 1) * Math.PI * 2 / 48;
                int shade = mix(color, 0xFFFFFF, (Math.sin(a * 2 + time * 0.12) + 1) / 3);
                quad(around(brim, a, 0.62), around(brim, b, 0.62), top, top, argb(150, shade));
                GizmoDrawing.line(around(brim, a, 0.62), around(brim, b, 0.62), argb(255, shade), 2.5f);
            }
        }
        if (c.cape) {
            double speed = Math.min(1, p.getVelocity().horizontalLength() * 4);
            Vec3d[] left = new Vec3d[10], rights = new Vec3d[10];
            for (int i = 0; i < 10; i++) {
                double k = i / 9.0;
                double wave = Math.sin(time * 0.25 + i * 0.6) * 0.05 * k;
                Vec3d mid = base.add(forward.multiply(-0.17 - k * (0.12 + speed * 0.7) - wave))
                        .add(0, p.getHeight() * 0.76 - k * (0.95 - speed * 0.35), 0);
                double half = 0.24 + k * 0.08;
                left[i] = mid.subtract(right.multiply(half));
                rights[i] = mid.add(right.multiply(half));
            }
            for (int i = 0; i < 9; i++) {
                int shade = mix(color, 0x101020, i / 11.0);
                quad(left[i], rights[i], rights[i + 1], left[i + 1], argb(235, shade));
                GizmoDrawing.line(left[i], left[i + 1], argb(255, 0xFFFFFF), 2f);
                GizmoDrawing.line(rights[i], rights[i + 1], argb(255, 0xFFFFFF), 2f);
            }
            GizmoDrawing.line(left[9], rights[9], argb(255, 0xFFFFFF), 2f);
        }
        if (c.aura && !p.getMainHandStack().isEmpty()) { // светящаяся спираль вокруг оружия
            Vec3d hand = base.add(right.multiply(0.38)).add(forward.multiply(0.2)).add(0, 0.75, 0);
            Vec3d last = null;
            for (int i = 0; i <= 40; i++) {
                double k = i / 40.0, a = k * Math.PI * 6 + time * 0.4;
                Vec3d at = hand.add(forward.multiply(k * 0.7)).add(0, k * 0.25 + Math.sin(a) * 0.13, 0)
                        .add(right.multiply(Math.cos(a) * 0.13));
                if (last != null) GizmoDrawing.line(last, at, argb(255, mix(color, 0xFFFFFF, k)), 2.5f);
                last = at;
            }
        }
    }

    private static void trail() {
        List<Vec3d> path = Effects.PATH;
        for (int i = 0; i + 1 < path.size(); i++) {
            Vec3d a = path.get(i), b = path.get(i + 1);
            int alpha = 20 + 160 * i / Effects.TRAIL;
            quad(a.add(0, 0.1, 0), a.add(0, 0.8, 0), b.add(0, 0.8, 0), b.add(0, 0.1, 0), argb(alpha, Effects.color()));
        }
    }

    private static void rings(float f) {
        for (Effects.Ring r : Effects.RINGS) {
            double k = Math.min(1, (r.t + f) / Effects.WAVE);
            double radius = 0.2 + r.size * k;
            band(r.center, radius * 0.82, radius, argb((int) (210 * (1 - k)), r.color));
        }
    }

    // ---------- 3D-модель «шахеда» ----------

    private static void shahed(MinecraftClient mc, Effects.Drone d, float f) {
        double k = Math.min(1, (d.t + f) / Effects.FLIGHT);
        Vec3d pos = d.from.lerp(d.to, k);
        Vec3d fw = d.to.subtract(d.from).normalize();
        Vec3d side = fw.crossProduct(UP).normalize();
        Vec3d up = side.crossProduct(fw).normalize();
        Model m = new Model(pos, side, up, fw);
        int body = 0x9A9E96, wing = 0x878C84, dark = 0x3A3D3A;

        // фюзеляж: восьмигранник с острым носом
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4, b = (i + 1) * Math.PI / 4;
            double ax = Math.cos(a) * 0.22, ay = Math.sin(a) * 0.22, bx = Math.cos(b) * 0.22, by = Math.sin(b) * 0.22;
            m.face(ax, ay, 0.9, bx, by, 0.9, bx, by, -1.2, ax, ay, -1.2, body);
            m.face(ax, ay, 0.9, bx, by, 0.9, 0, 0, 1.6, 0, 0, 1.6, dark);
            m.face(ax, ay, -1.2, bx, by, -1.2, 0, 0, -1.4, 0, 0, -1.4, dark);
        }
        // треугольное крыло и вертикальные кили на концах
        for (int s = -1; s <= 1; s += 2) {
            double root = s * 0.18, tip = s * 1.7;
            m.face(root, 0.04, 0.95, tip, 0.02, -0.75, tip, 0.02, -1.2, root, 0.04, -1.2, wing);
            m.face(root, -0.04, 0.95, tip, -0.02, -0.75, tip, -0.02, -1.2, root, -0.04, -1.2, wing);
            m.face(root, 0.04, 0.95, tip, 0.02, -0.75, tip, -0.02, -0.75, root, -0.04, 0.95, dark);
            m.face(tip, 0.42, -0.95, tip, 0.42, -1.2, tip, -0.42, -1.2, tip, -0.42, -0.95, dark);
        }
        // винт
        double spin = (d.t + f) * 2.4;
        for (int i = 0; i < 2; i++) {
            double a = spin + i * Math.PI;
            double x = Math.cos(a) * 0.5, y = Math.sin(a) * 0.5, wx = -Math.sin(a) * 0.06, wy = Math.cos(a) * 0.06;
            m.face(0, 0, -1.42, x + wx, y + wy, -1.42, x - wx, y - wy, -1.42, 0, 0, -1.42, 0x202020);
        }
        // дальние грани рисуются первыми
        Vec3d eye = mc.player.getLerpedPos(f).add(0, 1.6, 0);
        m.faces.sort(Comparator.comparingDouble((Face face) -> -face.middle().squaredDistanceTo(eye)));
        for (Face face : m.faces) quad(face.a(), face.b(), face.c(), face.d(), face.color());
    }

    private static final class Model {
        final List<Face> faces = new ArrayList<>();
        private final Vec3d origin, side, up, forward;

        Model(Vec3d origin, Vec3d side, Vec3d up, Vec3d forward) {
            this.origin = origin;
            this.side = side;
            this.up = up;
            this.forward = forward;
        }

        private Vec3d at(double x, double y, double z) {
            return origin.add(side.multiply(x)).add(up.multiply(y)).add(forward.multiply(z));
        }

        void face(double x1, double y1, double z1, double x2, double y2, double z2,
                  double x3, double y3, double z3, double x4, double y4, double z4, int rgb) {
            Vec3d a = at(x1, y1, z1), b = at(x2, y2, z2), c = at(x3, y3, z3), d = at(x4, y4, z4);
            Vec3d normal = c.subtract(a).crossProduct(d.subtract(b)).normalize();
            double light = 0.55 + 0.45 * Math.abs(normal.dotProduct(LIGHT)); // объём за счёт освещения
            faces.add(new Face(a, b, c, d, argb(255, mix(0x000000, rgb, light))));
        }
    }
}
