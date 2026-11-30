package ru.nedotroga.nv;

import net.minecraft.client.gui.Click;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Тёмное меню: разделы слева, карточки модулей справа. */
public class Menu extends Screen {
    public static final String[] WEATHER = {"как на сервере", "ясно", "дождь", "гроза", "снег"};
    private static final String[] PATTERNS = {"градиент", "полосы", "шахматы", "волны", "зигзаг", "звёзды", "логотип NV"};
    private static final String[] AURAS = {"выкл", "кольца", "спираль", "звезда", "по очереди"};
    private static final String[] EARS = {"выкл", "кошачьи", "лисьи", "заячьи", "волчьи"};
    private static final String[] TAILS = {"выкл", "кошачий", "лисий", "волчий", "заячий"};
    private static final String[] SKIES = {"выкл", "туманность", "северное сияние", "галактика", "закат", "лава"};
    private TextFieldWidget search;
    private String query = "";
    private static final int W = 360, H = 240, SIDE = 92, ROW = 26;
    private static final int BG = 0xF0111117, SIDEBAR = 0xF016161F, CARD = 0xFF1C1C27, HOVER = 0xFF262636,
            ACCENT = 0xFF8B6CFF, WHITE = 0xFFFFFFFF, GRAY = 0xFF8C8CA0;
    private static int tab;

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
                color("Общий цвет HUD", () -> c.hudColor, v -> c.hudColor = v),
                color("Цвет GPS", () -> c.gpsColor, v -> c.gpsColor = v),
                choice("Двигать элементы", () -> "открыть", () -> MinecraftClient.getInstance().setScreen(new ChatScreen("", false))),
                choice("Позиции HUD", () -> "сбросить", () -> c.hudPos.clear()),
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
        tabs.add(new Tab("PvP", List.of(
                module("PvP-помощник", "pvp", () -> c.pvpHelper),
                module("Свой прицел", "crosshair", () -> c.crosshair),
                choice("Вид прицела", () -> Pvp.CROSSHAIRS[Math.floorMod(c.crossStyle, 5)], () -> c.crossStyle = Math.floorMod(c.crossStyle + 1, 5)),
                color("Цвет прицела", () -> c.crossColor, v -> c.crossColor = v),
                slider("Прицел: длина", () -> c.crossSize, v -> c.crossSize = v, 1, 12),
                slider("Прицел: зазор", () -> c.crossGap, v -> c.crossGap = v, 0, 10),
                slider("Прицел: толщина", () -> c.crossWidth, v -> c.crossWidth = v, 1, 4),
                choice("Частицы при ударе", () -> Pvp.PARTICLES[Math.floorMod(c.hitParticle, 9)], () -> c.hitParticle = Math.floorMod(c.hitParticle + 1, 9)),
                choice("Частицы при крите", () -> Pvp.PARTICLES[Math.floorMod(c.critParticle, 9)], () -> c.critParticle = Math.floorMod(c.critParticle + 1, 9)),
                module("Full Bright", "fullbright", () -> c.fullbright))));
        tabs.add(new Tab("Эффекты", List.of(
                module("KillEffect «Шахед»", "killeffect", () -> c.killEffect),
                module("Хитбоксы", "hitbox", () -> c.hitbox),
                choice("Аура при ударе", () -> AURAS[Math.floorMod(c.hitAura, 5)], () -> c.hitAura = Math.floorMod(c.hitAura + 1, 5)),
                module("Кольцо на цели", "targetring", () -> c.targetRing),
                module("Круги при прыжке", "jumpcircle", () -> c.jumpCircle))));
        tabs.add(new Tab("Косметика", List.of(
                toggle("3D-модели мечей", Weapons::enabled, Weapons::toggle),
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
                slider("Zoom (клавиша C)", () -> c.zoom, v -> c.zoom = v, 2, 10),
                module("Размытие при повороте", "blur", () -> c.blur),
                slider("Сила размытия", () -> c.blurStrength, v -> c.blurStrength = v, 10, 100))));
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
                choice("Небо (шейдер-эффект)", () -> SKIES[Math.floorMod(c.sky, 6)], () -> c.sky = Math.floorMod(c.sky + 1, 6)),
                module("Быстрый лут Ctrl+ПКМ", "quickloot", () -> c.quickLoot))));
        tabs.add(new Tab("Мир", List.of(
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
        addDrawableChild(search);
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

    private static void round(DrawContext g, int x, int y, int w, int h, int color) {
        g.fill(x + 2, y, x + w - 2, y + h, color);
        g.fill(x, y + 2, x + 2, y + h - 2, color);
        g.fill(x + w - 2, y + 2, x + w, y + h - 2, color);
    }

    @Override
    public void renderBackground(DrawContext g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x70000000);
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        int x = left(), y = top();
        round(g, x, y, W, H, BG);
        round(g, x, y, SIDE, H, SIDEBAR);
        g.drawTextWithShadow(textRenderer, "NEDOTROGA", x + 10, y + 10, ACCENT);
        g.drawTextWithShadow(textRenderer, "Visuals-NV", x + 10, y + 21, GRAY);
        for (int i = 0; i < tabs.size(); i++) {
            int ty = y + 34 + i * 20;
            if (i == tab) {
                round(g, x + 6, ty, SIDE - 12, 17, HOVER);
                g.fill(x + 6, ty + 3, x + 8, ty + 15, ACCENT);
            }
            g.drawTextWithShadow(textRenderer, tabs.get(i).name(), x + 14, ty + 5, i == tab ? WHITE : GRAY);
        }
        g.drawTextWithShadow(textRenderer, query.isBlank() ? tabs.get(tab).name() : "Найдено", listX(), y + 14, WHITE);

        List<Option> options = shown();
        for (int i = scroll; i < Math.min(options.size(), scroll + visible()); i++) {
            Option o = options.get(i);
            int rx = listX(), ry = listY() + (i - scroll) * ROW, rw = rowWidth();
            boolean over = mouseX >= rx && mouseX < rx + rw && mouseY >= ry && mouseY < ry + ROW - 3;
            round(g, rx, ry, rw, ROW - 3, over ? HOVER : CARD);
            g.drawTextWithShadow(textRenderer, o.name, rx + 8, ry + 8, WHITE);
            if (o.kind == Kind.SWITCH) {
                boolean on = o.on.get();
                round(g, rx + rw - 32, ry + 6, 24, 11, on ? ACCENT : 0xFF3A3A4C);
                round(g, rx + rw - (on ? 18 : 31), ry + 7, 9, 9, WHITE);
            } else if (o.kind == Kind.SLIDER) {
                int bx = rx + rw - 110, bw = 74;
                int fill = bw * (o.get.get() - o.min) / (o.max - o.min);
                g.fill(bx, ry + 10, bx + bw, ry + 13, 0xFF3A3A4C);
                g.fill(bx, ry + 10, bx + fill, ry + 13, ACCENT);
                round(g, bx + fill - 3, ry + 7, 6, 9, WHITE);
                String value = String.valueOf(o.get.get());
                g.drawTextWithShadow(textRenderer, value, rx + rw - 8 - textRenderer.getWidth(value), ry + 8, GRAY);
            } else {
                String value = o.label.get();
                g.drawTextWithShadow(textRenderer, value, rx + rw - 8 - textRenderer.getWidth(value), ry + 8, ACCENT);
            }
        }
        super.render(g, mouseX, mouseY, delta); // поле поиска
    }

    private void slide(Option o, double mouseX) {
        double k = MathHelper.clamp((mouseX - (listX() + rowWidth() - 110)) / 74.0, 0, 1);
        o.set.accept(o.min + (int) Math.round(k * (o.max - o.min)));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        for (int i = 0; i < tabs.size(); i++) {
            int ty = top() + 34 + i * 20;
            if (mx >= left() && mx < left() + SIDE && my >= ty && my < ty + 17) {
                tab = i;
                scroll = 0;
                search.setText("");
                return true;
            }
        }
        if (mx >= listX() && mx < listX() + rowWidth() && my >= listY()) {
            int i = scroll + (int) ((my - listY()) / ROW);
            List<Option> options = shown();
            if (i < options.size() && i < scroll + visible()) {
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
