package ru.nedotroga.nv;

import net.minecraft.client.gui.Click;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Меню: разделы слева, модули плитками. ЛКМ включает, ПКМ открывает настройки. */
public class Menu extends Screen {
    public static final String[] WEATHER = {"как на сервере", "ясно", "дождь", "гроза", "снег"};
    private static final String[] PATTERNS = {"градиент", "полосы", "шахматы", "волны", "зигзаг", "звёзды", "логотип NV"};
    private static final String[] AURAS = {"выкл", "кольца", "спираль", "звезда", "призрак", "комета", "молния", "сфера", "по очереди"};
    private static final String[] EARS = {"выкл", "кошачьи", "лисьи", "заячьи", "волчьи"};
    private static final String[] TAILS = {"выкл", "кошачий", "лисий", "волчий", "заячий"};
    private static final String[] SKIES = {"выкл", "туманность", "северное сияние", "галактика", "закат", "лава"};
    private static final String[] CATEGORIES = {"Бой", "Эффекты", "Косметика", "HUD", "Мир", "Серверы", "Новый год", "Настройки"};
    private static final int W = 424, H = 254, SIDE = 100, ROW = 26, CARD_H = 40;
    private static final int BG = 0xF50E0E14, SIDEBAR = 0xF514141C, CARD = 0xFF191922, HOVER = 0xFF252533,
            WHITE = 0xFFFFFFFF, GRAY = 0xFF85859A;
    private static int tab;

    private static int accent() {
        return 0xFF000000 | Effects.palette(Config.I.menuAccent);
    }

    private enum Kind { SWITCH, SLIDER, CHOICE }

    private static final class Option {
        Kind kind;
        String name;
        Supplier<Boolean> on;
        Supplier<Integer> get;
        Consumer<Integer> set;
        Supplier<String> label;
        Runnable click;
        int min, max;
    }

    /** Плитка: функция, её переключатель (может не быть) и настройки. */
    private record Module(int category, String name, String info, Supplier<Boolean> on, Runnable click, List<Option> settings) {}

    private final List<Module> modules = new ArrayList<>();
    private Module opened;
    private Option dragged;
    private TextFieldWidget search;
    private String query = "";
    private int scroll;

