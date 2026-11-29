package ru.nedotroga.nv;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Все настройки. Файл: .minecraft/config/nedotroga_nv.json */
public class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nedotroga_nv.json");
    public static Config I = new Config();

    public boolean hud = true, killEffect = true, hitbox = true, hat = false, cape = false,
            aura = false, trail = false, sprint = false, durabilityWarn = true, deathPoint = true,
            jumpCircle = false, targetRing = true;
    public Map<String, int[]> hudPos = new HashMap<>();
    public int weather = 0;                 // 0 сервер, 1 ясно, 2 дождь, 3 гроза, 4 снег
    public int cosmeticColor = 0;
    public int handX = 0, handY = 0, handZ = 0;   // сотые доли блока
    public int handScale = 100, handRotX = 0, handRotY = 0, handRotZ = 0;
    public int swingSpeed = 100;            // проценты
    public boolean gpsOn = false;
    public int gpsX = 0, gpsZ = 0;
    public Map<String, Integer> binds = new HashMap<>();

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                Config c = GSON.fromJson(Files.readString(FILE), Config.class);
                if (c != null) I = c;
                if (I.binds == null) I.binds = new HashMap<>();
                if (I.hudPos == null) I.hudPos = new HashMap<>();
            }
        } catch (Exception e) {
            System.err.println("[NV] Не удалось прочитать конфиг: " + e);
        }
    }

    public static void save() {
        try {
            Files.writeString(FILE, GSON.toJson(I));
        } catch (Exception e) {
            System.err.println("[NV] Не удалось сохранить конфиг: " + e);
        }
    }
}
