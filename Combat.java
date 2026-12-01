package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** PvP-информация: тотемы, дистанция удара, метка попадания, серии убийств, броня. */
public final class Combat {
    private static final Map<String, Integer> POPS = new LinkedHashMap<>();
    private static final Random RANDOM = new Random();
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final boolean[] WARNED = new boolean[4];
    private static Object lastWorld;
    private static long hitTime, bannerTime, lastKill;
    private static int knownKills, knownDeaths, streak, ticks;
    private static double reach = -1, fallSpeed;
    private static String banner = "";

    private Combat() {}

    public static void attacked(Entity e) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        hitTime = System.currentTimeMillis();
        Vec3d eye = mc.player.getEyePos();
        Box b = e.getBoundingBox();
        Vec3d near = new Vec3d(MathHelper.clamp(eye.x, b.minX, b.maxX),
                MathHelper.clamp(eye.y, b.minY, b.maxY), MathHelper.clamp(eye.z, b.minZ, b.maxZ));
        reach = eye.distanceTo(near);
    }

    /** У кого-то сработал тотем бессмертия. */
    public static void popped(Entity e) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!(e instanceof PlayerEntity) || mc.world == null) return;
        String name = e.getName().getString();
        int count = POPS.merge(name, 1, Integer::sum);
        if (Config.I.popCounter) {
            Extra.notify(name + ": тотем ×" + count);
            NedotrogaClient.say(name + " использовал тотем (" + count + ")");
        }
        if (Config.I.totemFx) {
            Vec3d at = new Vec3d(e.getX(), e.getY() + 1, e.getZ());
            Effects.RINGS.add(new Effects.Ring(at, 2.6, 0xFFD23D));
            for (int i = 0; i < 50; i++) {
                mc.world.addParticleClient(ParticleTypes.END_ROD, true, true, at.x, at.y, at.z,
                        RANDOM.nextGaussian() * 0.2, RANDOM.nextGaussian() * 0.2, RANDOM.nextGaussian() * 0.2);
            }
        }
    }

    public static List<String> popLines() {
        List<String> lines = new ArrayList<>();
        POPS.forEach((name, count) -> lines.add(name + " ×" + count));
        return lines.size() > 6 ? lines.subList(lines.size() - 6, lines.size()) : lines;
    }

    public static String reachLine() {
        return reach < 0 ? "Удар: —" : String.format("Удар: %.2f бл", reach);
    }

    public static void tick(MinecraftClient mc) {
        var p = mc.player;
        if (lastWorld != mc.world) {
            lastWorld = mc.world;
            POPS.clear();
            reach = -1;
        }
        long now = System.currentTimeMillis();
        if (Effects.deaths != knownDeaths) {
            knownDeaths = Effects.deaths;
            streak = 0;
        }
        if (Effects.kills > knownKills) {
            streak = now - lastKill < 10000 ? streak + 1 : 1;
            lastKill = now;
            banner = switch (streak) {
                case 1 -> "УБИЙСТВО";
                case 2 -> "ДВОЙНОЕ УБИЙСТВО";
                case 3 -> "ТРОЙНОЕ УБИЙСТВО";
                case 4 -> "МЕГА-СЕРИЯ";
                default -> "ЛЕГЕНДА ×" + streak;
            };
            bannerTime = now;
        }
        knownKills = Effects.kills;

        if (Config.I.armorWarn && ++ticks % 40 == 0) {
            for (int i = 0; i < ARMOR.length; i++) {
                ItemStack stack = p.getEquippedStack(ARMOR[i]);
                boolean low = stack.isDamageable() && stack.getMaxDamage() - stack.getDamage() < stack.getMaxDamage() * 15 / 100;
                if (low && !WARNED[i]) NedotrogaClient.say("§cБроня почти сломана: " + stack.getName().getString());
                WARNED[i] = low;
            }
        }

        // волна при приземлении с высоты
        if (!p.isOnGround()) {
            fallSpeed = Math.min(fallSpeed, p.getVelocity().y);
        } else {
            if (Config.I.landWave && fallSpeed < -0.6) {
                Effects.RINGS.add(new Effects.Ring(new Vec3d(p.getX(), p.getY() + 0.05, p.getZ()),
                        Math.min(5, -fallSpeed * 3), Effects.color()));
            }
            fallSpeed = 0;
        }
    }

    /** Всё, что рисуется вокруг прицела. */
    public static void hud(DrawContext g, MinecraftClient mc) {
        int x = g.getScaledWindowWidth() / 2, y = g.getScaledWindowHeight() / 2;
        long now = System.currentTimeMillis();
        boolean firstPerson = mc.options.getPerspective().isFirstPerson();

        long since = now - hitTime;
        if (Config.I.hitMarker && firstPerson && since < 260) {
            int color = ((int) (255 * (1 - since / 260f)) << 24) | 0xFFFFFF;
            for (int i = 0; i < 4; i++) {
                g.getMatrices().pushMatrix();
                g.getMatrices().translate(x, y);
                g.getMatrices().rotate((float) (Math.PI / 4 + i * Math.PI / 2));
                Ui.round(g, 5, -0.5f, 6, 1.2f, 0.5f, color);
                g.getMatrices().popMatrix();
            }
        }
        float charge = mc.player.getAttackCooldownProgress(0f);
        if (Config.I.cooldownRing && firstPerson && charge < 1f) {
            for (int i = 0; i < 28; i++) {
                double a = -Math.PI / 2 + i * Math.PI * 2 / 28;
                Ui.round(g, x + (float) Math.cos(a) * 13 - 1, y + (float) Math.sin(a) * 13 - 1, 2, 2, 1,
                        i < charge * 28 ? 0xFF000000 | Effects.palette(Config.I.hudColor) : 0x50FFFFFF);
            }
        }
        long age = now - bannerTime;
        if (Config.I.killBanner && age < 2500) {
            float pop = Math.min(1f, age / 160f), fade = Math.min(1f, (2500 - age) / 500f);
            float size = 2.6f - pop * 1f;
            int alpha = Math.max(8, (int) (255 * fade));
            int w = mc.textRenderer.getWidth(banner);
            g.getMatrices().pushMatrix();
            g.getMatrices().translate(x, y - 60);
            g.getMatrices().scale(size, size);
            Ui.round(g, -w / 2f - 10, -4, w + 20, 16, 8, (alpha / 2 << 24) | 0x101018);
            g.drawTextWithShadow(mc.textRenderer, banner, -w / 2, 0, (alpha << 24) | 0xFFD23D);
            g.getMatrices().popMatrix();
        }
    }
}
