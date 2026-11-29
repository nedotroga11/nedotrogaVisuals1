package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Все эффекты видны только вам: на сервер ничего не отправляется. */
public final class Effects {
    public static final int[] COLORS = {0x3D8BFF, 0xFF3D6E, 0x6CFF8F, 0xFFD23D, 0xB46CFF, 0xFFFFFF};
    private static final Random RANDOM = new Random();
    private static final Map<Entity, Integer> ATTACKED = new HashMap<>();
    private static final List<Drone> DRONES = new ArrayList<>();
    private static final int FLIGHT = 24;
    private static int age;
    private static Object lastWorld;

    private static final class Drone {
        final Vec3d from, to;
        int t;
        Drone(Vec3d from, Vec3d to) { this.from = from; this.to = to; }
    }

    private Effects() {}

    public static void attacked(Entity e) {
        if (e instanceof LivingEntity) ATTACKED.put(e, 100); // следим 5 секунд после удара
    }

    public static void tick(MinecraftClient mc) {
        if (lastWorld != mc.world) {
            ATTACKED.clear();
            DRONES.clear();
            lastWorld = mc.world;
        }
        if (mc.isPaused()) return;
        age++;
        kills(mc);
        drones(mc);
        weather(mc);
        cosmetics(mc);
        hitboxes(mc);
    }

    private static void particle(MinecraftClient mc, ParticleEffect type, Vec3d p, double vx, double vy, double vz) {
        mc.world.addParticleClient(type, true, true, p.x, p.y, p.z, vx, vy, vz);
    }

