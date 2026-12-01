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
            jumpCircle = false, targetRing = true,
            wings = false, blur = false;
    public boolean crosshair = false, pvpHelper = false, fullbright = false, fpsBoost = false, hudMinimal = true;
    public int hitParticle = 1, critParticle = 4, crossStyle = 3, crossColor = 2, crossSize = 4, crossGap = 2, crossWidth = 1;
    public Map<String, Boolean> hudHidden = new HashMap<>();
    public Map<String, Integer> hudColors = new HashMap<>();
    public int[] saved; // настройки графики до FPS Boost
    public int ears = 0, tail = 0;
    public boolean whiskers = false, paws = false;
    public boolean social = false, hotkeys = false, island = true, hitRange = false, animations = true,
            inventory = false, quickLoot = true;
    public int sky = 0;
    public java.util.List<String> friends = new java.util.ArrayList<>();
    public int time = 0, ambient = 0, hitSound = 0;
    public boolean projectileTrail = false, keystrokes = false, ghostTarget = true;
    public int killStyle = 0, hitVolume = 60, hitPitch = 100;
    public boolean damageNumbers = true, stats = false, compass = false;
    public Map<String, Float> hudScale = new HashMap<>();
    public int hudOpacity = 55, attackAnim = 0;
    public boolean ps5Servers = true, slash3d = false, staffList = true, netInfo = true;
    public java.util.List<String> staffNames = new java.util.ArrayList<>();
    public boolean newYear = true, liteFestive = false, countdown = true, salute = false, santaHat = false, tree = false;
    public double treeX, treeY, treeZ;
    public boolean blockOutline = false, healthAlert = true, noHurtCam = false, moduleList = false, supplies = true,
            gpsBeacon = true, nyMenu = true;
    public boolean halo = false, crown = false, scarf = false, pet = false, orbit = false, shootingStars = false,
            landWave = false, totemFx = true, hitMarker = true, cooldownRing = false,
            popCounter = true, reachInfo = false, cooldownHud = true, armorWarn = true, targetExtra = true;
    public int horns = 0, safeMode = 0, hudTheme = 0, hudVersion = 0;
    public boolean eventAlerts = true, timers = true, menuScene = true, katana = false, magicCircle = false, butterflies = false;
    public int lowFire = 0, menuAccent = 4;
    public int capePattern = 0, hitAura = 4, hudColor = 4, gpsColor = 2;
    public int hatRadius = 62, hatHeight = 32, hatAlpha = 150, hatSides = 48;
    public int aspect = 0, aspectCustom = 160, zoom = 4, blurStrength = 50;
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
            if (!Files.exists(FILE)) {
                I.hudVersion = 3;
                I.hudOpacity = 72;
            } else {
                Config c = GSON.fromJson(Files.readString(FILE), Config.class);
                if (c != null) I = c;
                if (I.hudVersion < 3) { // новый HUD: старые позиции элементов не подходят
                    if (I.hudPos != null) I.hudPos.clear();
                    if (I.hudScale != null) I.hudScale.clear();
                    if (I.hudOpacity == 55) I.hudOpacity = 72;
                }
                I.hudVersion = 3;
                if (I.binds == null) I.binds = new HashMap<>();
                if (I.hudPos == null) I.hudPos = new HashMap<>();
                if (I.staffNames == null) I.staffNames = new java.util.ArrayList<>();
                if (I.friends == null) I.friends = new java.util.ArrayList<>();
                if (I.hudHidden == null) I.hudHidden = new HashMap<>();
                if (I.hudColors == null) I.hudColors = new HashMap<>();
                if (I.hudScale == null) I.hudScale = new HashMap<>();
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
