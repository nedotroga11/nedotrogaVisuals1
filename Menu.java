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

/** Тёмное меню: разделы слева, карточки модулей справа. */
public class Menu extends Screen {
    public static final String[] WEATHER = {"как на сервере", "ясно", "дождь", "гроза", "снег"};
    private static final String[] PATTERNS = {"градиент", "полосы", "шахматы", "волны", "зигзаг", "звёзды", "логотип NV"};
    private static final String[] AURAS = {"выкл", "кольца", "спираль", "звезда", "призрак", "комета", "молния", "сфера", "по очереди"};
    private static final String[] EARS = {"выкл", "кошачьи", "лисьи", "заячьи", "волчьи"};
    private static final String[] TAILS = {"выкл", "кошачий", "лисий", "волчий", "заячий"};
    private static final String[] SKIES = {"выкл", "туманность", "северное сияние", "галактика", "закат", "лава"};
    private TextFieldWidget search;
    private String query = "";
    private static final int W = 360, H = 240, SIDE = 92, ROW = 26;
    private static final int BG = 0xF0111117, SIDEBAR = 0xF016161F, CARD = 0xFF1C1C27, HOVER = 0xFF262636,
            WHITE = 0xFFFFFFFF, GRAY = 0xFF8C8CA0;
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

    private record Tab(String name, List<Option> options) {}

    private final List<Tab> tabs = new ArrayList<>();
    private Option dragged;
    private int scroll;