    public Menu() {
        super(Text.literal("Nedotroga Visuals-NV"));
        Config c = Config.I;

        // ---------- бой ----------
        add(0, "Удар: частицы", "эффекты при ударе и крите", null, null,
                choice("Частицы при ударе", () -> Pvp.PARTICLES[Math.floorMod(c.hitParticle, 9)], () -> c.hitParticle = Math.floorMod(c.hitParticle + 1, 9)),
                choice("Частицы при крите", () -> Pvp.PARTICLES[Math.floorMod(c.critParticle, 9)], () -> c.critParticle = Math.floorMod(c.critParticle + 1, 9)),
                choice("Аура при ударе", () -> AURAS[Math.floorMod(c.hitAura, 9)], () -> c.hitAura = Math.floorMod(c.hitAura + 1, 9)));
        add(0, "Звук удара", "13 звуков на выбор", null, null,
                choice("Звук", () -> Ambient.SOUNDS[Math.floorMod(c.hitSound, Ambient.SOUNDS.length)], () -> {
                    c.hitSound = Math.floorMod(c.hitSound + 1, Ambient.SOUNDS.length);
                    Ambient.hitSound(MinecraftClient.getInstance());
                }),
                slider("Громкость", () -> c.hitVolume, v -> c.hitVolume = v, 10, 100),
                slider("Высота", () -> c.hitPitch, v -> c.hitPitch = v, 50, 200));
        flag(0, "Метка попадания", "крестик при ударе", () -> c.hitMarker, () -> c.hitMarker = !c.hitMarker);
        flag(0, "Круг заряда", "готовность удара у прицела", () -> c.cooldownRing, () -> c.cooldownRing = !c.cooldownRing);
        flag(0, "Перезарядка", "таймеры предметов", () -> c.cooldownHud, () -> c.cooldownHud = !c.cooldownHud);
        flag(0, "Счётчик тотемов", "сколько снесли тотемов", () -> c.popCounter, () -> c.popCounter = !c.popCounter);
        flag(0, "Инфо о цели", "здоровье, броня, дистанция", () -> c.targetExtra, () -> c.targetExtra = !c.targetExtra);
        flag(0, "Дистанция удара", "с какого расстояния попали", () -> c.reachInfo, () -> c.reachInfo = !c.reachInfo);
        flag(0, "Броня на исходе", "предупреждение в чат", () -> c.armorWarn, () -> c.armorWarn = !c.armorWarn);
        flag(0, "Цифры урона", "над ударенной целью", () -> c.damageNumbers, () -> c.damageNumbers = !c.damageNumbers);
        add(0, "Кольцо на цели", "подсветка того, кого бьёте", () -> c.targetRing, () -> Modules.toggle("targetring"),
                toggle("Призраки вместо кольца", () -> c.ghostTarget, () -> c.ghostTarget = !c.ghostTarget));
        add(0, "Хитбоксы", "зелёный: можно бить", () -> c.hitbox, () -> Modules.toggle("hitbox"));
        add(0, "Круг удара", "радиус атаки под ногами", () -> c.hitRange, () -> Modules.toggle("hitrange"));
        add(0, "Авто-бег", "спринт без клавиши", () -> c.sprint, () -> Modules.toggle("sprint"));

        // ---------- эффекты ----------
        add(1, "Эффект убийства", "шахед, душа и другие", () -> c.killEffect, () -> Modules.toggle("killeffect"),
                choice("Вид", () -> Effects.KILLS[Math.floorMod(c.killStyle, 6)], () -> c.killStyle = Math.floorMod(c.killStyle + 1, 6)),
                choice("Проверить", () -> "показать", () -> {
                    var player = MinecraftClient.getInstance().player;
                    if (player != null) {
                        Effects.killEffect(MinecraftClient.getInstance(), player.getEyePos().add(player.getRotationVec(1f).multiply(7)));
                        close();
                    }
                }));
        add(1, "Анимация удара", "6 вариантов и 3D-след", null, null,
                choice("Анимация", () -> Effects.ANIMS[Math.floorMod(c.attackAnim, 6)], () -> c.attackAnim = Math.floorMod(c.attackAnim + 1, 6)),
                toggle("3D-след взмаха", () -> c.slash3d, () -> c.slash3d = !c.slash3d),
                slider("Скорость взмаха", () -> c.swingSpeed, v -> c.swingSpeed = v, 30, 300));
        flag(1, "Вспышка тотема", "волна и искры", () -> c.totemFx, () -> c.totemFx = !c.totemFx);
        add(1, "Круги при прыжке", "кольцо под ногами", () -> c.jumpCircle, () -> Modules.toggle("jumpcircle"));
        flag(1, "Волна приземления", "после падения", () -> c.landWave, () -> c.landWave = !c.landWave);
        flag(1, "Следы снарядов", "светящийся шлейф", () -> c.projectileTrail, () -> c.projectileTrail = !c.projectileTrail);

        // ---------- косметика ----------
        add(2, "Плащ", "узоры на выбор", () -> c.cape, () -> Modules.toggle("cape"),
                choice("Узор", () -> PATTERNS[Math.floorMod(c.capePattern, 7)], () -> c.capePattern = Math.floorMod(c.capePattern + 1, 7)));
        add(2, "Конус", "полупрозрачная шляпа", () -> c.hat, () -> Modules.toggle("hat"),
                slider("Ширина", () -> c.hatRadius, v -> c.hatRadius = v, 20, 120),
                slider("Высота", () -> c.hatHeight, v -> c.hatHeight = v, 5, 100),
                slider("Плотность", () -> c.hatAlpha, v -> c.hatAlpha = v, 30, 255),
                slider("Грани", () -> c.hatSides, v -> c.hatSides = v, 3, 48));
        add(2, "Крылья", "за спиной", () -> c.wings, () -> Modules.toggle("wings"));
        add(2, "Нимб", "светящееся кольцо", () -> c.halo, () -> Modules.toggle("halo"));
        add(2, "Корона", "золотая с камнями", () -> c.crown, () -> Modules.toggle("crown"));
        add(2, "Рога", "демонские или оленьи", null, null,
                choice("Вид", () -> Cosmetics.HORNS[Math.floorMod(c.horns, 3)], () -> c.horns = Math.floorMod(c.horns + 1, 3)));
        add(2, "Шарф", "развевается на бегу", () -> c.scarf, () -> Modules.toggle("scarf"));
        flag(2, "Катана", "меч за спиной", () -> c.katana, () -> c.katana = !c.katana);
        flag(2, "Магический круг", "руны под ногами", () -> c.magicCircle, () -> c.magicCircle = !c.magicCircle);
        flag(2, "Бабочки", "летают вокруг", () -> c.butterflies, () -> c.butterflies = !c.butterflies);
        add(2, "Питомец-дух", "летит рядом", () -> c.pet, () -> Modules.toggle("pet"));
        add(2, "Кристаллы", "кружат по орбите", () -> c.orbit, () -> Modules.toggle("orbit"));
        add(2, "Фурри", "уши, хвост, усы, лапки", null, null,
                choice("Уши", () -> EARS[Math.floorMod(c.ears, 5)], () -> c.ears = Math.floorMod(c.ears + 1, 5)),
                choice("Хвост", () -> TAILS[Math.floorMod(c.tail, 5)], () -> c.tail = Math.floorMod(c.tail + 1, 5)),
                toggle("Носик и усы", () -> c.whiskers, () -> c.whiskers = !c.whiskers),
                toggle("Следы лапок", () -> c.paws, () -> c.paws = !c.paws));
        add(2, "След", "шлейф за игроком", () -> c.trail, () -> Modules.toggle("trail"));
        add(2, "Аура оружия", "частицы у оружия", () -> c.aura, () -> Modules.toggle("aura"));
        add(2, "Цвет косметики", "общий цвет", null, null,
                color("Цвет", () -> c.cosmeticColor, v -> c.cosmeticColor = v));

        // ---------- HUD ----------
        add(3, "HUD", "вид и расположение", () -> c.hud, () -> Modules.toggle("hud"),
                choice("Тема", () -> Hud.THEMES[Math.floorMod(c.hudTheme, Hud.THEMES.length)], () -> c.hudTheme = Math.floorMod(c.hudTheme + 1, Hud.THEMES.length)),
                slider("Плотность фона %", () -> c.hudOpacity, v -> c.hudOpacity = v, 0, 100),
                choice("Двигать и менять размер", () -> "открыть", () -> MinecraftClient.getInstance().setScreen(new ChatScreen("", false))),
                choice("Позиции", () -> "сбросить", () -> {
                    c.hudPos.clear();
                    c.hudScale.clear();
                }));
        List<Option> elements = new ArrayList<>();
        for (int e = 0; e < Hud.IDS.length; e++) {
            String id = Hud.IDS[e], name = Hud.NAMES[e];
            elements.add(toggle("Показывать: " + name, () -> !c.hudHidden.getOrDefault(id, false),
                    () -> c.hudHidden.put(id, !c.hudHidden.getOrDefault(id, false))));
            elements.add(choice("Цвет: " + name, () -> {
                int own = c.hudColors.getOrDefault(id, -1);
                return own < 0 ? "общий" : Effects.COLOR_NAMES[own % Effects.COLORS.length];
            }, () -> {
                int next = c.hudColors.getOrDefault(id, -1) + 1;
                c.hudColors.put(id, next >= Effects.COLORS.length ? -1 : next);
            }));
        }
        modules.add(new Module(3, "Элементы", "показ и цвет каждого", null, null, elements));
        add(3, "Dynamic Island", "панель сверху", () -> c.island, () -> Modules.toggle("island"));
        flag(3, "Staff List", "модерация в сети", () -> c.staffList, () -> c.staffList = !c.staffList);
        add(3, "Горячие клавиши", "список биндов", () -> c.hotkeys, () -> Modules.toggle("hotkeys"));
        add(3, "Инвентарь", "виден на экране", () -> c.inventory, () -> Modules.toggle("inventory"));
        flag(3, "Запасы", "тотемы, яблоки, стрелы", () -> c.supplies, () -> c.supplies = !c.supplies);
        flag(3, "Клавиши WASD", "что нажато", () -> c.keystrokes, () -> c.keystrokes = !c.keystrokes);
        flag(3, "Пинг и скорость", "соединение и бег", () -> c.netInfo, () -> c.netInfo = !c.netInfo);
        flag(3, "Статистика", "убийства и смерти", () -> c.stats, () -> c.stats = !c.stats);
        flag(3, "Компас", "стороны света", () -> c.compass, () -> c.compass = !c.compass);
        flag(3, "Список модулей", "что включено", () -> c.moduleList, () -> c.moduleList = !c.moduleList);
        flag(3, "Мало здоровья", "красная тревога", () -> c.healthAlert, () -> c.healthAlert = !c.healthAlert);
        add(3, "Игроки рядом", "список поблизости", () -> c.social, () -> Modules.toggle("social"));

        // ---------- мир ----------
        add(4, "Небо", "плавные шейдеры", null, null,
                choice("Небо", () -> SKIES[Math.floorMod(c.sky, 6)], () -> c.sky = Math.floorMod(c.sky + 1, 6)),
                flagOption("Падающие звёзды ночью", () -> c.shootingStars, () -> c.shootingStars = !c.shootingStars));
        add(4, "Погода и время", "только у вас", null, null,
                choice("Погода", () -> WEATHER[Math.floorMod(c.weather, 5)], () -> c.weather = Math.floorMod(c.weather + 1, 5)),
                choice("Время суток", () -> Ambient.TIMES[Math.floorMod(c.time, 5)], () -> c.time = Math.floorMod(c.time + 1, 5)),
                choice("Частицы вокруг", () -> Ambient.PARTICLES[Math.floorMod(c.ambient, 5)], () -> c.ambient = Math.floorMod(c.ambient + 1, 5)));
        add(4, "Full Bright", "светло в темноте", () -> c.fullbright, () -> Modules.toggle("fullbright"));
        flag(4, "Подсветка блока", "на который смотрите", () -> c.blockOutline, () -> c.blockOutline = !c.blockOutline);
        add(4, "GPS", "стрелка и маяк", null, null,
                flagOption("Маяк на точке", () -> c.gpsBeacon, () -> c.gpsBeacon = !c.gpsBeacon),
                flagOption("Точка смерти", () -> c.deathPoint, () -> c.deathPoint = !c.deathPoint),
                color("Цвет GPS", () -> c.gpsColor, v -> c.gpsColor = v));
        add(4, "Огонь на экране", "не закрывает обзор", null, null,
                slider("Опустить %", () -> c.lowFire, v -> c.lowFire = v, 0, 100));
        flag(4, "Без тряски", "камера при уроне", () -> c.noHurtCam, () -> c.noHurtCam = !c.noHurtCam);

        // ---------- серверы ----------
        add(5, "Режим сервера", "прячет рискованные функции", null, null,
                choice("Когда включать", () -> ServerHelper.MODES[Math.floorMod(c.safeMode, 3)], () -> c.safeMode = Math.floorMod(c.safeMode + 1, 3)));
        flag(5, "Ивенты из чата", "уведомление и звук", () -> c.eventAlerts, () -> c.eventAlerts = !c.eventAlerts);
        flag(5, "Мои таймеры", ".timer 10 название", () -> c.timers, () -> c.timers = !c.timers);
        flag(5, "Экран серверов", "в стиле PS5", () -> c.ps5Servers, () -> c.ps5Servers = !c.ps5Servers);

        // ---------- новый год ----------
        add(6, "Новый год", "оформление мода", () -> c.newYear, () -> Modules.toggle("newyear"),
                flagOption("Лёгкое (слабый ПК)", () -> c.liteFestive, () -> c.liteFestive = !c.liteFestive),
                flagOption("Новогоднее главное меню", () -> c.nyMenu, () -> c.nyMenu = !c.nyMenu),
                flagOption("Отсчёт до Нового года", () -> c.countdown, () -> c.countdown = !c.countdown));
        add(6, "3D-ёлка", "ставится перед вами", () -> c.tree, () -> Modules.toggle("tree"));
        add(6, "Шапка Санты", "видна в F5", () -> c.santaHat, () -> Modules.toggle("santahat"));
        add(6, "Салют", "в небе вокруг", () -> c.salute, () -> Modules.toggle("salute"));
        add(6, "Снег", "падает и лежит на траве", () -> c.weather == 4, () -> c.weather = c.weather == 4 ? 0 : 4);

        // ---------- настройки ----------
        add(7, "Фон меню", "новогодняя картинка", () -> c.menuScene, () -> c.menuScene = !c.menuScene);
        add(7, "Цвет меню", "акцент", null, null, color("Цвет", () -> c.menuAccent, v -> c.menuAccent = v));
        add(7, "Руки", "положение и размер", null, null,
                slider("X", () -> c.handX, v -> c.handX = v, -100, 100),
                slider("Y", () -> c.handY, v -> c.handY = v, -100, 100),
                slider("Z", () -> c.handZ, v -> c.handZ = v, -100, 100),
                slider("Размер", () -> c.handScale, v -> c.handScale = v, 30, 200),
                slider("Поворот X", () -> c.handRotX, v -> c.handRotX = v, -180, 180),
                slider("Поворот Y", () -> c.handRotY, v -> c.handRotY = v, -180, 180),
                slider("Поворот Z", () -> c.handRotZ, v -> c.handRotZ = v, -180, 180),
                choice("Всё о руках", () -> "сбросить", () -> {
                    c.handX = c.handY = c.handZ = c.handRotX = c.handRotY = c.handRotZ = 0;
                    c.handScale = c.swingSpeed = 100;
                }));
        add(7, "Экран", "формат и приближение", null, null,
                choice("Соотношение сторон", () -> Screens.ASPECTS[Math.floorMod(c.aspect, 5)], () -> c.aspect = Math.floorMod(c.aspect + 1, 5)),
                slider("Своё соотношение x100", () -> c.aspectCustom, v -> {
                    c.aspectCustom = v;
                    c.aspect = 4;
                }, 100, 250),
                slider("Zoom (клавиша C)", () -> c.zoom, v -> c.zoom = v, 2, 10));
        add(7, "Анимации меню", "чат, таб, хотбар", () -> c.animations, () -> Modules.toggle("animations"));
        flag(7, "Поломка предмета", "предупреждать", () -> c.durabilityWarn, () -> c.durabilityWarn = !c.durabilityWarn);
        add(7, "FPS Boost", "лёгкая графика", () -> c.fpsBoost, () -> Modules.toggle("fpsboost"),
                choice("Слабый ПК", () -> "применить", () -> Optimizer.apply(false)),
                choice("Очень слабый ПК", () -> "применить", () -> Optimizer.apply(true)));
    }

