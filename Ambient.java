package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

import java.util.Random;

/** Атмосфера: время суток, частицы вокруг, следы снарядов, звук удара. */
public final class Ambient {
    public static final String[] PARTICLES = {"выкл", "светлячки", "сакура", "звёздная пыль", "души"};
    public static final String[] TIMES = {"как на сервере", "день", "закат", "ночь", "рассвет"};
    public static final String[] SOUNDS = {"выкл", "звон", "стрела", "колокольчик", "хай-хэт", "плинг", "перезвон", "8-бит",
            "ксилофон", "аметист", "наковальня", "хлопок", "стекло", "крит"};
    private static final long[] DAY_TIME = {0, 6000, 12500, 18000, 23000};
    private static final Random RANDOM = new Random();

    private Ambient() {}

    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        var p = mc.player;
        int time = Math.floorMod(c.time, TIMES.length);
        if (time != 0) mc.world.setTime(mc.world.getTime(), DAY_TIME[time], false);

        ParticleEffect type = switch (Math.floorMod(c.ambient, PARTICLES.length)) {
            case 1 -> ParticleTypes.FIREFLY;
            case 2 -> ParticleTypes.CHERRY_LEAVES;
            case 3 -> ParticleTypes.END_ROD;
            case 4 -> ParticleTypes.SOUL;
            default -> null;
        };
        if (type != null) {
            for (int i = 0; i < 3; i++) {
                mc.world.addParticleClient(type, false, false, p.getX() + RANDOM.nextDouble() * 24 - 12,
                        p.getY() + RANDOM.nextDouble() * 6, p.getZ() + RANDOM.nextDouble() * 24 - 12, 0, 0.005, 0);
            }
        }
        if (c.projectileTrail && !ServerHelper.safe()) {
            for (Entity e : mc.world.getEntities()) {
                if (e instanceof ProjectileEntity && e.getVelocity().lengthSquared() > 0.05) {
                    mc.world.addParticleClient(ParticleTypes.END_ROD, true, true, e.getX(), e.getY(), e.getZ(), 0, 0, 0);
                }
            }
        }
    }

    public static void hitSound(MinecraftClient mc) {
        SoundEvent sound = switch (Math.floorMod(Config.I.hitSound, SOUNDS.length)) {
            case 1 -> SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
            case 2 -> SoundEvents.ENTITY_ARROW_HIT_PLAYER;
            case 3 -> SoundEvents.BLOCK_NOTE_BLOCK_BELL.value();
            case 4 -> SoundEvents.BLOCK_NOTE_BLOCK_HAT.value();
            case 5 -> SoundEvents.BLOCK_NOTE_BLOCK_PLING.value();
            case 6 -> SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value();
            case 7 -> SoundEvents.BLOCK_NOTE_BLOCK_BIT.value();
            case 8 -> SoundEvents.BLOCK_NOTE_BLOCK_XYLOPHONE.value();
            case 9 -> SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME;
            case 10 -> SoundEvents.BLOCK_ANVIL_LAND;
            case 11 -> SoundEvents.ENTITY_ITEM_PICKUP;
            case 12 -> SoundEvents.BLOCK_GLASS_BREAK;
            case 13 -> SoundEvents.ENTITY_PLAYER_ATTACK_CRIT;
            default -> null;
        };
        if (sound != null && mc.player != null && mc.world != null) {
            mc.world.playSoundClient(mc.player.getX(), mc.player.getY(), mc.player.getZ(), sound, SoundCategory.PLAYERS,
                    Config.I.hitVolume / 100f, Config.I.hitPitch / 100f, false);
        }
    }
}
