package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Логика эффектов (20 раз в секунду). Рисование находится в Render. */
public final class Effects {
    public static final int[] COLORS = {0x3D8BFF, 0xFF3D6E, 0x6CFF8F, 0xFFD23D, 0xB46CFF, 0xFFFFFF};
    public static final int FLIGHT = 30, WAVE = 12, TRAIL = 24;
    private static final Random RANDOM = new Random();
    private static final Map<Entity, Integer> ATTACKED = new HashMap<>();
    static final List<Drone> DRONES = new ArrayList<>();
    static final List<Ring> RINGS = new ArrayList<>();
    static final List<Vec3d> PATH = new ArrayList<>();
    static Entity lastTarget;
    static int age;
    private static int targetTime;
    private static boolean wasOnGround = true;
    private static Object lastWorld;

    static final class Drone {
        final Vec3d from, to;
        int t;
        Drone(Vec3d from, Vec3d to) { this.from = from; this.to = to; }
    }

    /** Расходящийся круг (взрыв или прыжок). */
    static final class Ring {
        final Vec3d center;
        final double size;
        final int color;
        int t;
        Ring(Vec3d center, double size, int color) { this.center = center; this.size = size; this.color = color; }
    }

    private Effects() {}

    public static int color() {
        return COLORS[Math.floorMod(Config.I.cosmeticColor, COLORS.length)];
    }

    public static void attacked(Entity e) {
        if (e instanceof LivingEntity) {
            ATTACKED.put(e, 100); // следим 5 секунд после удара
            lastTarget = e;
            targetTime = 80;
        }
    }

    public static void tick(MinecraftClient mc) {
        if (lastWorld != mc.world) {
            ATTACKED.clear();
            DRONES.clear();
            RINGS.clear();
            PATH.clear();
            lastTarget = null;
            lastWorld = mc.world;
        }
        if (mc.isPaused()) return;
        age++;
        if (lastTarget != null && (--targetTime <= 0 || !lastTarget.isAlive())) lastTarget = null;
        kills(mc);
        drones(mc);
        weather(mc);
        movement(mc);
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
                    DRONES.add(new Drone(target.add(Math.cos(a) * 20, 12, Math.sin(a) * 20), target));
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

    private static void drones(MinecraftClient mc) {
        var rings = RINGS.iterator();
        while (rings.hasNext()) {
            if (++rings.next().t >= WAVE) rings.remove();
        }
        var it = DRONES.iterator();
        while (it.hasNext()) {
            Drone d = it.next();
            if (++d.t < FLIGHT) {
                Vec3d p = d.from.lerp(d.to, d.t / (double) FLIGHT);
                Vec3d tail = p.subtract(d.to.subtract(d.from).normalize().multiply(1.8));
                particle(mc, ParticleTypes.CAMPFIRE_COSY_SMOKE, tail, 0, 0.01, 0);
            } else {
                explode(mc, d.to);
                it.remove();
            }
        }
    }

    private static void explode(MinecraftClient mc, Vec3d p) {
        particle(mc, ParticleTypes.EXPLOSION_EMITTER, p, 0, 0, 0);
        for (int i = 0; i < 40; i++) {
            particle(mc, ParticleTypes.FLAME, p, RANDOM.nextGaussian() * 0.15, RANDOM.nextGaussian() * 0.15, RANDOM.nextGaussian() * 0.15);
        }
        for (int i = 0; i < 12; i++) {
            particle(mc, ParticleTypes.LARGE_SMOKE, p, RANDOM.nextGaussian() * 0.08, 0.08, RANDOM.nextGaussian() * 0.08);
        }
        RINGS.add(new Ring(p, 6, 0xFF8A2A));
        sound(mc, p, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 3f, 0.9f);
    }

    private static void particle(MinecraftClient mc, net.minecraft.particle.ParticleEffect type, Vec3d p,
                                 double vx, double vy, double vz) {
        mc.world.addParticleClient(type, true, true, p.x, p.y, p.z, vx, vy, vz);
    }

    private static void sound(MinecraftClient mc, Vec3d p, SoundEvent s, float volume, float pitch) {
        mc.world.playSoundClient(p.x, p.y, p.z, s, SoundCategory.PLAYERS, volume, pitch, false);
    }

    private static void weather(MinecraftClient mc) {
        int mode = Config.I.weather;
        if (mode == 0) return;
        mc.world.setRainGradient(mode == 2 || mode == 3 ? 1f : 0f);
        mc.world.setThunderGradient(mode == 3 ? 1f : 0f);
        var p = mc.player;
        if (mode == 3 && RANDOM.nextInt(160) == 0) {
            mc.world.setLightningTicksLeft(2);
            sound(mc, new Vec3d(p.getX(), p.getY(), p.getZ()), SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 0.8f);
        }
        if (mode == 4) {
            for (int i = 0; i < 25; i++) {
                mc.world.addParticleClient(ParticleTypes.SNOWFLAKE, false, false,
                        p.getX() + RANDOM.nextDouble() * 24 - 12, p.getY() + 3 + RANDOM.nextDouble() * 7,
                        p.getZ() + RANDOM.nextDouble() * 24 - 12, 0, -0.08, 0);
            }
        }
    }

    private static void movement(MinecraftClient mc) {
        var p = mc.player;
        Vec3d feet = new Vec3d(p.getX(), p.getY(), p.getZ());
        boolean onGround = p.isOnGround();
        if (Config.I.jumpCircle && wasOnGround && !onGround && p.getVelocity().y > 0) {
            RINGS.add(new Ring(feet.add(0, 0.05, 0), 1.6, color()));
        }
        wasOnGround = onGround;

        boolean moving = Math.abs(p.getVelocity().x) > 0.03 || Math.abs(p.getVelocity().z) > 0.03;
        if (Config.I.trail && moving) PATH.add(feet);
        if (!PATH.isEmpty() && (!moving || !Config.I.trail || PATH.size() > TRAIL)) PATH.remove(0);
    }
}
