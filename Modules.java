package ru.nedotroga.nv;

import java.util.List;

/** Переключатели, доступные для .bind и .toggle */
public final class Modules {
    public static final List<String> NAMES = List.of(
            "hud", "killeffect", "hitbox", "hat", "cape", "aura", "trail", "sprint", "weather", "jumpcircle", "targetring", "wings", "fullbright", "fpsboost",
            "halo", "crown", "scarf", "pet", "orbit", "newyear", "tree", "santahat", "salute", "social", "hotkeys", "island", "hitrange", "animations", "inventory");

    private Modules() {}

    public static boolean isOn(String name) {
        Config c = Config.I;
        return switch (name) {
            case "hud" -> c.hud;
            case "killeffect" -> c.killEffect;
            case "hitbox" -> c.hitbox;
            case "hat" -> c.hat;
            case "cape" -> c.cape;
            case "aura" -> c.aura;
            case "trail" -> c.trail;
            case "sprint" -> c.sprint;
            case "weather" -> c.weather != 0;
            case "jumpcircle" -> c.jumpCircle;
            case "targetring" -> c.targetRing;
            case "wings" -> c.wings;
            case "fullbright" -> c.fullbright;
            case "fpsboost" -> c.fpsBoost;
            case "social" -> c.social;
            case "newyear" -> c.newYear;
            case "halo" -> c.halo;
            case "crown" -> c.crown;
            case "scarf" -> c.scarf;
            case "pet" -> c.pet;
            case "orbit" -> c.orbit;
            case "tree" -> c.tree;
            case "santahat" -> c.santaHat;
            case "salute" -> c.salute;
            case "hotkeys" -> c.hotkeys;
            case "island" -> c.island;
            case "hitrange" -> c.hitRange;
            case "animations" -> c.animations;
            case "inventory" -> c.inventory;
            default -> false;
        };
    }

    /** Переключает модуль и возвращает текст для чата. */
    public static String toggle(String name) {
        Config c = Config.I;
        boolean on;
        switch (name) {
            case "hud" -> on = c.hud = !c.hud;
            case "killeffect" -> on = c.killEffect = !c.killEffect;
            case "hitbox" -> on = c.hitbox = !c.hitbox;
            case "hat" -> on = c.hat = !c.hat;
            case "cape" -> on = c.cape = !c.cape;
            case "aura" -> on = c.aura = !c.aura;
            case "trail" -> on = c.trail = !c.trail;
            case "sprint" -> on = c.sprint = !c.sprint;
            case "jumpcircle" -> on = c.jumpCircle = !c.jumpCircle;
            case "targetring" -> on = c.targetRing = !c.targetRing;
            case "wings" -> on = c.wings = !c.wings;
            case "fullbright" -> on = c.fullbright = !c.fullbright;
            case "fpsboost" -> {
                Optimizer.boost(!c.fpsBoost);
                on = c.fpsBoost;
            }
            case "social" -> on = c.social = !c.social;
            case "newyear" -> on = c.newYear = !c.newYear;
            case "halo" -> on = c.halo = !c.halo;
            case "crown" -> on = c.crown = !c.crown;
            case "scarf" -> on = c.scarf = !c.scarf;
            case "pet" -> on = c.pet = !c.pet;
            case "orbit" -> on = c.orbit = !c.orbit;
            case "santahat" -> on = c.santaHat = !c.santaHat;
            case "salute" -> on = c.salute = !c.salute;
            case "tree" -> {
                on = !c.tree;
                var player = net.minecraft.client.MinecraftClient.getInstance().player;
                if (on && player != null) { // ставим ёлку в трёх блоках перед игроком
                    var look = net.minecraft.util.math.Vec3d.fromPolar(0f, player.getYaw());
                    c.treeX = player.getX() + look.x * 3;
                    c.treeY = player.getY();
                    c.treeZ = player.getZ() + look.z * 3;
                }
                c.tree = on;
            }
            case "hotkeys" -> on = c.hotkeys = !c.hotkeys;
            case "island" -> on = c.island = !c.island;
            case "hitrange" -> on = c.hitRange = !c.hitRange;
            case "animations" -> on = c.animations = !c.animations;
            case "inventory" -> on = c.inventory = !c.inventory;
            case "weather" -> {
                c.weather = (c.weather + 1) % 5;
                Config.save();
                return "Погода: " + Menu.WEATHER[c.weather];
            }
            default -> {
                return "Нет модуля: " + name;
            }
        }
        Config.save();
        Extra.notify(name + (on ? ": вкл" : ": выкл"));
        return name + (on ? ": вкл" : ": выкл");
    }
}
