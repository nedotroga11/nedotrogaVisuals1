package ru.nedotroga.nv;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Тёмное меню: разделы слева, карточки модулей справа. */
public class Menu extends Screen {
    public static final String[] WEATHER = {"как на сервере", "ясно", "дождь", "гроза", "снег"};
    private static final String[] COLOR_NAMES = {"синий", "розовый", "зелёный", "золотой", "фиолетовый", "белый"};
    private static final int W = 360, H = 220, SIDE = 92, ROW = 26;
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
                module("Авто-бег", "sprint", () -> c.sprint),
                toggle("Предупреждать о поломке", () -> c.durabilityWarn, () -> c.durabilityWarn = !c.durabilityWarn),
                toggle("GPS на точку смерти", () -> c.deathPoint, () -> c.deathPoint = !c.deathPoint),
                choice("Позиции HUD", () -> "сбросить", () -> c.hudPos.clear()))));
        tabs.add(new Tab("Эффекты", List.of(
                module("KillEffect «Шахед»", "killeffect", () -> c.killEffect),
                module("Хитбоксы", "hitbox", () -> c.hitbox),
                module("Кольцо на цели", "targetring", () -> c.targetRing),
                module("Круги при прыжке", "jumpcircle", () -> c.jumpCircle))));
        tabs.add(new Tab("Косметика", List.of(
                module("Шляпа", "hat", () -> c.hat),
                module("Плащ", "cape", () -> c.cape),
                module("Аура оружия", "aura", () -> c.aura),
                module("След", "trail", () -> c.trail),
                choice("Цвет", () -> COLOR_NAMES[Math.floorMod(c.cosmeticColor, 6)],
                        () -> c.cosmeticColor = Math.floorMod(c.cosmeticColor + 1, 6)))));
        tabs.add(new Tab("Руки", List.of(
                slider("Смещение X", () -> c.handX, v -> c.handX = v, -100, 100),
                slider("Смещение Y", () -> c.handY, v -> c.handY = v, -100, 100),
                slider("Смещение Z", () -> c.handZ, v -> c.handZ = v, -100, 100),
                slider("Размер %", () -> c.handScale, v -> c.handScale = v, 30, 200),
                slider("Поворот X", () -> c.handRotX, v -> c.handRotX = v, -180, 180),
                slider("Поворот Y", () -> c.handRotY, v -> c.handRotY = v, -180, 180),
                slider("Поворот Z", () -> c.handRotZ, v -> c.handRotZ = v, -180, 180),
                slider("Скорость взмаха %", () -> c.swingSpeed, v -> c.swingSpeed = v, 30, 300),
                choice("Всё о руках", () -> "сбросить", () -> {
                    c.handX = c.handY = c.handZ = c.handRotX = c.handRotY = c.handRotZ = 0;
                    c.handScale = c.swingSpeed = 100;
                }))));
        tabs.add(new Tab("Мир", List.of(
                choice("Погода", () -> WEATHER[Math.floorMod(c.weather, 5)], () -> c.weather = Math.floorMod(c.weather + 1, 5)),
                choice("Слабый ПК", () -> "применить", () -> Optimizer.apply(false)),
                choice("Очень слабый ПК", () -> "применить", () -> Optimizer.apply(true)))));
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
            int ty = y + 42 + i * 22;
            if (i == tab) {
                round(g, x + 6, ty, SIDE - 12, 18, HOVER);
                g.fill(x + 6, ty + 3, x + 8, ty + 15, ACCENT);
            }
            g.drawTextWithShadow(textRenderer, tabs.get(i).name(), x + 14, ty + 5, i == tab ? WHITE : GRAY);
        }
        g.drawTextWithShadow(textRenderer, tabs.get(tab).name(), listX(), y + 14, WHITE);

        List<Option> options = tabs.get(tab).options();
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
        if (options.size() > visible()) {
            g.drawTextWithShadow(textRenderer, "колесо ↕", x + W - 56, y + 14, GRAY);
        }
    }

    private void slide(Option o, double mouseX) {
        double k = MathHelper.clamp((mouseX - (listX() + rowWidth() - 110)) / 74.0, 0, 1);
        o.set.accept(o.min + (int) Math.round(k * (o.max - o.min)));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        for (int i = 0; i < tabs.size(); i++) {
            int ty = top() + 42 + i * 22;
            if (mx >= left() && mx < left() + SIDE && my >= ty && my < ty + 18) {
                tab = i;
                scroll = 0;
                return true;
            }
        }
        if (mx >= listX() && mx < listX() + rowWidth() && my >= listY()) {
            int i = scroll + (int) ((my - listY()) / ROW);
            List<Option> options = tabs.get(tab).options();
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
        int max = Math.max(0, tabs.get(tab).options().size() - visible());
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