    private void add(int category, String name, String info, Supplier<Boolean> on, Runnable click, Option... settings) {
        modules.add(new Module(category, name, info, on, click, List.of(settings)));
    }

    private void flag(int category, String name, String info, Supplier<Boolean> on, Runnable click) {
        add(category, name, info, on, click);
    }

    private static Option flagOption(String name, Supplier<Boolean> on, Runnable click) {
        return toggle(name, on, click);
    }

    @Override
    protected void init() {
        search = new TextFieldWidget(textRenderer, left() + W - 142, top() + 9, 132, 16, Text.literal("Поиск"));
        search.setText(query);
        search.setChangedListener(text -> {
            query = text;
            opened = null;
            scroll = 0;
        });
        addDrawableChild(search); // принимает ввод, а рисуем поле сами
        setInitialFocus(search);
    }

    /** Модули раздела или результаты поиска по всем разделам. */
    private List<Module> shown() {
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<Module> found = new ArrayList<>();
        for (Module m : modules) {
            boolean match = q.isEmpty() ? m.category() == tab
                    : (m.name() + " " + m.info()).toLowerCase(Locale.ROOT).contains(q)
                    || m.settings().stream().anyMatch(o -> o.name.toLowerCase(Locale.ROOT).contains(q));
            if (match) found.add(m);
        }
        return found;
    }