    public Menu() {
        super(Text.literal("Nedotroga Visuals-NV"));
        Config c = Config.I;
        tabs.add(new Tab("HUD", List.of(
                module("HUD на экране", "hud", () -> c.hud),
                toggle("Минималистичный HUD", () -> c.hudMinimal, () -> c.hudMinimal = !c.hudMinimal),
                slider("Плотность фона HUD % (меньше = прозрачнее)", () -> c.hudOpacity, v -> c.hudOpacity = v, 0, 100),
                toggle("Тревога при низком HP", () -> c.healthAlert, () -> c.healthAlert = !c.healthAlert),
                toggle("Запасы: тотемы, яблоки, стрелы", () -> c.supplies, () -> c.supplies = !c.supplies),
                toggle("Список включённых модулей", () -> c.moduleList, () -> c.moduleList = !c.moduleList),
                color("Цвет меню", () -> c.menuAccent, v -> c.menuAccent = v),
                toggle("Staff List", () -> c.staffList, () -> c.staffList = !c.staffList),
                toggle("Пинг и скорость", () -> c.netInfo, () -> c.netInfo = !c.netInfo),
                color("Общий цвет HUD", () -> c.hudColor, v -> c.hudColor = v),
                color("Цвет GPS", () -> c.gpsColor, v -> c.gpsColor = v),
                choice("Двигать и менять размер", () -> "открыть", () -> MinecraftClient.getInstance().setScreen(new ChatScreen("", false))),
                choice("Позиции HUD", () -> "сбросить", () -> {
                    c.hudPos.clear();
                    c.hudScale.clear();
                }),
                module("Авто-бег", "sprint", () -> c.sprint),
                toggle("Предупреждать о поломке", () -> c.durabilityWarn, () -> c.durabilityWarn = !c.durabilityWarn),
                toggle("GPS на точку смерти", () -> c.deathPoint, () -> c.deathPoint = !c.deathPoint))));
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
        tabs.add(new Tab("Элементы", elements));
        tabs.add(new Tab("Бой", List.of(
                toggle("Счётчик тотемов", () -> c.popCounter, () -> c.popCounter = !c.popCounter),
                toggle("Перезарядка предметов", () -> c.cooldownHud, () -> c.cooldownHud = !c.cooldownHud),
                toggle("Круг заряда удара", () -> c.cooldownRing, () -> c.cooldownRing = !c.cooldownRing),
                toggle("Метка попадания", () -> c.hitMarker, () -> c.hitMarker = !c.hitMarker),
                toggle("Дистанция последнего удара", () -> c.reachInfo, () -> c.reachInfo = !c.reachInfo),
                toggle("Цель: здоровье и броня", () -> c.targetExtra, () -> c.targetExtra = !c.targetExtra),
                toggle("Предупреждать о броне", () -> c.armorWarn, () -> c.armorWarn = !c.armorWarn),
                toggle("Надписи за серию убийств", () -> c.killBanner, () -> c.killBanner = !c.killBanner),
                choice("Частицы при ударе", () -> Pvp.PARTICLES[Math.floorMod(c.hitParticle, 9)], () -> c.hitParticle = Math.floorMod(c.hitParticle + 1, 9)),
                choice("Частицы при крите", () -> Pvp.PARTICLES[Math.floorMod(c.critParticle, 9)], () -> c.critParticle = Math.floorMod(c.critParticle + 1, 9)),
                choice("Звук удара", () -> Ambient.SOUNDS[Math.floorMod(c.hitSound, Ambient.SOUNDS.length)], () -> {
                    c.hitSound = Math.floorMod(c.hitSound + 1, Ambient.SOUNDS.length);
                    Ambient.hitSound(MinecraftClient.getInstance()); // сразу послушать
                }),
                slider("Звук: громкость", () -> c.hitVolume, v -> c.hitVolume = v, 10, 100),
                slider("Звук: высота", () -> c.hitPitch, v -> c.hitPitch = v, 50, 200),
                toggle("Target ESP: призраки", () -> c.ghostTarget, () -> c.ghostTarget = !c.ghostTarget),
                toggle("Следы снарядов", () -> c.projectileTrail, () -> c.projectileTrail = !c.projectileTrail),
                module("Full Bright", "fullbright", () -> c.fullbright))));
        tabs.add(new Tab("Эффекты", List.of(
                module("Эффекты убийства", "killeffect", () -> c.killEffect),
                module("Хитбоксы", "hitbox", () -> c.hitbox),
                choice("Аура при ударе", () -> AURAS[Math.floorMod(c.hitAura, 9)], () -> c.hitAura = Math.floorMod(c.hitAura + 1, 9)),
                choice("Эффект убийства", () -> Effects.KILLS[Math.floorMod(c.killStyle, 6)], () -> c.killStyle = Math.floorMod(c.killStyle + 1, 6)),
                choice("Проверить эффект убийства", () -> "показать", () -> {
                    var player = MinecraftClient.getInstance().player;
                    if (player != null) {
                        Effects.killEffect(MinecraftClient.getInstance(), player.getEyePos().add(player.getRotationVec(1f).multiply(7)));
                        close();
                    }
                }),
                choice("Анимация удара", () -> Effects.ANIMS[Math.floorMod(c.attackAnim, 6)], () -> c.attackAnim = Math.floorMod(c.attackAnim + 1, 6)),
                toggle("3D-след взмаха", () -> c.slash3d, () -> c.slash3d = !c.slash3d),
                toggle("Вспышка тотема", () -> c.totemFx, () -> c.totemFx = !c.totemFx),
                toggle("Волна при приземлении", () -> c.landWave, () -> c.landWave = !c.landWave),
                toggle("Падающие звёзды ночью", () -> c.shootingStars, () -> c.shootingStars = !c.shootingStars),
                toggle("Цифры урона", () -> c.damageNumbers, () -> c.damageNumbers = !c.damageNumbers),
                module("Кольцо на цели", "targetring", () -> c.targetRing),
                module("Круги при прыжке", "jumpcircle", () -> c.jumpCircle))));
        tabs.add(new Tab("Косметика", List.of(
                module("Нимб", "halo", () -> c.halo),
                module("Корона", "crown", () -> c.crown),
                choice("Рога", () -> Cosmetics.HORNS[Math.floorMod(c.horns, 3)], () -> c.horns = Math.floorMod(c.horns + 1, 3)),
                module("Шарф", "scarf", () -> c.scarf),
                module("Питомец-дух", "pet", () -> c.pet),
                module("Кристаллы на орбите", "orbit", () -> c.orbit),
                module("Конус (шляпа)", "hat", () -> c.hat),
                module("Плащ", "cape", () -> c.cape),
                choice("Узор плаща", () -> PATTERNS[Math.floorMod(c.capePattern, 7)], () -> c.capePattern = Math.floorMod(c.capePattern + 1, 7)),
                module("Крылья", "wings", () -> c.wings),
                choice("Фурри: уши", () -> EARS[Math.floorMod(c.ears, 5)], () -> c.ears = Math.floorMod(c.ears + 1, 5)),
                choice("Фурри: хвост", () -> TAILS[Math.floorMod(c.tail, 5)], () -> c.tail = Math.floorMod(c.tail + 1, 5)),
                toggle("Фурри: носик и усы", () -> c.whiskers, () -> c.whiskers = !c.whiskers),
                toggle("Фурри: следы лапок", () -> c.paws, () -> c.paws = !c.paws),
                module("Аура оружия", "aura", () -> c.aura),
                module("След", "trail", () -> c.trail),
                color("Цвет косметики", () -> c.cosmeticColor, v -> c.cosmeticColor = v))));
        tabs.add(new Tab("Конус", List.of(
                slider("Конус: ширина", () -> c.hatRadius, v -> c.hatRadius = v, 20, 120),
                slider("Конус: высота", () -> c.hatHeight, v -> c.hatHeight = v, 5, 100),
                slider("Конус: плотность", () -> c.hatAlpha, v -> c.hatAlpha = v, 30, 255),
                slider("Конус: грани", () -> c.hatSides, v -> c.hatSides = v, 3, 48))));
        tabs.add(new Tab("Экран", List.of(
                choice("Соотношение сторон", () -> Screens.ASPECTS[Math.floorMod(c.aspect, 5)], () -> c.aspect = Math.floorMod(c.aspect + 1, 5)),
                slider("Своё соотношение x100", () -> c.aspectCustom, v -> {
                    c.aspectCustom = v;
                    c.aspect = 4;
                }, 100, 250),
                slider("Zoom (клавиша C)", () -> c.zoom, v -> c.zoom = v, 2, 10))));
        tabs.add(new Tab("Руки", List.of(
                slider("Рука: X", () -> c.handX, v -> c.handX = v, -100, 100),
                slider("Рука: Y", () -> c.handY, v -> c.handY = v, -100, 100),
                slider("Рука: Z", () -> c.handZ, v -> c.handZ = v, -100, 100),
                slider("Рука: размер", () -> c.handScale, v -> c.handScale = v, 30, 200),
                slider("Поворот X", () -> c.handRotX, v -> c.handRotX = v, -180, 180),
                slider("Поворот Y", () -> c.handRotY, v -> c.handRotY = v, -180, 180),
                slider("Поворот Z", () -> c.handRotZ, v -> c.handRotZ = v, -180, 180),
                slider("Скорость взмаха", () -> c.swingSpeed, v -> c.swingSpeed = v, 30, 300),
                choice("Всё о руках", () -> "сбросить", () -> {
                    c.handX = c.handY = c.handZ = c.handRotX = c.handRotY = c.handRotZ = 0;
                    c.handScale = c.swingSpeed = 100;
                }))));
        tabs.add(new Tab("Ещё", List.of(
                module("Dynamic Island", "island", () -> c.island),
                module("Social: игроки рядом", "social", () -> c.social),
                module("Hotkeys: список биндов", "hotkeys", () -> c.hotkeys),
                module("Inventory HUD", "inventory", () -> c.inventory),
                module("Hit Range: круг удара", "hitrange", () -> c.hitRange),
                module("Анимации интерфейса", "animations", () -> c.animations),
                choice("Небо", () -> SKIES[Math.floorMod(c.sky, 6)], () -> c.sky = Math.floorMod(c.sky + 1, 6)),
                toggle("Клавиши WASD на экране", () -> c.keystrokes, () -> c.keystrokes = !c.keystrokes),
                toggle("Статистика сессии", () -> c.stats, () -> c.stats = !c.stats),
                toggle("Компас", () -> c.compass, () -> c.compass = !c.compass),
                toggle("Серверы в стиле PS5", () -> c.ps5Servers, () -> c.ps5Servers = !c.ps5Servers))));
        tabs.add(new Tab("Новый год", List.of(
                module("Новогоднее оформление", "newyear", () -> c.newYear),
                toggle("Лёгкое оформление (слабый ПК)", () -> c.liteFestive, () -> c.liteFestive = !c.liteFestive),
                toggle("Отсчёт до Нового года", () -> c.countdown, () -> c.countdown = !c.countdown),
                module("3D-ёлка (ставится перед вами)", "tree", () -> c.tree),
                module("Шапка Санты (вид F5)", "santahat", () -> c.santaHat),
                module("Салют в небе", "salute", () -> c.salute),
                toggle("Новогоднее главное меню", () -> c.nyMenu, () -> c.nyMenu = !c.nyMenu),
                choice("Снег в мире", () -> c.weather == 4 ? "идёт" : "выкл", () -> c.weather = c.weather == 4 ? 0 : 4))));
        tabs.add(new Tab("Мир", List.of(
                toggle("Подсветка блока", () -> c.blockOutline, () -> c.blockOutline = !c.blockOutline),
                toggle("Маяк на точке GPS", () -> c.gpsBeacon, () -> c.gpsBeacon = !c.gpsBeacon),
                slider("Огонь на экране: опустить %", () -> c.lowFire, v -> c.lowFire = v, 0, 100),
                toggle("Без тряски при уроне", () -> c.noHurtCam, () -> c.noHurtCam = !c.noHurtCam),
                choice("Время суток", () -> Ambient.TIMES[Math.floorMod(c.time, 5)], () -> c.time = Math.floorMod(c.time + 1, 5)),
                choice("Частицы вокруг", () -> Ambient.PARTICLES[Math.floorMod(c.ambient, 5)], () -> c.ambient = Math.floorMod(c.ambient + 1, 5)),
                choice("Погода", () -> WEATHER[Math.floorMod(c.weather, 5)], () -> c.weather = Math.floorMod(c.weather + 1, 5)),
                module("FPS Boost", "fpsboost", () -> c.fpsBoost),
                choice("Слабый ПК", () -> "применить", () -> Optimizer.apply(false)),
                choice("Очень слабый ПК", () -> "применить", () -> Optimizer.apply(true)))));
    }

