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
    public static final int[] COLORS = {0x3D8BFF, 0xFF3D6E, 0x6CFF8F, 0xFFD23D, 0x8B6CFF, 0xFFFFFF, 0xFF8A2A, 0x2AE8FF};
    public static final String[] COLOR_NAMES = {"синий", "розовый", "зелёный", "золотой", "фиолетовый", "белый", "оранжевый", "бирюзовый"};
    public static final int FLIGHT = 30, WAVE = 12, TRAIL = 24, BLAST = 36, HIT = 14;
    private static final Random RANDOM = new Random();
    private static final Map<Entity, Integer> ATTACKED = new HashMap<>();
    static final List<Drone> DRONES = new ArrayList<>();
    static final List<Ring> RINGS = new ArrayList<>();
    static final List<Blast> BLASTS = new ArrayList<>();
    static final List<Hit> HITS = new ArrayList<>();
    static final List<Vec3d> PATH = new ArrayList<>();
    static final List<Paw> PAWS = new ArrayList<>();
    public static final String[] KILLS = {"шахед", "молния", "метеор", "чёрная дыра", "душа", "случайный"};
    public static final int KILL = 40;
    static final List<Kill> KILL_FX = new ArrayList<>();
    static final List<Damage> DAMAGE = new ArrayList<>();
    static int kills, deaths;
    public static final String[] ANIMS = {"обычная", "рубящий", "выпад", "вращение", "сверху", "боковой"};
    static final int SLASH = 6;
    static final List<Slash> SLASHES = new ArrayList<>();
    private static float lastSwing;
    private static boolean slashSide;
    static Entity lastTarget;
    static int age;
    static float flash;
    private static int targetTime;
    private static boolean wasOnGround = true;
    private static Object lastWorld;

    static final class Drone {
        final Vec3d from, to;
        int t;
        Drone(Vec3d from, Vec3d to) { this.from = from; this.to = to; }
    }

    /** Расходящийся круг от прыжка. */
    static final class Ring {
        final Vec3d center;
        final double size;
        final int color;
        int t;
        Ring(Vec3d center, double size, int color) { this.center = center; this.size = size; this.color = color; }
    }

    /** Большой взрыв: огненный шар, волны и обломки. */
    static final class Blast {
        final Vec3d center;
        final Vec3d[] debris = new Vec3d[28];
        int t;
        Blast(Vec3d center) {
            this.center = center;
            for (int i = 0; i < debris.length; i++) {
                debris[i] = new Vec3d(RANDOM.nextGaussian() * 0.25, 0.25 + RANDOM.nextDouble() * 0.45, RANDOM.nextGaussian() * 0.25);
            }
        }
    }

    /** Аура при ударе по сущности. */
    static final class Hit {
        final Entity entity;
        final int style;
        int t;
        Hit(Entity entity, int style) { this.entity = entity; this.style = style; }
    }

    /** След лапы на земле. */
    static final class Paw {
        final Vec3d center, forward;
        int t;
        Paw(Vec3d center, Vec3d forward) { this.center = center; this.forward = forward; }
    }

    static final class Kill {
        final Vec3d center;
        final int style;
        final long seed = RANDOM.nextLong();
        int t;
        Kill(Vec3d center, int style) { this.center = center; this.style = style; }
    }

    /** Всплывающие цифры урона. */
    static final class Damage {
        final Entity entity;
        float health;
        String text;
        int t, wait;
        Damage(Entity entity, float health) { this.entity = entity; this.health = health; }
    }

    /** След от взмаха в мире. */
    static final class Slash {
        final boolean mirrored;
        int t;
        Slash(boolean mirrored) { this.mirrored = mirrored; }
    }

    private Effects() {}

    public static int color() {
        return palette(Config.I.cosmeticColor);
    }

    public static int palette(int index) {
        return COLORS[Math.floorMod(index, COLORS.length)];
    }

    public static void attacked(Entity e) {
        if (!(e instanceof LivingEntity)) return;
        ATTACKED.put(e, 100); // следим 5 секунд после удара
        lastTarget = e;
        targetTime = 80;
        if (Config.I.damageNumbers && DAMAGE.size() < 8) DAMAGE.add(new Damage(e, ((LivingEntity) e).getHealth()));
        // 0 выкл, 1..7 виды, 8 по очереди
        int choice = Math.floorMod(Config.I.hitAura, 9);
        if (choice != 0 && HITS.size() < 12) HITS.add(new Hit(e, choice == 8 ? 1 + RANDOM.nextInt(7) : choice));
    }

    public static void tick(MinecraftClient mc) {
        if (lastWorld != mc.world) {
            ATTACKED.clear();
            DRONES.clear();
            RINGS.clear();
            BLASTS.clear();
            HITS.clear();
            KILL_FX.clear();
            DAMAGE.clear();
            PATH.clear();
            PAWS.clear();
            lastTarget = null;
            lastWorld = mc.world;
        }
        if (mc.isPaused()) return;
        age++;
        flash = Math.max(0f, flash - 0.08f);
        if (lastTarget != null && (--targetTime <= 0 || !lastTarget.isAlive())) lastTarget = null;
        RINGS.removeIf(r -> ++r.t >= WAVE);
        HITS.removeIf(h -> ++h.t >= HIT);
        BLASTS.removeIf(b -> ++b.t >= BLAST);
        kills(mc);
        drones(mc);
        killEffects(mc);
        damage();
        SLASHES.removeIf(s -> ++s.t >= SLASH);
        float swing = mc.player.getHandSwingProgress(1f);
        if (Config.I.slash3d && swing > 0f && (lastSwing == 0f || swing < lastSwing)) {
            slashSide = !slashSide;
            SLASHES.add(new Slash(slashSide));
        }
        lastSwing = swing;
        weather(mc);
        movement(mc);
    }

    private static void kills(MinecraftClient mc) {
        var it = ATTACKED.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            Entity e = entry.getKey();
            if (e instanceof LivingEntity living && living.isDead()) {
                kills++;
                if (Config.I.killEffect) {
                    killEffect(mc, new Vec3d(e.getX(), e.getY() + e.getHeight() / 2, e.getZ()));
                }
                it.remove();
            } else if (entry.getValue() <= 1 || e.isRemoved()) {
                it.remove();
            } else {
                entry.setValue(entry.getValue() - 1);
            }
        }
    }

    public static void killEffect(MinecraftClient mc, Vec3d target) {
        int style = Math.floorMod(Config.I.killStyle, KILLS.length);
        if (style == 5) style = RANDOM.nextInt(5);
        if (style == 0) {
            double a = RANDOM.nextDouble() * Math.PI * 2;
            DRONES.add(new Drone(target.add(Math.cos(a) * 20, 12, Math.sin(a) * 20), target));
            sound(mc, target, SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 2f, 0.5f);
            return;
        }
        KILL_FX.add(new Kill(target, style));
        if (style == 1) {
            flash = 0.4f;
            sound(mc, target, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 3f, 1f);
        } else if (style == 3) {
            sound(mc, target, SoundEvents.BLOCK_PORTAL_TRIGGER, 0.5f, 1.8f);
        } else if (style == 4) {
            sound(mc, target, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 3f, 0.6f);
        }
    }

    private static void killEffects(MinecraftClient mc) {
        var it = KILL_FX.iterator();
        while (it.hasNext()) {
            Kill k = it.next();
            k.t++;
            if (k.style == 2 && k.t == 24) explode(mc, k.center); // метеор долетел
            if (k.style == 3) { // чёрная дыра затягивает частицы
                for (int i = 0; i < 6; i++) {
                    Vec3d from = new Vec3d(RANDOM.nextGaussian(), RANDOM.nextGaussian() * 0.4, RANDOM.nextGaussian()).normalize().multiply(3);
                    particle(mc, ParticleTypes.END_ROD, k.center.add(from), -from.x * 0.09, -from.y * 0.09, -from.z * 0.09);
                }
                if (k.t == KILL - 2) sound(mc, k.center, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 2f, 1.6f);
            }
            if (k.style == 4) {
                particle(mc, ParticleTypes.SOUL, k.center.add(RANDOM.nextGaussian() * 0.4, k.t * 0.07, RANDOM.nextGaussian() * 0.4), 0, 0.05, 0);
            }
            if (k.t >= KILL) it.remove();
        }
    }

    private static void damage() {
        DAMAGE.removeIf(d -> {
            if (d.text != null) return ++d.t > 20;
            float now = ((LivingEntity) d.entity).getHealth();
            if (now < d.health) {
                d.text = String.format("-%.1f", d.health - now);
                return false;
            }
            return ++d.wait > 15;
        });
    }

    private static void drones(MinecraftClient mc) {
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
        BLASTS.add(new Blast(p));
        flash = 0.55f;
        for (int i = 0; i < 5; i++) {
            particle(mc, ParticleTypes.EXPLOSION_EMITTER, p.add(RANDOM.nextGaussian(), RANDOM.nextDouble() * 2, RANDOM.nextGaussian()), 0, 0, 0);
        }
        for (int i = 0; i < 120; i++) {
            particle(mc, ParticleTypes.FLAME, p, RANDOM.nextGaussian() * 0.35, RANDOM.nextGaussian() * 0.3, RANDOM.nextGaussian() * 0.35);
        }
        for (int i = 0; i < 60; i++) { // гриб из дыма
            particle(mc, ParticleTypes.LARGE_SMOKE, p.add(RANDOM.nextGaussian() * 0.4, i * 0.07, RANDOM.nextGaussian() * 0.4),
                    RANDOM.nextGaussian() * 0.03, 0.12, RANDOM.nextGaussian() * 0.03);
        }
        sound(mc, p, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 4f, 0.6f);
        sound(mc, p, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 3f, 1.1f);
        sound(mc, p, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 2f, 0.6f);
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
            for (int i = 0; i < 70; i++) {
                mc.world.addParticleClient(ParticleTypes.SNOWFLAKE, true, true,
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
        PAWS.removeIf(paw -> ++paw.t >= 60);
        if (Config.I.paws && moving && onGround && age % 5 == 0) {
            Vec3d dir = new Vec3d(p.getVelocity().x, 0, p.getVelocity().z).normalize();
            Vec3d side = new Vec3d(-dir.z, 0, dir.x).multiply(age % 10 == 0 ? 0.17 : -0.17);
            PAWS.add(new Paw(feet.add(side).add(0, 0.02, 0), dir));
        }
        if (Config.I.trail && moving) PATH.add(feet);
        if (!PATH.isEmpty() && (!moving || !Config.I.trail || PATH.size() > TRAIL)) PATH.remove(0);
    }
}
