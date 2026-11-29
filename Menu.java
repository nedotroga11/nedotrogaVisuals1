package ru.nedotroga.nv;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/** Меню в консольном стиле: ряд плиток сверху, настройки снизу. */
public class Menu extends Screen {
    public static final String[] WEATHER = {"как на сервере", "ясно", "дождь", "гроза", "снег"};
    private static final String[] COLOR_NAMES = {"синий", "розовый", "зелёный", "золотой", "фиолетовый", "белый"};
    private static final int ROW = 18;

    private record Option(String name, Supplier<String> value, IntConsumer change) {}
    private record Tab(String icon, String name, List<Option> options) {}

    private final List<Tab> tabs = new ArrayList<>();
    private int tab, row, scroll;
    private float slide;

    public Menu() {
        super(Text.literal("Nedotroga Visuals-NV"));
        Config c = Config.I;
        tabs.add(new Tab("◈", "HUD", List.of(
                toggle("HUD на экране", "hud", () -> c.hud),
                toggle("Авто-бег", "sprint", () -> c.sprint),
                new Option("Предупреждать о поломке", () -> onOff(c.durabilityWarn), d -> c.durabilityWarn = !c.durabilityWarn),
                new Option("GPS на точку смерти", () -> onOff(c.deathPoint), d -> c.deathPoint = !c.deathPoint))));
        tabs.add(new Tab("✦", "Эффекты", List.of(
                toggle("KillEffect «Шахед»", "killeffect", () -> c.killEffect),
                toggle("Зелёный хитбокс", "hitbox", () -> c.hitbox))));
        tabs.add(new Tab("☂", "Погода", List.of(
                new Option("Погода", () -> WEATHER[Math.floorMod(c.weather, 5)], d -> c.weather = Math.floorMod(c.weather + d, 5)))));
        tabs.add(new Tab("♛", "Косметика", List.of(
                toggle("Шляпа", "hat", () -> c.hat),
                toggle("Плащ", "cape", () -> c.cape),
                toggle("Аура оружия", "aura", () -> c.aura),
                toggle("След при беге", "trail", () -> c.trail),
                new Option("Цвет", () -> COLOR_NAMES[Math.floorMod(c.cosmeticColor, 6)],
                        d -> c.cosmeticColor = Math.floorMod(c.cosmeticColor + d, 6)))));
        tabs.add(new Tab("⚔", "Руки", List.of(
                slider("Смещение X", () -> c.handX, v -> c.handX = v, 5, -100, 100),
                slider("Смещение Y", () -> c.handY, v -> c.handY = v, 5, -100, 100),
                slider("Смещение Z", () -> c.handZ, v -> c.handZ = v, 5, -100, 100),
                slider("Размер %", () -> c.handScale, v -> c.handScale = v, 10, 30, 200),
                slider("Поворот X", () -> c.handRotX, v -> c.handRotX = v, 5, -180, 180),
                slider("Поворот Y", () -> c.handRotY, v -> c.handRotY = v, 5, -180, 180),
                slider("Поворот Z", () -> c.handRotZ, v -> c.handRotZ = v, 5, -180, 180),
                slider("Скорость анимации %", () -> c.swingSpeed, v -> c.swingSpeed = v, 10, 30, 300),
                new Option("Сбросить", () -> "нажми", d -> {
                    c.handX = c.handY = c.handZ = c.handRotX = c.handRotY = c.handRotZ = 0;
                    c.handScale = c.swingSpeed = 100;
                }))));
        tabs.add(new Tab("⚡", "FPS", List.of(
                new Option("Слабый ПК", () -> "применить", d -> Optimizer.apply(false)),
                new Option("Очень слабый ПК", () -> "применить", d -> Optimizer.apply(true)))));
    }

    private static String onOff(boolean b) {
        return b ? "● вкл" : "○ выкл";
    }

    private static Option toggle(String name, String module, Supplier<Boolean> state) {
        return new Option(name, () -> onOff(state.get()), d -> Modules.toggle(module));
    }

    private static Option slider(String name, Supplier<Integer> get, IntConsumer set, int step, int min, int max) {
        return new Option(name, () -> "‹ " + get.get() + " ›",
                d -> set.accept(MathHelper.clamp(get.get() + d * step, min, max)));
    }

