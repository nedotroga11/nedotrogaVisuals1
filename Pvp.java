package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;

import java.util.Random;

/** Удары: счётчик серии, частицы, прицел. Плюс full bright. */
public final class Pvp {
    public static final String[] PARTICLES = {"выкл", "криты", "магия", "сердца", "звёзды", "огонь", "души", "искры", "тотем"};
    public static final String[] CROSSHAIRS = {"крест", "точка", "круг", "крест с точкой", "квадрат"};
    private static final Random RANDOM = new Random();
    private static Entity comboTarget;
    private static long comboTime;
    private static int combo, lastHurt;
    private static boolean gaveVision;

    private Pvp() {}

    public static int combo() {
        return System.currentTimeMillis() - comboTime > 4000 ? 0 : combo;
    }

    public static void attacked(Entity e) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!(e instanceof LivingEntity target) || mc.player == null || mc.world == null) return;
        if (target.hurtTime > 0) return; // сущность ещё неуязвима, удар не засчитается
        long now = System.currentTimeMillis();
        combo = e == comboTarget && now - comboTime <= 4000 ? combo + 1 : 1;
        comboTarget = e;
        comboTime = now;

        var p = mc.player;
        boolean crit = p.getAttackCooldownProgress(0.5f) > 0.9f && !p.isOnGround() && p.getVelocity().y < 0
                && !p.isClimbing() && !p.isTouchingWater() && !p.hasVehicle() && !p.isSprinting();
        spawn(mc, e, Config.I.hitParticle, 12, 0.12);
        if (crit) spawn(mc, e, Config.I.critParticle, 35, 0.35);
    }

    private static void spawn(MinecraftClient mc, Entity e, int style, int count, double speed) {
        ParticleEffect type = switch (Math.floorMod(style, PARTICLES.length)) {
            case 1 -> ParticleTypes.CRIT;
            case 2 -> ParticleTypes.ENCHANTED_HIT;
            case 3 -> ParticleTypes.HEART;
            case 4 -> ParticleTypes.END_ROD;
            case 5 -> ParticleTypes.FLAME;
            case 6 -> ParticleTypes.SOUL_FIRE_FLAME;
            case 7 -> ParticleTypes.ELECTRIC_SPARK;
            case 8 -> ParticleTypes.TOTEM_OF_UNDYING;
            default -> null;
        };
        if (type == null) return;
        Vec3d c = new Vec3d(e.getX(), e.getY() + e.getHeight() * 0.6, e.getZ());
        for (int i = 0; i < count; i++) {
            mc.world.addParticleClient(type, true, true, c.x, c.y, c.z,
                    RANDOM.nextGaussian() * speed, RANDOM.nextGaussian() * speed, RANDOM.nextGaussian() * speed);
        }
    }

    public static void tick(MinecraftClient mc) {
        var p = mc.player;
        // удар по вам обрывает серию
        if (p.hurtTime > lastHurt) combo = 0;
        lastHurt = p.hurtTime;

        // full bright: бесконечное ночное зрение только на вашей стороне
        if (Config.I.fullbright) {
            if (!p.hasStatusEffect(StatusEffects.NIGHT_VISION)) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, -1, 0, false, false, false));
                gaveVision = true;
            }
        } else if (gaveVision) {
            var effect = p.getStatusEffect(StatusEffects.NIGHT_VISION);
            if (effect != null && effect.isInfinite()) p.removeStatusEffect(StatusEffects.NIGHT_VISION);
            gaveVision = false;
        }
    }

    /** Можно ли сейчас ударить то, на что вы смотрите. */
    public static boolean ready(MinecraftClient mc) {
        return mc.targetedEntity instanceof LivingEntity && mc.player.getAttackCooldownProgress(0f) >= 0.9f;
    }

    public static void crosshair(DrawContext g) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || !mc.options.getPerspective().isFirstPerson()) return;
        Config c = Config.I;
        int cx = g.getScaledWindowWidth() / 2, cy = g.getScaledWindowHeight() / 2;
        int size = c.crossSize, gap = c.crossGap, w = c.crossWidth;
        int color = 0xFF000000 | Effects.palette(c.crossColor);
        if (c.pvpHelper && ready(mc)) color = 0xFF22FF55;
        int style = Math.floorMod(c.crossStyle, CROSSHAIRS.length);
        int h = w / 2;
        if (style == 0 || style == 3) {
            g.fill(cx - h, cy - gap - size, cx - h + w, cy - gap, color);
            g.fill(cx - h, cy + gap + 1, cx - h + w, cy + gap + 1 + size, color);
            g.fill(cx - gap - size, cy - h, cx - gap, cy - h + w, color);
            g.fill(cx + gap + 1, cy - h, cx + gap + 1 + size, cy - h + w, color);
        }
        if (style == 1 || style == 3) g.fill(cx - h, cy - h, cx - h + w, cy - h + w, color);
        if (style == 2) {
            int r = gap + size;
            for (int i = 0; i < 48; i++) {
                int x = cx + (int) Math.round(Math.cos(i * Math.PI / 24) * r);
                int y = cy + (int) Math.round(Math.sin(i * Math.PI / 24) * r);
                g.fill(x, y, x + w, y + w, color);
            }
        }
        if (style == 4) {
            int r = gap + size;
            g.fill(cx - r, cy - r, cx + r, cy - r + w, color);
            g.fill(cx - r, cy + r, cx + r + w, cy + r + w, color);
            g.fill(cx - r, cy - r, cx - r + w, cy + r, color);
            g.fill(cx + r, cy - r, cx + r + w, cy + r, color);
        }
        // полоска перезарядки удара
        float charge = mc.player.getAttackCooldownProgress(0f);
        if (c.pvpHelper && charge < 1f) {
            int y = cy + gap + size + 5;
            g.fill(cx - 8, y, cx + 8, y + 2, 0x80000000);
            g.fill(cx - 8, y, cx - 8 + (int) (16 * charge), y + 2, color);
        }
    }
}
