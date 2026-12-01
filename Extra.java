package ru.nedotroga.nv;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Уведомления, музыка и анимации интерфейса. */
public final class Extra {
    private static String note = "";
    private static long noteTime, chatTime, tabTime, hotbarTime, perspectiveTime;
    private static SoundInstance music;
    private static boolean listening, wasChat, wasTab, wasFirstPerson = true, wasNight;
    private static int lastSlot = -1;
    private static Object lastWorld;

    private Extra() {}

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof ChatScreen) {
                ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, horizontal, vertical) -> !Hud.scroll(mx, my, vertical));
            }
        });
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) {
                chatTime = System.currentTimeMillis();
                ServerHelper.chat(message.getString());
            }
        });
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> chatTime = System.currentTimeMillis());
    }

    public static void notify(String text) {
        note = text;
        noteTime = System.currentTimeMillis();
        Hud.toast(text);
    }

    public static String note() {
        return System.currentTimeMillis() - noteTime < 3000 ? note : null;
    }

    /** Название играющей в игре музыки или пластинки. */
    public static String music() {
        if (music == null || !MinecraftClient.getInstance().getSoundManager().isPlaying(music) || music.getSound() == null) return null;
        String path = music.getSound().getIdentifier().getPath();
        return path.substring(path.lastIndexOf('/') + 1).replace('_', ' ');
    }

    public static void tick(MinecraftClient mc) {
        if (!listening) {
            mc.getSoundManager().registerListener((sound, soundSet, range) -> {
                if (sound.getCategory() == SoundCategory.MUSIC || sound.getCategory() == SoundCategory.RECORDS) music = sound;
            });
            listening = true;
        }

        // события для Dynamic Island
        boolean night = mc.world.getTimeOfDay() % 24000 >= 13000;
        if (lastWorld != mc.world) {
            lastWorld = mc.world;
        } else if (night != wasNight) {
            notify(night ? "Наступила ночь" : "Наступило утро");
        }
        wasNight = night;
        for (var effect : mc.player.getStatusEffects()) {
            if (!effect.isInfinite() && effect.getDuration() == 200) {
                notify(effect.getEffectType().value().getName().getString() + ": осталось 10 сек");
            }
        }
        if (mc.player.hurtTime == 9 && mc.player.getHealth() < mc.player.getMaxHealth() * 0.3f) notify("Мало здоровья!");
    }

    /** От 1 до 0: сколько ещё осталось от анимации. */
    private static float left(long start, int millis) {
        float k = Math.min(1f, (System.currentTimeMillis() - start) / (float) millis);
        return (1 - k) * (1 - k);
    }

    public static float chatOffset(boolean open) {
        if (open && !wasChat) chatTime = System.currentTimeMillis();
        wasChat = open;
        return Config.I.animations ? -60 * left(chatTime, 250) : 0;
    }

    public static float tabOffset(boolean held) {
        if (held && !wasTab) tabTime = System.currentTimeMillis();
        wasTab = held;
        return Config.I.animations && held ? -80 * left(tabTime, 250) : 0;
    }

    public static float hotbarOffset(int slot) {
        if (slot != lastSlot) {
            lastSlot = slot;
            hotbarTime = System.currentTimeMillis();
        }
        return Config.I.animations ? 6 * left(hotbarTime, 180) : 0;
    }

    /** Плавный отъезд камеры при смене вида (F5). */
    public static float cameraDistance(float distance) {
        return Config.I.animations ? distance * (1 - 0.9f * left(perspectiveTime, 350)) : distance;
    }

    public static void frame(MinecraftClient mc) {
        boolean first = mc.options.getPerspective().isFirstPerson();
        if (wasFirstPerson && !first) perspectiveTime = System.currentTimeMillis();
        wasFirstPerson = first;
    }

    public static List<String> hotkeys() {
        List<String> lines = new ArrayList<>();
        Config.I.binds.forEach((module, code) -> {
            String key = code >= GLFW.GLFW_KEY_F1 && code <= GLFW.GLFW_KEY_F12
                    ? "F" + (code - GLFW.GLFW_KEY_F1 + 1) : String.valueOf((char) code.intValue());
            lines.add("[" + key + "] " + module + (Modules.isOn(module) ? "  ●" : "  ○"));
        });
        return lines;
    }

    /** Игроки рядом. Звёздочкой отмечены друзья. */
    public static List<String> nearby(MinecraftClient mc) {
        List<String> lines = new ArrayList<>();
        for (var other : mc.world.getPlayers()) {
            if (other == mc.player || other.isInvisible() || other.isSpectator()) continue;
            String name = other.getName().getString();
            boolean friend = Config.I.friends.contains(name.toLowerCase());
            lines.add((friend ? "★ " : "• ") + name + "  " + (int) mc.player.distanceTo(other) + " м");
            if (lines.size() >= 8) break;
        }
        return lines;
    }
}