    // раскладка
    private int cardX(int i) { return width / 2 - tabs.size() * 27 + i * 54; }
    private int listX() { return width / 2 - 130; }
    private int listY() { return 98; }
    private int visibleRows() { return Math.max(1, (height - listY() - 22) / ROW); }

    @Override
    public void renderBackground(DrawContext g, int mouseX, int mouseY, float delta) {
        // в мире фон полупрозрачный, чтобы видеть изменения
        g.fillGradient(0, 0, width, height, 0xC0050A24, 0xE0102A6B);
        long t = System.currentTimeMillis() / 40;
        for (int i = 0; i < 45; i++) {
            int x = (int) ((i * 97 + t / (1 + i % 3)) % Math.max(1, width));
            int y = height - (int) ((i * 53 + t / (2 + i % 4)) % Math.max(1, height));
            g.fill(x, y, x + 1 + i % 2, y + 1 + i % 2, 0x60BFD8FF);
        }
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        g.drawTextWithShadow(textRenderer, "NEDOTROGA VISUALS-NV", 14, 10, 0xFFFFFFFF);
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        g.drawTextWithShadow(textRenderer, time, width - 14 - textRenderer.getWidth(time), 10, 0xFFFFFFFF);

        slide += (tab - slide) * Math.min(1f, delta * 0.5f);
        int glow = width / 2 - tabs.size() * 27 + Math.round(slide * 54);
        g.fill(glow - 1, 27, glow + 51, 79, 0xFFFFFFFF);
        for (int i = 0; i < tabs.size(); i++) {
            int x = cardX(i);
            g.fillGradient(x + 1, 29, x + 49, 77, i == tab ? 0xFF3D8BFF : 0xFF24304F, 0xFF121A33);
            g.drawCenteredTextWithShadow(textRenderer, tabs.get(i).icon(), x + 25, 40, 0xFFFFFFFF);
            g.drawCenteredTextWithShadow(textRenderer, tabs.get(i).name(), x + 25, 62, 0xFFDCE6FF);
        }

        List<Option> options = tabs.get(tab).options();
        for (int i = scroll; i < Math.min(options.size(), scroll + visibleRows()); i++) {
            int y = listY() + (i - scroll) * ROW;
            g.fill(listX(), y, listX() + 260, y + ROW - 2, i == row ? 0xD02F5FBF : 0x90101830);
            g.drawTextWithShadow(textRenderer, options.get(i).name(), listX() + 8, y + 4, 0xFFFFFFFF);
            String value = options.get(i).value().get();
            g.drawTextWithShadow(textRenderer, value, listX() + 252 - textRenderer.getWidth(value), y + 4, 0xFFBFD8FF);
        }
        g.drawCenteredTextWithShadow(textRenderer, "←→ раздел  ↑↓ пункт  Enter/+ и - изменить  ЛКМ/ПКМ мышью  Esc выход",
                width / 2, height - 14, 0xFF9FB0D8);
    }

    private void select(int newTab) {
        tab = Math.floorMod(newTab, tabs.size());
        row = 0;
        scroll = 0;
    }

    private void moveRow(int d) {
        row = Math.floorMod(row + d, tabs.get(tab).options().size());
        if (row < scroll) scroll = row;
        if (row >= scroll + visibleRows()) scroll = row - visibleRows() + 1;
    }

    private void change(int d) {
        tabs.get(tab).options().get(row).change().accept(d);
        Config.save();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double x = click.x(), y = click.y();
        for (int i = 0; i < tabs.size(); i++) {
            if (x >= cardX(i) && x < cardX(i) + 50 && y >= 28 && y < 78) {
                select(i);
                return true;
            }
        }
        if (x >= listX() && x < listX() + 260 && y >= listY()) {
            int i = scroll + (int) ((y - listY()) / ROW);
            if (i < tabs.get(tab).options().size() && i < scroll + visibleRows()) {
                row = i;
                change(click.button() == 1 ? -1 : 1);
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (vertical != 0) moveRow(vertical > 0 ? -1 : 1);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        switch (input.getKeycode()) {
            case GLFW.GLFW_KEY_LEFT -> select(tab - 1);
            case GLFW.GLFW_KEY_RIGHT -> select(tab + 1);
            case GLFW.GLFW_KEY_UP -> moveRow(-1);
            case GLFW.GLFW_KEY_DOWN -> moveRow(1);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD -> change(1);
            case GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT -> change(-1);
            default -> {
                return super.keyPressed(input);
            }
        }
        return true;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