    private static void kills(MinecraftClient mc) {
        var it = ATTACKED.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            Entity e = entry.getKey();
            if (e instanceof LivingEntity living && living.isDead()) {
                if (Config.I.killEffect) {
                    Vec3d target = new Vec3d(e.getX(), e.getY() + e.getHeight() / 2, e.getZ());
                    double a = RANDOM.nextDouble() * Math.PI * 2;
                    DRONES.add(new Drone(target.add(Math.cos(a) * 18, 12, Math.sin(a) * 18), target));
                    sound(mc, target, SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 2f, 0.5f);
                }
                it.remove();
            } else if (entry.getValue() <= 1 || e.isRemoved()) {
                it.remove();
            } else {
                entry.setValue(entry.getValue() - 1);
            }
        }
    }

    /** «Шахед»: треугольное крыло из частиц, пикирует в цель и взрывается. */
    private static void drones(MinecraftClient mc) {
        var it = DRONES.iterator();
        ParticleEffect body = new DustParticleEffect(0x8A8F99, 1.1f);
        while (it.hasNext()) {
            Drone d = it.next();
            d.t++;
            if (d.t >= FLIGHT) {
                explode(mc, d.to);
                it.remove();
                continue;
            }
            Vec3d pos = d.from.lerp(d.to, d.t / (double) FLIGHT);
            Vec3d forward = d.to.subtract(d.from).normalize();
            Vec3d side = forward.crossProduct(new Vec3d(0, 1, 0)).normalize();
            Vec3d up = side.crossProduct(forward).normalize();
            Vec3d nose = pos.add(forward.multiply(1.3));
            Vec3d tail = pos.subtract(forward.multiply(0.9));
            Vec3d left = tail.add(side.multiply(1.4));
            Vec3d right = tail.subtract(side.multiply(1.4));
            line(mc, body, nose, left);
            line(mc, body, nose, right);
            line(mc, body, left, right);
            line(mc, body, nose, tail);
            line(mc, body, left, left.add(up.multiply(0.4)));
            line(mc, body, right, right.add(up.multiply(0.4)));
            particle(mc, ParticleTypes.FLAME, tail, 0, 0, 0);
            particle(mc, ParticleTypes.CAMPFIRE_COSY_SMOKE, tail, 0, 0.01, 0);
        }
    }

    private static void line(MinecraftClient mc, ParticleEffect type, Vec3d a, Vec3d b) {
        for (int i = 0; i <= 7; i++) particle(mc, type, a.lerp(b, i / 7.0), 0, 0, 0);
    }

    private static void explode(MinecraftClient mc, Vec3d p) {
        particle(mc, ParticleTypes.EXPLOSION_EMITTER, p, 0, 0, 0);
        // от себя: огненная ударная волна, восходящая «душа» и разноцветный салют
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI * 2 / 48;
            particle(mc, ParticleTypes.FLAME, p, Math.cos(a) * 0.45, 0.02, Math.sin(a) * 0.45);
        }
        for (int i = 0; i < 20; i++) {
            particle(mc, ParticleTypes.SOUL_FIRE_FLAME, p.add(Math.cos(i * 0.7) * 0.5, i * 0.18, Math.sin(i * 0.7) * 0.5), 0, 0.05, 0);
        }
        for (int i = 0; i < 40; i++) {
            particle(mc, ParticleTypes.FIREWORK, p, RANDOM.nextGaussian() * 0.15, RANDOM.nextGaussian() * 0.15, RANDOM.nextGaussian() * 0.15);
        }
        sound(mc, p, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 3f, 0.9f);
    }

    private static void sound(MinecraftClient mc, Vec3d p, net.minecraft.sound.SoundEvent s, float volume, float pitch) {
        mc.world.playSoundClient(p.x, p.y, p.z, s, SoundCategory.PLAYERS, volume, pitch, false);
    }

    private static void weather(MinecraftClient mc) {
        int mode = Config.I.weather;
        if (mode == 0) return;
        mc.world.setRainGradient(mode == 2 || mode == 3 ? 1f : 0f);
        mc.world.setThunderGradient(mode == 3 ? 1f : 0f);
        var p = mc.player;
        if (mode == 3 && RANDOM.nextInt(160) == 0) {
            mc.world.setLightningTicksLeft(2); // вспышка неба
            sound(mc, new Vec3d(p.getX(), p.getY(), p.getZ()), SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 0.8f);
        }
        if (mode == 4) {
            for (int i = 0; i < 25; i++) {
                Vec3d at = new Vec3d(p.getX() + RANDOM.nextDouble() * 24 - 12, p.getY() + 3 + RANDOM.nextDouble() * 7,
                        p.getZ() + RANDOM.nextDouble() * 24 - 12);
                mc.world.addParticleClient(ParticleTypes.SNOWFLAKE, false, false, at.x, at.y, at.z, 0, -0.08, 0);
            }
        }
    }

    private static void cosmetics(MinecraftClient mc) {
        Config c = Config.I;
        var p = mc.player;
        if (p.isInvisible() || p.isSpectator()) return;
        ParticleEffect dust = new DustParticleEffect(COLORS[Math.floorMod(c.cosmeticColor, COLORS.length)], 0.6f);
        Vec3d base = new Vec3d(p.getX(), p.getY(), p.getZ());
        double yaw = Math.toRadians(p.bodyYaw);
        Vec3d forward = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3d right = new Vec3d(-forward.z, 0, forward.x);
        boolean thirdPerson = !mc.options.getPerspective().isFirstPerson();

        // шапка, плащ и аура видны в виде от третьего лица (F5)
        if (thirdPerson && age % 2 == 0) {
            if (c.hat) { // конусная шляпа
                for (int ring = 0; ring < 3; ring++) {
                    double radius = 0.5 - ring * 0.18;
                    for (int i = 0; i < 12; i++) {
                        double a = i * Math.PI / 6 + age * 0.05;
                        particle(mc, dust, base.add(Math.cos(a) * radius, p.getHeight() + 0.1 + ring * 0.15, Math.sin(a) * radius), 0, 0, 0);
                    }
                }
            }
            if (c.cape) {
                for (int row = 0; row < 7; row++) {
                    for (int col = -2; col <= 2; col++) {
                        double wave = Math.sin(age * 0.25 + row * 0.7) * 0.03 * row;
                        Vec3d at = base.add(forward.multiply(-0.28 - row * 0.04 - wave))
                                .add(right.multiply(col * 0.12)).add(0, p.getHeight() * 0.75 - row * 0.13, 0);
                        particle(mc, dust, at, 0, 0, 0);
                    }
                }
            }
            if (c.aura && !p.getMainHandStack().isEmpty()) {
                Vec3d hand = base.add(right.multiply(0.4)).add(forward.multiply(0.35)).add(0, 0.9, 0);
                for (int i = 0; i < 4; i++) {
                    particle(mc, ParticleTypes.ELECTRIC_SPARK, hand.add(forward.multiply(i * 0.2)).add(0, i * 0.12, 0), 0, 0, 0);
                }
            }
        }
        if (c.trail && (Math.abs(p.getVelocity().x) > 0.03 || Math.abs(p.getVelocity().z) > 0.03)) {
            particle(mc, dust, base.add(RANDOM.nextDouble() * 0.4 - 0.2, 0.1, RANDOM.nextDouble() * 0.4 - 0.2), 0, 0, 0);
        }
    }

    /** Зелёный хитбокс: игрок виден, в радиусе удара и ваш удар заряжен. */
    private static void hitboxes(MinecraftClient mc) {
        if (!Config.I.hitbox) return;
        var me = mc.player;
        double reach = me.getEntityInteractionRange();
        boolean charged = me.getAttackCooldownProgress(0f) >= 0.9f;
        Vec3d eye = me.getEyePos();
        try (var scope = mc.newGizmoScope()) {
            for (var other : mc.world.getPlayers()) {
                if (other == me || !other.isAlive() || other.isInvisible() || other.isSpectator()) continue;
                if (me.squaredDistanceTo(other) > 32 * 32 || !me.canSee(other)) continue;
                Box box = other.getBoundingBox();
                Vec3d nearest = new Vec3d(MathHelper.clamp(eye.x, box.minX, box.maxX),
                        MathHelper.clamp(eye.y, box.minY, box.maxY), MathHelper.clamp(eye.z, box.minZ, box.maxZ));
                boolean canHit = charged && eye.squaredDistanceTo(nearest) <= reach * reach;
                GizmoDrawing.box(box, DrawStyle.stroked(canHit ? 0xFF22FF55 : 0xFFFFFFFF, canHit ? 3f : 1.5f));
            }
        }
    }
}
