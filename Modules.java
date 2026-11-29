package ru.nedotroga.nv;

import java.util.List;

/** Переключатели, доступные для .bind и .toggle */
public final class Modules {
    public static final List<String> NAMES = List.of(
            "hud", "killeffect", "hitbox", "hat", "cape", "aura", "trail", "sprint", "weather", "jumpcircle", "targetring");

    private Modules() {}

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
        return name + (on ? ": вкл" : ": выкл");
    }
}