    @Override
    protected void init() {
        search = new TextFieldWidget(textRenderer, left() + W - 142, top() + 9, 132, 16, Text.literal("Поиск"));
        search.setPlaceholder(Text.literal("Поиск..."));
        search.setText(query);
        search.setChangedListener(text -> {
            query = text;
            scroll = 0;
        });
        addDrawableChild(search); // принимает ввод, а рисуем поле сами
        setInitialFocus(search);
    }

    /** Пункты текущего раздела или результаты поиска по всем разделам. */
    private List<Option> shown() {
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return tabs.get(tab).options();
        List<Option> found = new ArrayList<>();
        for (Tab t : tabs) {
            for (Option o : t.options()) {
                if (o.name.toLowerCase(Locale.ROOT).contains(q)) found.add(o);
            }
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
    private int listX() { return left() + SIDE + 10; }
    private int listY() { return top() + 34; }
    private int visible() { return (H - 42) / ROW; }
    private int rowWidth() { return W - SIDE - 20; }

    // ---------- плавность и свой шрифт ----------

    private static final Style FONT = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("nedotroga_nv", "ui")));
    private final Map<Option, Float> knobs = new HashMap<>();
    private final Map<Option, Float> hovers = new HashMap<>();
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

    @Override
    public void renderBackground(DrawContext g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, (int) (0x80 * open) << 24);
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

