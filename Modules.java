package ru.nedotroga.nv;

import java.util.List;

/** Переключатели, доступные для .bind и .toggle */
public final class Modules {
    public static final List<String> NAMES = List.of(
            "hud", "killeffect", "hitbox", "hat", "cape", "aura", "trail", "sprint", "weather", "jumpcircle", "targetring", "wings", "blur", "crosshair", "pvp", "fullbright", "fpsboost",
            "social", "hotkeys", "island", "hitrange", "animations", "inventory", "quickloot");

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
            case "blur" -> c.blur;
            case "crosshair" -> c.crosshair;
            case "pvp" -> c.pvpHelper;
            case "fullbright" -> c.fullbright;
            case "fpsboost" -> c.fpsBoost;
            case "social" -> c.social;
            case "hotkeys" -> c.hotkeys;
            case "island" -> c.island;
            case "hitrange" -> c.hitRange;
            case "animations" -> c.animations;
            case "inventory" -> c.inventory;
            case "quickloot" -> c.quickLoot;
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
            case "blur" -> on = c.blur = !c.blur;
            case "crosshair" -> on = c.crosshair = !c.crosshair;
            case "pvp" -> on = c.pvpHelper = !c.pvpHelper;
            case "fullbright" -> on = c.fullbright = !c.fullbright;
            case "fpsboost" -> {
                Optimizer.boost(!c.fpsBoost);
                on = c.fpsBoost;
            }
            case "social" -> on = c.social = !c.social;
            case "hotkeys" -> on = c.hotkeys = !c.hotkeys;
            case "island" -> on = c.island = !c.island;
            case "hitrange" -> on = c.hitRange = !c.hitRange;
            case "animations" -> on = c.animations = !c.animations;
            case "inventory" -> on = c.inventory = !c.inventory;
            case "quickloot" -> on = c.quickLoot = !c.quickLoot;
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
