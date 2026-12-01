package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;

import java.util.Random;

/** Удары: счётчик серии, частицы. Плюс full bright. */
public final class Pvp {
    public static final String[] PARTICLES = {"выкл", "криты", "магия", "сердца", "звёзды", "огонь", "души", "искры", "тотем"};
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
        Ambient.hitSound(mc);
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
        if (Config.I.fullbright && !ServerHelper.safe()) {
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


}