        // окно мягко «выплывает» из центра
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(width / 2f, height / 2f);
        g.getMatrices().scale(0.9f + 0.1f * smooth, 0.9f + 0.1f * smooth);
        g.getMatrices().translate(-width / 2f, -height / 2f);

        Config c = Config.I;
        int x = left(), y = top();
        round(g, x, y, W, H, 10, BG);
        round(g, x + 4, y + 4, SIDE - 6, H - 8, 8, SIDEBAR);
        text(g, "NEDOTROGA", x + 12, y + 9, accent());
        text(g, "Visuals-NV", x + 12, y + 20, GRAY);

        float wantedTab = y + 34 + tab * 18;
        tabY = tabY < 0 ? wantedTab : ease(tabY, wantedTab);
        round(g, x + 8, tabY, SIDE - 14, 17, 5, HOVER);
        round(g, x + 10, tabY + 4, 2, 9, 1, accent());
        for (int i = 0; i < tabs.size(); i++) {
            text(g, tabs.get(i).name(), x + 17, y + 37 + i * 18, i == tab ? WHITE : GRAY);
        }
        text(g, query.isBlank() ? tabs.get(tab).name() : "Найдено", listX(), y + 12, WHITE);

        // поле поиска
        int sx = left() + W - 142, sy = top() + 8;
        round(g, sx, sy, 132, 18, 7, search.isFocused() ? HOVER : CARD);
        String typed = query.length() > 22 ? query.substring(query.length() - 22) : query;
        boolean cursor = search.isFocused() && (System.currentTimeMillis() / 500) % 2 == 0;
        text(g, query.isEmpty() && !search.isFocused() ? "Поиск..." : typed + (cursor ? "|" : ""), sx + 8, sy + 4,
                query.isEmpty() ? GRAY : WHITE);

        List<Option> options = shown();
        scrollNow = ease(scrollNow, scroll);
        g.enableScissor(listX(), listY(), listX() + rowWidth(), listY() + visible() * ROW);
        for (int i = 0; i < options.size(); i++) {
            float ry = listY() + (i - scrollNow) * ROW;
            if (ry <= listY() - ROW || ry >= listY() + visible() * ROW) continue;
            row(g, options.get(i), listX(), ry, rowWidth(), mouseX, mouseY);
        }
        g.disableScissor();
        if (c.newYear) Festive.garland(g, x + 6, y - 14, W - 12);
        g.getMatrices().popMatrix();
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
        double k = MathHelper.clamp((mouseX - (listX() + rowWidth() - 110)) / 74.0, 0, 1);
        o.set.accept(o.min + (int) Math.round(k * (o.max - o.min)));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        for (int i = 0; i < tabs.size(); i++) {
            int ty = top() + 34 + i * 18;
            if (mx >= left() && mx < left() + SIDE && my >= ty && my < ty + 17) {
                tab = i;
                scroll = 0;
                scrollNow = 0;
                search.setText("");
                return true;
            }
        }
        if (mx >= listX() && mx < listX() + rowWidth() && my >= listY() && my < listY() + visible() * ROW) {
            int i = (int) ((my - listY()) / ROW + scrollNow);
            List<Option> options = shown();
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
        int max = Math.max(0, shown().size() - visible());
        scroll = MathHelper.clamp(scroll - (int) Math.signum(vertical), 0, max);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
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
