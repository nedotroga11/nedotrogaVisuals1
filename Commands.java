package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/** Команды с точкой. Перехватываются и на сервер не отправляются. */
public final class Commands {
    private Commands() {}

    public static boolean handle(String message) {
        String[] a = message.trim().toLowerCase(Locale.ROOT).split("\\s+");
        switch (a[0]) {
            case ".help" -> {
                NedotrogaClient.say(".bind <клавиша> <модуль> | .bind remove <модуль> | .bind list");
                NedotrogaClient.say(".gps <x> <z> | .gps here | .gps off");
                NedotrogaClient.say(".toggle <модуль> | .coords | .hud reset | T + мышь: двигать HUD | .friend add <ник> | .staff add <ник> | .tree [off] | .salute | .timer <мин> [название] | .gps event");
                NedotrogaClient.say("Модули: " + String.join(", ", Modules.NAMES));
            }
            case ".hud" -> {
                Config.I.hudPos.clear();
                Config.I.hudScale.clear();
                Config.save();
                NedotrogaClient.say("Позиции HUD сброшены");
            }
            case ".staff" -> {
                Config c = Config.I;
                if (a.length == 3 && a[1].equals("add")) {
                    if (!c.staffNames.contains(a[2])) c.staffNames.add(a[2]);
                    Config.save();
                    NedotrogaClient.say("Добавлен в staff: " + a[2]);
                } else if (a.length == 3 && a[1].equals("remove")) {
                    c.staffNames.remove(a[2]);
                    Config.save();
                    NedotrogaClient.say("Убран из staff: " + a[2]);
                } else {
                    NedotrogaClient.say("Staff: " + String.join(", ", c.staffNames) + " (.staff add|remove <ник>)");
                }
            }
            case ".tree" -> {
                if (a.length > 1 && a[1].equals("off")) Config.I.tree = true; // toggle ниже выключит
                else Config.I.tree = false;      // toggle поставит заново перед вами
                NedotrogaClient.say(Modules.toggle("tree"));
            }
            case ".salute" -> Winter.launch(MinecraftClient.getInstance());
            case ".timer" -> {
                if (a.length > 1 && a[1].equals("clear")) {
                    ServerHelper.clearTimers();
                    NedotrogaClient.say("Таймеры убраны");
                } else if (a.length > 1 && a[1].matches("\\d{1,3}")) {
                    String name = a.length > 2 ? a[2] : "таймер";
                    ServerHelper.addTimer(Integer.parseInt(a[1]), name);
                    NedotrogaClient.say("Таймер «" + name + "» на " + a[1] + " мин");
                } else {
                    NedotrogaClient.say(".timer <минуты> [название] | .timer clear");
                }
            }
            case ".friend" -> {
                Config c = Config.I;
                if (a.length == 3 && a[1].equals("add")) {
                    if (!c.friends.contains(a[2])) c.friends.add(a[2]);
                    Config.save();
                    NedotrogaClient.say("Друг добавлен: " + a[2]);
                } else if (a.length == 3 && a[1].equals("remove")) {
                    c.friends.remove(a[2]);
                    Config.save();
                    NedotrogaClient.say("Друг удалён: " + a[2]);
                } else {
                    NedotrogaClient.say("Друзья: " + String.join(", ", c.friends) + " (.friend add|remove <ник>)");
                }
            }
            case ".toggle" -> NedotrogaClient.say(a.length > 1 ? Modules.toggle(a[1]) : ".toggle <модуль>");
            case ".bind" -> bind(a);
            case ".gps" -> gps(a);
            case ".coords" -> {
                var p = MinecraftClient.getInstance().player;
                if (p != null) {
                    String s = (int) Math.floor(p.getX()) + " " + (int) Math.floor(p.getY()) + " " + (int) Math.floor(p.getZ());
                    MinecraftClient.getInstance().keyboard.setClipboard(s);
                    NedotrogaClient.say("Координаты скопированы: " + s);
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private static void bind(String[] a) {
        Config c = Config.I;
        if (a.length == 2 && a[1].equals("list")) {
            if (c.binds.isEmpty()) NedotrogaClient.say("Биндов нет");
            c.binds.forEach((name, key) -> NedotrogaClient.say(name + " → " + keyName(key)));
        } else if (a.length == 3 && a[1].equals("remove")) {
            c.binds.remove(a[2]);
            Config.save();
            NedotrogaClient.say("Бинд убран: " + a[2]);
        } else if (a.length == 3 && keyCode(a[1]) != -1 && Modules.NAMES.contains(a[2])) {
            c.binds.put(a[2], keyCode(a[1]));
            Config.save();
            NedotrogaClient.say(a[2] + " → " + a[1].toUpperCase(Locale.ROOT));
        } else {
            NedotrogaClient.say("Пример: .bind h hitbox (клавиши: a-z, 0-9, f1-f12)");
        }
    }

    private static void gps(String[] a) {
        Config c = Config.I;
        var p = MinecraftClient.getInstance().player;
        try {
            if (a.length == 2 && a[1].equals("event") && ServerHelper.eventPoint() != null) {
                c.gpsX = ServerHelper.eventPoint()[0];
                c.gpsZ = ServerHelper.eventPoint()[1];
                c.gpsOn = true;
            } else if (a.length == 2 && a[1].equals("off")) {
                c.gpsOn = false;
            } else if (a.length == 2 && a[1].equals("here") && p != null) {
                c.gpsX = (int) Math.floor(p.getX());
                c.gpsZ = (int) Math.floor(p.getZ());
                c.gpsOn = true;
            } else if (a.length == 3) {
                c.gpsX = Integer.parseInt(a[1]);
                c.gpsZ = Integer.parseInt(a[2]);
                c.gpsOn = true;
            } else {
                NedotrogaClient.say("Пример: .gps 100 -250");
                return;
            }
        } catch (NumberFormatException e) {
            NedotrogaClient.say("Координаты должны быть целыми числами");
            return;
        }
        Config.save();
        NedotrogaClient.say(c.gpsOn ? "GPS: " + c.gpsX + " " + c.gpsZ : "GPS выключен");
    }

    private static int keyCode(String s) {
        if (s.length() == 1) {
            char ch = s.charAt(0);
            if (ch >= 'a' && ch <= 'z') return GLFW.GLFW_KEY_A + (ch - 'a');
            if (ch >= '0' && ch <= '9') return GLFW.GLFW_KEY_0 + (ch - '0');
        }
        if (s.matches("f([1-9]|1[0-2])")) return GLFW.GLFW_KEY_F1 + Integer.parseInt(s.substring(1)) - 1;
        return -1;
    }

    private static String keyName(int code) {
        if (code >= GLFW.GLFW_KEY_F1 && code <= GLFW.GLFW_KEY_F12) return "F" + (code - GLFW.GLFW_KEY_F1 + 1);
        return String.valueOf((char) code);
    }
}
