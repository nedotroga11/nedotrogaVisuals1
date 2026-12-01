package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Всё объёмное рисование в мире, каждый кадр. */
public final class Render {
    private static final Vec3d LIGHT = new Vec3d(0.35, 0.85, 0.4).normalize();
    private static final Vec3d UP = new Vec3d(0, 1, 0);

    private record Face(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int color) {
        Vec3d middle() { return a.add(b).add(c).add(d).multiply(0.25); }
    }

    private static final Map<Entity, long[]> RANGE = new WeakHashMap<>();

    private Render() {}

    public static void frame() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return;
        float f = mc.getRenderTickCounter().getTickProgress(false);
        try (var scope = mc.worldRenderer.startDrawingGizmos()) {
            for (Effects.Hit hit : Effects.HITS) hitAura(hit, f);
            for (Effects.Kill kill : Effects.KILL_FX) killFx(kill, f);
            for (Effects.Slash slash : Effects.SLASHES) slash(mc, slash, f);
            for (Effects.Damage damage : Effects.DAMAGE) {
                if (damage.text != null && damage.entity.isAlive()) {
                    GizmoDrawing.entityLabel(damage.entity, damage.t / 5, damage.text, argb(255, 0xFF5050), 0.5f);
                }
            }
            for (Effects.Blast blast : Effects.BLASTS) blast(blast, f);
            Extra.frame(mc);
            Winter.frame(mc, f);
            Cosmetics.frame(mc, f);
            if (Config.I.blockOutline) blockOutline(mc);
            if (Config.I.gpsOn && Config.I.gpsBeacon) beacon(mc, f);
            if (Config.I.sky == 1 || Config.I.sky == 3) stars(mc, f);
            if (Config.I.hitRange && !ServerHelper.safe()) hitRange(mc, f);
            if (Config.I.hitbox && !ServerHelper.safe()) hitboxes(mc, f);
            if (Config.I.targetRing) targetRing(f);
            cosmetics(mc, f);
            trail();
            paws();
            rings(f);
            for (Effects.Drone d : Effects.DRONES) shahed(mc, d, f);
        }
    }

    static void quad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int argb) {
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
            if (me.squaredDistanceTo(e) > 32 * 32) continue;
            if (!me.canSee(e)) continue;
            Box box = e.getBoundingBox().offset(e.getLerpedPos(f).subtract(new Vec3d(e.getX(), e.getY(), e.getZ())));
            Vec3d nearest = new Vec3d(MathHelper.clamp(eye.x, box.minX, box.maxX),
                    MathHelper.clamp(eye.y, box.minY, box.maxY), MathHelper.clamp(eye.z, box.minZ, box.maxZ));
            boolean canHit = charged && eye.squaredDistanceTo(nearest) <= reach * reach;
            outline(box, canHit ? 0xFF22FF55 : 0xFFFFFFFF, canHit ? 0.025 : 0.012);
            if (canHit) GizmoDrawing.box(box, DrawStyle.filled(0x3022FF55));
        }
    }

    private static void outline(Box b, int color, double half) {
        double[] xs = {b.minX, b.maxX}, ys = {b.minY, b.maxY}, zs = {b.minZ, b.maxZ};
        for (double y : ys) for (double z : zs) beam(new Vec3d(b.minX, y, z), new Vec3d(b.maxX, y, z), half, color);
        for (double x : xs) for (double z : zs) beam(new Vec3d(x, b.minY, z), new Vec3d(x, b.maxY, z), half, color);
        for (double x : xs) for (double y : ys) beam(new Vec3d(x, y, b.minZ), new Vec3d(x, y, b.maxZ), half, color);
    }

    /** Брусок из двух перекрещенных полос. */
    static void beam(Vec3d a, Vec3d b, double half, int color) {
        Vec3d dir = b.subtract(a).normalize();
        Vec3d u = dir.crossProduct(Math.abs(dir.y) > 0.9 ? new Vec3d(1, 0, 0) : UP).normalize().multiply(half);
        Vec3d v = dir.crossProduct(u).normalize().multiply(half);
        quad(a.add(u), b.add(u), b.subtract(u), a.subtract(u), color);
        quad(a.add(v), b.add(v), b.subtract(v), a.subtract(v), color);
    }

    // ---------- подсветка блока и маяк GPS ----------

    private static void blockOutline(MinecraftClient mc) {
        if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        var shape = mc.world.getBlockState(hit.getBlockPos()).getOutlineShape(mc.world, hit.getBlockPos());
        if (shape.isEmpty()) return;
        Box box = shape.getBoundingBox().offset(hit.getBlockPos()).expand(0.004);
        outline(box, argb(255, Effects.color()), 0.008);
        GizmoDrawing.box(box, DrawStyle.filled(argb(40, Effects.color())));
    }

    private static void beacon(MinecraftClient mc, float f) {
        Vec3d me = mc.player.getLerpedPos(f);
        Vec3d to = new Vec3d(Config.I.gpsX + 0.5 - me.x, 0, Config.I.gpsZ + 0.5 - me.z);
        double far = to.length();
        if (far < 2) return;
        Vec3d at = me.add(to.multiply(Math.min(far, 96) / far)); // далёкую точку показываем на краю видимости
        int rgb = Effects.palette(Config.I.gpsColor);
        beam(at.add(0, -20, 0), at.add(0, 60, 0), 0.12, argb(190, rgb));
        beam(at.add(0, -20, 0), at.add(0, 60, 0), 0.4, argb(55, rgb));
    }

    // ---------- круг радиуса удара ----------

    /** Зелёный круг: в радиусе есть цель. Красный: цели нет. */
    private static void hitRange(MinecraftClient mc, float f) {
        for (var player : mc.world.getPlayers()) {
            if (player.isInvisible() || player.isSpectator() || !player.isAlive()) continue;
            if (player != mc.player && (mc.player.squaredDistanceTo(player) > 32 * 32 || !mc.player.canSee(player))) continue;
            double reach = player.getEntityInteractionRange();
            long[] cached = RANGE.computeIfAbsent(player, key -> new long[]{-100, 0});
            if (Effects.age - cached[0] >= 3 || Effects.age < cached[0]) { // ищем цель раз в 3 тика
                cached[0] = Effects.age;
                cached[1] = hasTarget(mc, player, reach) ? 1 : 0;
            }
            boolean found = cached[1] == 1;
            band(player.getLerpedPos(f).add(0, 0.05, 0), reach - 0.07, reach, found ? 0xC022FF55 : 0xC0FF3030);
        }
    }

    private static boolean hasTarget(MinecraftClient mc, Entity player, double reach) {
        Vec3d eye = player.getEyePos();
        for (Entity e : mc.world.getEntities()) {
            if (e == player || !(e instanceof LivingEntity) || !e.isAlive() || e.isInvisible()) continue;
            Box b = e.getBoundingBox();
            Vec3d near = new Vec3d(MathHelper.clamp(eye.x, b.minX, b.maxX),
                    MathHelper.clamp(eye.y, b.minY, b.maxY), MathHelper.clamp(eye.z, b.minZ, b.maxZ));
            if (eye.squaredDistanceTo(near) <= reach * reach) return true;
        }
        return false;
    }

    private static void stars(MinecraftClient mc, float f) {
        double radius = Math.max(64, mc.options.getViewDistance().getValue() * 16 * 0.85) * 0.98;
        Vec3d center = mc.player.getLerpedPos(f).add(0, 1.6, 0);
        for (int i = 0; i < 220; i++) {
            double a = i * 2.39996, e = Math.asin(0.12 + 0.86 * ((i * 37 % 220) / 220.0));
            double twinkle = (Math.sin((Effects.age + f) * 0.08 + i) + 1) / 2;
            Vec3d at = center.add(Math.cos(a) * Math.cos(e) * radius, Math.sin(e) * radius, Math.sin(a) * Math.cos(e) * radius);
            GizmoDrawing.point(at, argb(110 + (int) (145 * twinkle), 0xFFFFFF), i % 9 == 0 ? 4f : 2f);
        }
    }

    // ---------- косметика ----------

    private static void targetRing(float f) {
        Entity e = Effects.lastTarget;
        if (e == null) return;
        double time = (Effects.age + f) * 0.15;
        Vec3d base = e.getLerpedPos(f);
        double radius = e.getBoundingBox().getLengthX() * 0.8;
        if (Config.I.ghostTarget) { // три светящихся «призрака» кружат вокруг цели
            for (int ghost = 0; ghost < 3; ghost++) {
                for (int i = 0; i < 14; i++) {
                    double a = time * 1.6 + ghost * Math.PI * 2 / 3 - i * 0.14;
                    double h = e.getHeight() * (0.5 + Math.sin(a * 0.7 + ghost) * 0.35);
                    GizmoDrawing.point(around(base.add(0, h, 0), a, radius + 0.15),
                            argb(240 - i * 16, Effects.color()), 9f - i * 0.5f);
                }
            }
            return;
        }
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
            Vec3d top = brim.add(0, c.hatHeight / 100.0, 0);
            double radius = c.hatRadius / 100.0;
            int sides = MathHelper.clamp(c.hatSides, 3, 48);
            for (int i = 0; i < sides; i++) {
                double a = i * Math.PI * 2 / sides, b = (i + 1) * Math.PI * 2 / sides;
                int shade = mix(color, 0xFFFFFF, (Math.sin(a * 2 + time * 0.12) + 1) / 3);
                quad(around(brim, a, radius), around(brim, b, radius), top, top, argb(c.hatAlpha, shade));
                GizmoDrawing.line(around(brim, a, radius), around(brim, b, radius), argb(255, shade), 2.5f);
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
                if (Math.floorMod(c.capePattern, 7) == 6) {
                    logoStrip(i, left[i], rights[i], left[i + 1], rights[i + 1], color);
                } else for (int col = 0; col < 8; col++) {
                    quad(left[i].lerp(rights[i], col / 8.0), left[i].lerp(rights[i], (col + 1) / 8.0),
                            left[i + 1].lerp(rights[i + 1], (col + 1) / 8.0), left[i + 1].lerp(rights[i + 1], col / 8.0),
                            argb(240, capeColor(i, col, color, time)));
                }
                GizmoDrawing.line(left[i], left[i + 1], argb(255, 0xFFFFFF), 2f);
                GizmoDrawing.line(rights[i], rights[i + 1], argb(255, 0xFFFFFF), 2f);
            }
            GizmoDrawing.line(left[9], rights[9], argb(255, 0xFFFFFF), 2f);
        }
        furry(p, base, forward, right, color, time, f);
        if (c.wings) wings(base.add(0, p.getHeight() * 0.7, 0).add(forward.multiply(-0.18)), forward, right, color, time);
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

    private static int capeColor(int row, int col, int color, double time) {
        int dark = 0x101020, white = 0xFFFFFF;
        return switch (Math.floorMod(Config.I.capePattern, 7)) {
            case 1 -> col % 3 == 1 ? white : color;                                   // полосы
            case 2 -> (row + col) % 2 == 0 ? color : dark;                            // шахматы
            case 3 -> mix(dark, color, (Math.sin(row * 0.9 + col * 0.5 - time * 0.2) + 1) / 2); // волны
            case 4 -> Math.floorMod(row + Math.abs(col % 4 - 2), 3) == 0 ? white : color; // зигзаг
            case 5 -> Math.floorMod(row * 5 + col * 3, 11) == 0 ? white : dark;       // звёзды
            default -> mix(color, dark, row / 11.0);                                  // градиент
        };
    }

    // логотип Nedotroga: корона из шипов, буквы NV и ромб
    private static final String[] LOGO = {
            "............",
            ".*...**...*.",
            ".**..**..**.",
            ".***.**.***.",
            ".**********.",
            "............",
            "#...#..#...#",
            "##..#..#...#",
            "##..#..#...#",
            "#.#.#..#...#",
            "#..##...#.#.",
            "#..##...#.#.",
            "#...#....#..",
            "............",
            ".....**.....",
            "....****....",
            ".....**.....",
            "............"};

    /** Один из девяти отрезков плаща: 2 ряда по 12 пикселей. */
    private static void logoStrip(int segment, Vec3d topLeft, Vec3d topRight, Vec3d lowLeft, Vec3d lowRight, int color) {
        for (int half = 0; half < 2; half++) {
            Vec3d a = topLeft.lerp(lowLeft, half / 2.0), b = topRight.lerp(lowRight, half / 2.0);
            Vec3d d = topLeft.lerp(lowLeft, (half + 1) / 2.0), e = topRight.lerp(lowRight, (half + 1) / 2.0);
            String row = LOGO[segment * 2 + half];
            for (int col = 0; col < 12; col++) {
                int rgb = switch (row.charAt(col)) {
                    case '#' -> 0xFFFFFF;
                    case '*' -> color;
                    default -> 0x14141C;
                };
                quad(a.lerp(b, col / 12.0), a.lerp(b, (col + 1) / 12.0), d.lerp(e, (col + 1) / 12.0), d.lerp(e, col / 12.0),
                        argb(245, rgb));
            }
        }
    }

    /** Крылья из перьев, плавно машут. */
    private static void wings(Vec3d root, Vec3d forward, Vec3d right, int color, double time) {
        double flap = Math.sin(time * 0.18) * 0.35;
        for (int s = -1; s <= 1; s += 2) {
            Vec3d out = right.multiply(s * Math.cos(flap)).add(forward.multiply(-0.35 - Math.sin(flap) * 0.5)).normalize();
            Vec3d start = root.add(right.multiply(s * 0.08));
            Vec3d elbow = start.add(out.multiply(0.55)).add(0, 0.35, 0);
            Vec3d tip = start.add(out.multiply(1.25)).add(0, 0.2, 0);
            for (int i = 0; i < 9; i++) {
                double k = i / 9.0, n = (i + 1) / 9.0;
                Vec3d a = k < 0.5 ? start.lerp(elbow, k * 2) : elbow.lerp(tip, k * 2 - 1);
                Vec3d b = n <= 0.5 ? start.lerp(elbow, n * 2) : elbow.lerp(tip, n * 2 - 1);
                double length = 0.4 + Math.sin(k * Math.PI * 0.8) * 0.35 + k * 0.2;
                Vec3d end = a.lerp(b, 0.7).add(out.multiply(k * 0.25)).add(0, -length, 0);
                int shade = mix(color, 0xFFFFFF, k * 0.7);
                quad(a, b, end, end, argb(210, shade));
                GizmoDrawing.line(a, end, argb(255, 0xFFFFFF), 1.5f);
            }
            beam(start, elbow, 0.025, argb(255, color));
            beam(elbow, tip, 0.018, argb(255, color));
        }
    }

    // ---------- ауры при ударе ----------

    private static void hitAura(Effects.Hit hit, float f) {
        Entity e = hit.entity;
        double k = Math.min(1, (hit.t + f) / Effects.HIT);
        Vec3d base = e.getLerpedPos(f);
        double r = e.getBoundingBox().getLengthX() * 0.8, h = e.getHeight();
        int color = Effects.color(), alpha = (int) (230 * (1 - k));
        if (hit.style == 1) { // три кольца разлетаются
            for (int i = 0; i < 3; i++) {
                double size = r + k * (0.5 + i * 0.25);
                band(base.add(0, h * (0.2 + i * 0.3), 0), size, size + 0.07, argb(alpha, color));
            }
        } else if (hit.style == 2) { // двойная спираль вверх
            for (int s = 0; s < 2; s++) {
                for (int i = 0; i < 18; i++) {
                    double u = i / 18.0, v = (i + 1) / 18.0;
                    double a = u * Math.PI * 3 + s * Math.PI + k * 6, b = v * Math.PI * 3 + s * Math.PI + k * 6;
                    beam(around(base.add(0, u * h * (0.4 + k), 0), a, r), around(base.add(0, v * h * (0.4 + k), 0), b, r),
                            0.025, argb(alpha, mix(color, 0xFFFFFF, u)));
                }
            }
        } else if (hit.style == 4) { // призраки кружат и поднимаются
            for (int ghost = 0; ghost < 3; ghost++) {
                for (int i = 0; i < 12; i++) {
                    double a = k * 8 + ghost * Math.PI * 2 / 3 - i * 0.16;
                    double y = h * (0.15 + k * 0.8) - i * 0.03;
                    GizmoDrawing.point(around(base.add(0, y, 0), a, r + 0.2),
                            argb(Math.max(8, alpha - i * 18), mix(color, 0xFFFFFF, 0.5)), 12f - i * 0.8f);
                }
            }
        } else if (hit.style == 5) { // комета проносится по дуге
            for (int i = 0; i < 16; i++) {
                double u = Math.max(0, k - i * 0.025);
                Vec3d at = around(base.add(0, h * (1.4 - u * 1.2), 0), u * Math.PI * 3, r + 0.6 - u * 0.5);
                GizmoDrawing.point(at, argb(Math.max(8, 255 - i * 15), mix(0xFFFFFF, color, i / 15.0)), 16f - i * 0.9f);
            }
        } else if (hit.style == 6) { // электрические разряды
            java.util.Random random = new java.util.Random((long) hit.t * 31 + e.getId());
            for (int n = 0; n < 5; n++) {
                Vec3d last = around(base.add(0, random.nextDouble() * h, 0), random.nextDouble() * 6.28, r);
                for (int i = 0; i < 4; i++) {
                    Vec3d next = last.add(random.nextGaussian() * 0.22, random.nextGaussian() * 0.22, random.nextGaussian() * 0.22);
                    GizmoDrawing.line(last, next, argb(alpha, mix(color, 0xFFFFFF, 0.6)), 3f);
                    last = next;
                }
            }
        } else if (hit.style == 7) { // расширяющаяся сфера
            sphere(base.add(0, h / 2, 0), r + k * 1.1, argb(alpha / 3, color));
        } else { // звезда из лучей
            Vec3d center = base.add(0, h / 2, 0);
            for (int i = 0; i < 14; i++) {
                double y = 1 - 2 * (i + 0.5) / 14, flat = Math.sqrt(1 - y * y), a = i * 2.39996;
                Vec3d dir = new Vec3d(Math.cos(a) * flat, y, Math.sin(a) * flat);
                beam(center.add(dir.multiply(r + k)), center.add(dir.multiply(r + k * 1.8 + 0.35)),
                        0.03 * (1 - k) + 0.008, argb(alpha, mix(color, 0xFFFFFF, 0.4)));
            }
        }
    }

    // ---------- другие эффекты убийства ----------

    /** 1 молния, 2 метеор, 3 чёрная дыра, 4 душа. */
    private static void killFx(Effects.Kill kill, float f) {
        double t = kill.t + f, k = Math.min(1, t / Effects.KILL);
        Vec3d c = kill.center;
        if (kill.style == 1) {
            if (t > 18) return;
            java.util.Random random = new java.util.Random(kill.seed + kill.t / 3);
            for (int bolt = 0; bolt < 3; bolt++) {
                Vec3d last = c.add(random.nextGaussian() * 3, 16, random.nextGaussian() * 3);
                for (int i = 1; i <= 10; i++) {
                    Vec3d next = i == 10 ? c : last.lerp(c, 1.0 / (11 - i))
                            .add(random.nextGaussian() * 0.5, 0, random.nextGaussian() * 0.5);
                    beam(last, next, 0.09, argb(120, 0x7AB8FF));
                    beam(last, next, 0.035, argb(255, 0xFFFFFF));
                    last = next;
                }
            }
            band(c, t * 0.18, t * 0.18 + 0.2, argb((int) (220 * (1 - t / 18)), 0xAFD8FF));
        } else if (kill.style == 2) {
            if (t >= 24) return;
            Vec3d from = c.add(7, 16, 5);
            Vec3d at = from.lerp(c, t / 24);
            sphere(at, 0.55, argb(255, 0x4A2A1E));
            sphere(at, 0.8, argb(110, 0xFF7A1E));
            Vec3d back = from.subtract(c).normalize();
            for (int i = 1; i <= 12; i++) {
                GizmoDrawing.point(at.add(back.multiply(i * 0.45)), argb(255 - i * 18, i < 4 ? 0xFFE070 : 0xFF6A1E), 26f - i * 1.7f);
            }
        } else if (kill.style == 3) {
            double size = k < 0.8 ? Math.min(1, k * 4) : (1 - k) * 5;
            sphere(c, 0.55 * size, argb(255, 0x050008));
            sphere(c, 0.7 * size, argb(90, 0x7A20FF));
            for (int ring = 0; ring < 3; ring++) {
                for (int i = 0; i < 40; i++) {
                    double a = i * Math.PI / 20 + t * (0.25 + ring * 0.08), radius = (1.0 + ring * 0.45) * size;
                    Vec3d at = c.add(Math.cos(a) * radius, Math.sin(a) * radius * 0.25 * (ring - 1), Math.sin(a) * radius);
                    GizmoDrawing.point(at, argb(i * 6, mix(0xFF8A30, 0xB060FF, ring / 2.0)), 7f);
                }
            }
        } else if (kill.style == 4) {
            soul(c, t, k, kill.seed);
        }
    }

    /** Полупрозрачный человеческий силуэт, который отрывается от тела и растворяется. */
    private static void soul(Vec3d c, double t, double k, long seed) {
        double appear = Math.min(1, k * 6), fade = appear * Math.pow(1 - k, 0.8);
        double lift = k * k * 3.2 + k * 0.4, sway = Math.sin(t * 0.14) * 0.12;
        Vec3d feet = c.add(sway, -0.9 + lift, Math.cos(t * 0.11) * 0.08);
        Vec3d hip = feet.add(0, 0.75, 0), neck = feet.add(-sway * 0.4, 1.42, 0), head = neck.add(0, 0.24, 0);
        Vec3d side = new Vec3d(Math.cos((seed % 628) / 100.0), 0, Math.sin((seed % 628) / 100.0));
        for (int layer = 0; layer < 2; layer++) { // плотная середина и мягкое свечение
            double size = layer == 0 ? 1 : 1.7;
            int color = argb((int) ((layer == 0 ? 130 : 40) * fade), layer == 0 ? 0xE8FBFF : 0x8FD8FF);
            sphere(head, 0.17 * size, color);
            beam(hip, neck, 0.17 * size, color);
            for (int s = -1; s <= 1; s += 2) {
                Vec3d shoulder = neck.add(side.multiply(s * 0.22)).add(0, -0.08, 0);
                Vec3d elbow = shoulder.add(side.multiply(s * (0.16 + k * 0.2))).add(0, -0.3 + k * 0.35, 0);
                Vec3d hand = elbow.add(side.multiply(s * 0.1)).add(0, -0.26 + k * 0.5, 0);
                beam(shoulder, elbow, 0.065 * size, color);
                beam(elbow, hand, 0.05 * size, color);
                // ноги тают в дымку
                Vec3d knee = hip.add(side.multiply(s * 0.11)).add(0, -0.38, 0);
                Vec3d end = knee.add(Math.sin(t * 0.3 + s) * 0.12, -0.38, Math.cos(t * 0.25 + s) * 0.08);
                beam(hip.add(side.multiply(s * 0.09)), knee, 0.08 * size * (1 - k * 0.4), color);
                beam(knee, end, 0.05 * size * (1 - k * 0.7), color);
            }
        }
        for (int i = 0; i < 45; i++) { // светящиеся клочья, тянущиеся вниз
            double phase = (i * 0.137 + t * 0.025) % 1.0, angle = i * 2.4 + t * 0.09;
            double radius = 0.12 + phase * 0.35;
            Vec3d at = neck.add(Math.cos(angle) * radius, -phase * 1.9, Math.sin(angle) * radius);
            GizmoDrawing.point(at, argb(Math.max(8, (int) (200 * fade * (1 - phase))), 0xCFF4FF), (float) (7 - phase * 5));
        }
    }

    // ---------- след взмаха ----------

    private static void slash(MinecraftClient mc, Effects.Slash slash, float f) {
        var p = mc.player;
        double k = Math.min(1, (slash.t + f) / Effects.SLASH);
        Vec3d look = p.getRotationVec(f);
        Vec3d side = look.crossProduct(UP);
        side = side.lengthSquared() < 0.001 ? new Vec3d(1, 0, 0) : side.normalize();
        if (slash.mirrored) side = side.multiply(-1);
        Vec3d up = side.crossProduct(look).normalize();
        if (up.y < 0) up = up.multiply(-1);
        Vec3d center = p.getLerpedPos(f).add(0, p.getEyePos().y - p.getY() - 0.15, 0).add(look.multiply(1.6));
        for (int i = 0; i < 20; i++) {
            double u = i / 20.0, v = (i + 1) / 20.0;
            if (u > k * 1.8) break;
            double a = -1.3 + u * 2.6, b = -1.3 + v * 2.6;
            Vec3d outerA = center.add(side.multiply(Math.sin(a) * 1.1)).add(up.multiply(Math.sin(a) * 0.45)).add(look.multiply(Math.cos(a) * 0.5));
            Vec3d outerB = center.add(side.multiply(Math.sin(b) * 1.1)).add(up.multiply(Math.sin(b) * 0.45)).add(look.multiply(Math.cos(b) * 0.5));
            double wa = Math.sin(u * Math.PI) * 0.16, wb = Math.sin(v * Math.PI) * 0.16;
            int alpha = (int) (200 * (1 - k) * (0.3 + u * 0.7));
            quad(outerA, outerB, outerB.add(up.multiply(-wb)), outerA.add(up.multiply(-wa)), argb(alpha, mix(Effects.color(), 0xFFFFFF, u * 0.7)));
        }
    }

    // ---------- взрыв ----------

    static void sphere(Vec3d center, double radius, int color) {
        for (int i = 0; i < 8; i++) {
            double lat1 = -Math.PI / 2 + i * Math.PI / 8, lat2 = lat1 + Math.PI / 8;
            Vec3d low = center.add(0, Math.sin(lat1) * radius, 0), high = center.add(0, Math.sin(lat2) * radius, 0);
            for (int j = 0; j < 12; j++) {
                double a = j * Math.PI / 6, b = a + Math.PI / 6;
                quad(around(low, a, Math.cos(lat1) * radius), around(low, b, Math.cos(lat1) * radius),
                        around(high, b, Math.cos(lat2) * radius), around(high, a, Math.cos(lat2) * radius), color);
            }
        }
    }

    private static void blast(Effects.Blast blast, float f) {
        double t = blast.t + f, k = Math.min(1, t / Effects.BLAST);
        Vec3d c = blast.center;
        double grow = 1 - Math.pow(1 - Math.min(1, k * 2.2), 3);
        double fade = Math.max(0, 1 - k * 1.7);
        if (fade > 0) { // огненный шар в три слоя
            sphere(c, 0.4 + grow * 1.4, argb((int) (230 * fade), 0xFFF3B0));
            sphere(c, 0.6 + grow * 2.4, argb((int) (150 * fade), 0xFF8A1E));
            sphere(c, 0.8 + grow * 3.4, argb((int) (80 * fade), 0xD8341A));
            beam(c, c.add(0, 4 + grow * 14, 0), 0.5 * fade, argb((int) (160 * fade), 0xFFD070));
        }
        for (int i = 0; i < 3; i++) { // ударные волны
            double w = k * 1.6 - i * 0.18;
            if (w <= 0 || w >= 1) continue;
            double radius = w * (9 + i * 2);
            band(c.add(0, i * 0.4 - 0.4, 0), radius * 0.86, radius, argb((int) (200 * (1 - w)), i == 1 ? 0xFFFFFF : 0xFF9A30));
        }
        for (int i = 0; i < blast.debris.length; i++) { // горящие обломки
            Vec3d v = blast.debris[i];
            Vec3d now = c.add(v.multiply(t * 0.8)).add(0, -0.012 * t * t, 0);
            Vec3d before = c.add(v.multiply((t - 1.5) * 0.8)).add(0, -0.012 * (t - 1.5) * (t - 1.5), 0);
            beam(before, now, 0.09 * (1 - k) + 0.02, argb(255, i % 3 == 0 ? 0xFFD23D : i % 3 == 1 ? 0xFF6A1E : 0x3A3030));
        }
    }

    // ---------- фурри ----------

    private static void furry(LivingEntity p, Vec3d base, Vec3d forward, Vec3d right, int color, double time, float f) {
        Config c = Config.I;
        double scale = p.getHeight() / 1.8; // чтобы всё опускалось при приседании
        int ears = Math.floorMod(c.ears, 5), tail = Math.floorMod(c.tail, 5);
        if (ears != 0 || c.whiskers) {
            double yaw = Math.toRadians(MathHelper.lerpAngleDegrees(f, p.lastHeadYaw, p.headYaw));
            double pitch = Math.toRadians(p.getPitch(f));
            Vec3d side = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
            Vec3d look = new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
            Vec3d up = side.crossProduct(look).normalize();
            if (up.y < 0) up = up.multiply(-1);
            Vec3d neck = base.add(0, 1.4 * scale, 0);
            if (ears != 0) ears(ears, neck.add(up.multiply(0.47)), side, up, look, color);
            if (c.whiskers) {
                Vec3d nose = neck.add(up.multiply(0.15)).add(look.multiply(0.27));
                quad(nose.add(side.multiply(-0.035)), nose.add(side.multiply(0.035)),
                        nose.add(up.multiply(-0.04)), nose.add(up.multiply(-0.04)), argb(255, 0xFF7FA0));
                for (int s = -1; s <= 1; s += 2) {
                    for (int i = -1; i <= 1; i++) {
                        Vec3d start = nose.add(side.multiply(s * 0.07)).add(up.multiply(i * 0.025));
                        GizmoDrawing.line(start, start.add(side.multiply(s * 0.27)).add(up.multiply(i * 0.06)), argb(255, 0xFFFFFF), 1.5f);
                    }
                }
            }
        }
        if (tail != 0) tail(tail, base.add(0, 0.76 * scale, 0).add(forward.multiply(-0.15)), forward, right, color, time);
    }

    /** 1 кошачьи, 2 лисьи, 3 заячьи, 4 волчьи. */
    private static void ears(int type, Vec3d top, Vec3d side, Vec3d up, Vec3d look, int color) {
        double width = type == 3 ? 0.1 : type == 2 ? 0.2 : 0.16;
        double height = type == 3 ? 0.46 : type == 2 ? 0.27 : type == 4 ? 0.24 : 0.18;
        int tipColor = type == 2 ? 0x201818 : type == 4 ? mix(color, 0x000000, 0.5) : color;
        for (int s = -1; s <= 1; s += 2) {
            Vec3d mid = top.add(side.multiply(s * 0.15));
            Vec3d left = mid.add(side.multiply(-width / 2)), right = mid.add(side.multiply(width / 2));
            Vec3d tip = mid.add(up.multiply(height)).add(side.multiply(s * (type == 3 ? 0.04 : 0.07)));
            Vec3d back = mid.add(look.multiply(-0.09));
            Vec3d half1 = left.lerp(tip, 0.65), half2 = right.lerp(tip, 0.65);
            // перед и бока уха
            quad(left, right, half2, half1, argb(255, color));
            quad(half1, half2, tip, tip, argb(255, tipColor));
            quad(left, back, tip, tip, argb(255, mix(color, 0x000000, 0.25)));
            quad(right, back, tip, tip, argb(255, mix(color, 0x000000, 0.25)));
            // розовая серединка
            Vec3d lift = look.multiply(0.008);
            quad(left.lerp(right, 0.22).add(lift), left.lerp(right, 0.78).add(lift),
                    mid.lerp(tip, 0.68).add(lift), mid.lerp(tip, 0.68).add(lift), argb(255, 0xFFB0C4));
        }
    }

    /** 1 кошачий, 2 лисий, 3 волчий, 4 заячий. */
    private static void tail(int type, Vec3d root, Vec3d forward, Vec3d right, int color, double time) {
        if (type == 4) {
            sphere(root.add(forward.multiply(-0.12)), 0.14, argb(255, mix(color, 0xFFFFFF, 0.75)));
            return;
        }
        int parts = 12;
        Vec3d[] points = new Vec3d[parts + 1];
        double[] radius = new double[parts + 1];
        for (int i = 0; i <= parts; i++) {
            double k = i / (double) parts;
            double sway = Math.sin(time * 0.16 - k * 2.4) * 0.28 * k;
            double lift = type == 1 ? -0.35 * k + 0.85 * k * k : -0.5 * k + 0.4 * k * k;
            points[i] = root.add(forward.multiply(-k * (type == 1 ? 0.65 : 0.85))).add(right.multiply(sway)).add(0, lift, 0);
            radius[i] = type == 1 ? 0.045 : 0.05 + Math.sin(Math.min(1, k * 1.08) * Math.PI) * (type == 2 ? 0.16 : 0.12);
        }
        for (int i = 0; i < parts; i++) {
            boolean tip = i >= parts - 3;
            int base = type == 2 && tip ? 0xFFFFFF : type == 3 && tip ? mix(color, 0xFFFFFF, 0.6)
                    : type == 1 && i % 3 == 2 ? mix(color, 0x000000, 0.3) : color;
            for (int j = 0; j < 8; j++) {
                double a = j * Math.PI / 4, b = a + Math.PI / 4;
                int shade = mix(base, 0x000000, 0.35 * (1 - (Math.sin(a + Math.PI / 8) + 1) / 2));
                quad(ringPoint(points[i], right, radius[i], a), ringPoint(points[i], right, radius[i], b),
                        ringPoint(points[i + 1], right, radius[i + 1], b), ringPoint(points[i + 1], right, radius[i + 1], a),
                        argb(255, shade));
            }
        }
    }

    private static Vec3d ringPoint(Vec3d center, Vec3d right, double radius, double angle) {
        return center.add(right.multiply(Math.cos(angle) * radius)).add(0, Math.sin(angle) * radius, 0);
    }

    private static void paws() {
        for (Effects.Paw paw : Effects.PAWS) {
            int color = argb(220 * (60 - paw.t) / 60, Effects.color());
            Vec3d side = new Vec3d(-paw.forward.z, 0, paw.forward.x);
            band(paw.center, 0, 0.09, color); // подушечка
            for (int i = -1; i <= 1; i++) { // пальчики
                band(paw.center.add(paw.forward.multiply(i == 0 ? 0.16 : 0.13)).add(side.multiply(i * 0.09)), 0, 0.038, color);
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