    private static Option color(String name, Supplier<Integer> get, Consumer<Integer> set) {
        return choice(name, () -> Effects.COLOR_NAMES[Math.floorMod(get.get(), Effects.COLORS.length)],
                () -> set.accept(Math.floorMod(get.get() + 1, Effects.COLORS.length)));
    }

    private static Option module(String name, String id, Supplier<Boolean> on) {
        return toggle(name, on, () -> Modules.toggle(id));
    }

    private static Option toggle(String name, Supplier<Boolean> on, Runnable click) {
        Option o = new Option();
        o.kind = Kind.SWITCH;
        o.name = name;
        o.on = on;
        o.click = click;
        return o;
    }

    private static Option choice(String name, Supplier<String> label, Runnable click) {
        Option o = new Option();
        o.kind = Kind.CHOICE;
        o.name = name;
        o.label = label;
        o.click = click;
        return o;
    }

    private static Option slider(String name, Supplier<Integer> get, Consumer<Integer> set, int min, int max) {
        Option o = new Option();
        o.kind = Kind.SLIDER;
        o.name = name;
        o.get = get;
        o.set = set;
        o.min = min;
        o.max = max;
        return o;
    }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }
    private int listX() { return left() + SIDE + 8; }
    private int listY() { return top() + 36; }
    private int listWidth() { return W - SIDE - 16; }
    private int cardWidth() { return (listWidth() - 6) / 2; }
    private int visibleCards() { return 5; }
    private int visibleRows() { return 7; }

    private static final Style FONT = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("nedotroga_nv", "ui")));
    private final Map<Object, Float> knobs = new HashMap<>();
    private final Map<Object, Float> hovers = new HashMap<>();
    private float open, tabY = -1, scrollNow, step, fade = 1f;
    private long lastFrame;

    private static Text styled(String text) {
        return Text.literal(text).setStyle(FONT);
    }

    private int textWidth(String text) {
        return textRenderer.getWidth(styled(text));
    }

    private void text(DrawContext g, String text, int x, int y, int color) {
        g.drawText(textRenderer, styled(text), x, y, faded(color), false);
    }

    private int faded(int color) {
        int alpha = Math.max(5, (int) ((color >>> 24) * fade));
        return (alpha << 24) | (color & 0xFFFFFF);
    }

    private static int blend(int a, int b, float k) {
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int from = (a >>> shift) & 255, to = (b >>> shift) & 255;
            result |= (from + (int) ((to - from) * k)) << shift;
        }
        return result;
    }

    /** Приближает значение к цели независимо от FPS. */
    private float ease(float now, float target) {
        return now + (target - now) * step;
    }

    /** Скруглённый прямоугольник в настоящих пикселях экрана, со сглаженными краями. */
    private void round(DrawContext g, float x, float y, float w, float h, float radius, int color) {
        int scale = Math.max(1, client.getWindow().getScaleFactor());
        int pw = Math.round(w * scale), ph = Math.round(h * scale);
        if (pw <= 0 || ph <= 0) return;
        int r = Math.min(Math.round(radius * scale), Math.min(pw, ph) / 2);
        int c = faded(color), alpha = c >>> 24;
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(x, y);
        g.getMatrices().scale(1f / scale, 1f / scale);
        g.fill(0, r, pw, ph - r, c);
        for (int row = 0; row < r; row++) {
            double dy = r - row - 0.5;
            double inset = r - Math.sqrt(r * r - dy * dy);
            int whole = (int) inset;
            int edge = ((int) (alpha * (1 - (inset - whole))) << 24) | (c & 0xFFFFFF);
            for (int line : new int[]{row, ph - 1 - row}) {
                g.fill(whole, line, whole + 1, line + 1, edge);
                g.fill(whole + 1, line, pw - whole - 1, line + 1, c);
                g.fill(pw - whole - 1, line, pw - whole, line + 1, edge);
            }
        }
        g.getMatrices().popMatrix();
    }

    private void small(DrawContext g, String value, float x, float y, int color) {
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(x, y);
        g.getMatrices().scale(0.8f, 0.8f);
        text(g, value, 0, 0, color);
        g.getMatrices().popMatrix();
    }

    private String fit(String value, int max) {
        while (value.length() > 1 && textWidth(value) > max) value = value.substring(0, value.length() - 1);
        return value;
    }

    @Override
    public void renderBackground(DrawContext g, int mouseX, int mouseY, float delta) {
        if (Config.I.newYear && Config.I.menuScene) {
            Festive.scene(g, width, height, false); // готовая картинка, без падающего снега
            g.fill(0, 0, width, height, 0x40000000);
        } else {
            g.fill(0, 0, width, height, (int) (0x90 * open) << 24);
        }
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float seconds = lastFrame == 0 ? 0.016f : Math.min(0.05f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        step = 1 - (float) Math.exp(-seconds * 16);
        open = Math.min(1f, open + seconds * 5);
        float smooth = 1 - (1 - open) * (1 - open) * (1 - open);
        fade = smooth;

        g.getMatrices().pushMatrix();
        g.getMatrices().translate(width / 2f, height / 2f);
        g.getMatrices().scale(0.9f + 0.1f * smooth, 0.9f + 0.1f * smooth);
        g.getMatrices().translate(-width / 2f, -height / 2f);

        Config c = Config.I;
        int x = left(), y = top();
        round(g, x - 1, y - 1, W + 2, H + 2, 12, (accent() & 0xFFFFFF) | 0x50000000);
        round(g, x, y, W, H, 11, BG);
        round(g, x + 4, y + 4, SIDE - 4, H - 8, 9, SIDEBAR);
        round(g, x + 11, y + 10, 18, 18, 6, accent());
        text(g, "NV", x + 14, y + 14, WHITE);
        text(g, "Nedotroga", x + 34, y + 10, WHITE);
        small(g, "Visuals", x + 34, y + 21, GRAY);

        float wantedTab = y + 36 + tab * 22;
        tabY = tabY < 0 ? wantedTab : ease(tabY, wantedTab);
        if (query.isBlank()) {
            round(g, x + 9, tabY, SIDE - 14, 19, 6, HOVER);
            round(g, x + 11, tabY + 5, 2, 9, 1, accent());
        }
        for (int i = 0; i < CATEGORIES.length; i++) {
            text(g, CATEGORIES[i], x + 19, y + 41 + i * 22, i == tab && query.isBlank() ? WHITE : GRAY);
        }

        // заголовок и поиск
        String title = opened != null ? "‹  " + opened.name() : query.isBlank() ? CATEGORIES[tab] : "Найдено";
        text(g, title, listX() + 2, y + 13, WHITE);
        int sx = x + W - 142, sy = y + 8;
        round(g, sx, sy, 132, 18, 7, search.isFocused() ? HOVER : CARD);
        String typed = query.length() > 20 ? query.substring(query.length() - 20) : query;
        boolean cursor = search.isFocused() && (System.currentTimeMillis() / 500) % 2 == 0;
        text(g, query.isEmpty() ? (cursor ? "|" : "Поиск...") : typed + (cursor ? "|" : ""), sx + 8, sy + 4,
                query.isEmpty() ? GRAY : WHITE);

        scrollNow = ease(scrollNow, scroll);
        if (opened == null) cards(g, mouseX, mouseY);
        else settings(g, mouseX, mouseY);

        String hint = opened != null ? "Esc или ПКМ: назад"
                : ServerHelper.safe() ? "Режим сервера: рискованные функции отключены" : "ЛКМ: вкл/выкл    ПКМ: настройки";
        small(g, hint, listX() + 2, y + H - 12, ServerHelper.safe() ? 0xFFFFC43D : GRAY);
        if (c.newYear) Festive.garland(g, x + 6, y - 16, W - 12);
        g.getMatrices().popMatrix();
    }

    private void cards(DrawContext g, int mouseX, int mouseY) {
        List<Module> list = shown();
        g.enableScissor(listX(), listY(), listX() + listWidth(), listY() + visibleCards() * CARD_H);
        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int cx = listX() + (i % 2) * (cardWidth() + 6), cw = cardWidth();
            float cy = listY() + (i / 2 - scrollNow) * CARD_H;
            if (cy <= listY() - CARD_H || cy >= listY() + visibleCards() * CARD_H) continue;
            boolean over = mouseX >= cx && mouseX < cx + cw && mouseY >= cy && mouseY < cy + CARD_H - 4;
            float hover = ease(hovers.getOrDefault(m, 0f), over ? 1f : 0f);
            hovers.put(m, hover);
            boolean on = m.on() != null && m.on().get();
            float k = ease(knobs.getOrDefault(m, on ? 1f : 0f), on ? 1f : 0f);
            knobs.put(m, k);

            round(g, cx, cy, cw, CARD_H - 4, 8, blend(blend(CARD, HOVER, hover), 0xFF000000 | accent(), k * 0.16f));
            round(g, cx, cy + 10, 2, 16, 1, blend(0x00000000, accent(), k));
            g.getMatrices().pushMatrix();
            g.getMatrices().translate(0, cy);
            text(g, fit(m.name(), cw - (m.on() != null ? 40 : 22)), cx + 9, 7, WHITE);
            small(g, fit(m.info(), (int) ((cw - 18) / 0.8f)), cx + 9, 22, GRAY);
            if (m.on() != null) {
                round(g, cx + cw - 29, 6.5f, 21, 11, 5.5f, blend(0xFF333344, accent(), k));
                round(g, cx + cw - 27.5f + 10 * k, 8, 8, 8, 4, WHITE);
                if (!m.settings().isEmpty()) small(g, "•••", cx + cw - 22, 21, GRAY);
            } else {
                text(g, "›", cx + cw - 13, 7, accent());
            }
            g.getMatrices().popMatrix();
        }
        g.disableScissor();
    }

    private void settings(DrawContext g, int mouseX, int mouseY) {
        List<Option> options = opened.settings();
        g.enableScissor(listX(), listY(), listX() + listWidth(), listY() + visibleRows() * ROW);
        for (int i = 0; i < options.size(); i++) {
            float ry = listY() + (i - scrollNow) * ROW;
            if (ry <= listY() - ROW || ry >= listY() + visibleRows() * ROW) continue;
            row(g, options.get(i), listX(), ry, listWidth(), mouseX, mouseY);
        }
        g.disableScissor();
    }
    private void row(DrawContext g, Option o, int rx, float ry, int rw, int mouseX, int mouseY) {
        boolean over = mouseX >= rx && mouseX < rx + rw && mouseY >= ry && mouseY < ry + ROW - 3;
        float hover = ease(hovers.getOrDefault(o, 0f), over ? 1f : 0f);
        hovers.put(o, hover);
        round(g, rx, ry, rw, ROW - 3, 7, blend(CARD, HOVER, hover));
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(0, ry); // дробный сдвиг даёт плавную прокрутку
        text(g, o.name, rx + 9, 6, WHITE);
        if (o.kind == Kind.SWITCH) {
            boolean on = o.on.get();
            float k = ease(knobs.getOrDefault(o, on ? 1f : 0f), on ? 1f : 0f);
            knobs.put(o, k);
            round(g, rx + rw - 32, 5.5f, 24, 12, 6, blend(0xFF3A3A4C, accent(), k));
            round(g, rx + rw - 30.5f + 11 * k, 7, 9, 9, 4.5f, WHITE);
        } else if (o.kind == Kind.SLIDER) {
            int bx = rx + rw - 110, bw = 74;
            float target = (o.get.get() - o.min) / (float) (o.max - o.min);
            float k = ease(knobs.getOrDefault(o, target), target);
            knobs.put(o, k);
            round(g, bx, 10, bw, 3, 1.5f, 0xFF3A3A4C);
            round(g, bx, 10, Math.max(3, bw * k), 3, 1.5f, accent());
            round(g, bx + bw * k - 4, 7.5f, 8, 8, 4, WHITE);
            String value = String.valueOf(o.get.get());
            text(g, value, rx + rw - 8 - textWidth(value), 6, GRAY);
        } else {
            String value = o.label.get();
            text(g, value, rx + rw - 8 - textWidth(value), 6, accent());
        }
        g.getMatrices().popMatrix();
    }

    private void slide(Option o, double mouseX) {
        double k = MathHelper.clamp((mouseX - (listX() + listWidth() - 110)) / 74.0, 0, 1);
        o.set.accept(o.min + (int) Math.round(k * (o.max - o.min)));
    }

    private void open(Module module) {
        opened = module;
        scroll = 0;
        scrollNow = 0;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        boolean rightButton = click.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT;
        for (int i = 0; i < CATEGORIES.length; i++) {
            int ty = top() + 36 + i * 22;
            if (mx >= left() && mx < left() + SIDE && my >= ty && my < ty + 19) {
                tab = i;
                search.setText("");
                open(null);
                return true;
            }
        }
        if (opened != null && (rightButton || (my < listY() && my >= top() && mx >= listX() && mx < left() + W - 146))) {
            open(null);
            return true;
        }
        if (mx >= listX() && mx < listX() + listWidth() && my >= listY() && my < listY() + visibleCards() * CARD_H) {
            if (opened == null) {
                int column = mx < listX() + cardWidth() + 3 ? 0 : 1;
                int i = (int) ((my - listY()) / CARD_H + scrollNow) * 2 + column;
                List<Module> list = shown();
                if (i >= 0 && i < list.size()) {
                    Module m = list.get(i);
                    int cx = listX() + column * (cardWidth() + 6);
                    double inside = (my - listY()) + scrollNow * CARD_H - (i / 2) * CARD_H;
                    boolean dots = mx >= cx + cardWidth() - 30 && inside >= 19;
                    if (!m.settings().isEmpty() && (rightButton || dots || m.on() == null)) open(m);
                    else if (m.on() != null && !rightButton) m.click().run();
                    Config.save();
                    return true;
                }
            } else if (my < listY() + visibleRows() * ROW) {
                int i = (int) ((my - listY()) / ROW + scrollNow);
                List<Option> options = opened.settings();
                if (i >= 0 && i < options.size()) {
                    Option o = options.get(i);
                    if (o.kind == Kind.SLIDER) {
                        dragged = o;
                        slide(o, mx);
                    } else {
                        o.click.run();
                    }
                    Config.save();
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (dragged == null) return super.mouseDragged(click, offsetX, offsetY);
        slide(dragged, click.x());
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragged != null) {
            dragged = null;
            Config.save();
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        int max = opened == null ? Math.max(0, (shown().size() + 1) / 2 - visibleCards())
                : Math.max(0, opened.settings().size() - visibleRows());
        scroll = MathHelper.clamp(scroll - (int) Math.signum(vertical), 0, max);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.getKeycode() == GLFW.GLFW_KEY_ESCAPE && opened != null) {
            open(null);
            return true;
        }
        if (input.getKeycode() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
