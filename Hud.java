package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** HUD. Открой чат (T) и перетаскивай элементы мышью. Вид настраивается в меню. */
public final class Hud {
    public static final String[] IDS = {"main", "coords", "armor", "cps", "target", "effects", "combo", "gps", "hotkeys", "social", "inventory", "keys", "stats", "compass"};
    public static final String[] NAMES = {"Название", "Координаты", "Броня", "CPS", "Цель", "Эффекты", "Серия ударов", "GPS", "Горячие клавиши", "Игроки рядом", "Инвентарь", "Клавиши WASD", "Статистика", "Компас"};
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final int WHITE = 0xFFFFFFFF;
    private static String dragging;
    private static int grabX, grabY;
    private static boolean wasDown, leftWas, rightWas, edit, down;
    private static final Map<String, int[]> AREAS = new HashMap<>();
    private static final long START = System.currentTimeMillis();
    private static final Deque<Long> LEFT = new ArrayDeque<>(), RIGHT = new ArrayDeque<>();

    private Hud() {}

    /** Колесо мыши над элементом в чате меняет его размер. */
    public static boolean scroll(double mx, double my, double amount) {
        for (var area : AREAS.entrySet()) {
            int[] a = area.getValue();
            if (mx >= a[0] && mx < a[0] + a[2] && my >= a[1] && my < a[1] + a[3]) {
                float now = Config.I.hudScale.getOrDefault(area.getKey(), 1f);
                Config.I.hudScale.put(area.getKey(), MathHelper.clamp(now + (float) Math.signum(amount) * 0.1f, 0.5f, 2.5f));
                Config.save();
                return true;
            }
        }
        return false;
    }

    private static void countClicks(MinecraftClient mc) {
        long now = System.currentTimeMillis(), handle = mc.getWindow().getHandle();
        boolean l = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean r = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        if (mc.currentScreen == null && l && !leftWas) LEFT.add(now);
        if (mc.currentScreen == null && r && !rightWas) RIGHT.add(now);
        leftWas = l;
        rightWas = r;
        while (!LEFT.isEmpty() && now - LEFT.peekFirst() > 1000) LEFT.pollFirst();
        while (!RIGHT.isEmpty() && now - RIGHT.peekFirst() > 1000) RIGHT.pollFirst();
    }

    private static boolean shown(String id) {
        return !Config.I.hudHidden.getOrDefault(id, false);
    }

    private static int accent(String id) {
        int own = Config.I.hudColors.getOrDefault(id, -1);
        int fallback = id.equals("gps") ? Config.I.gpsColor : Config.I.hudColor;
        return 0xFF000000 | Effects.palette(own < 0 ? fallback : own);
    }

    public static void render(DrawContext g, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        var p = mc.player;
        countClicks(mc);
        if (Effects.flash > 0) { // вспышка взрыва
            g.fill(0, 0, g.getScaledWindowWidth(), g.getScaledWindowHeight(), ((int) (Effects.flash * 120) << 24) | 0xFFC060);
        }
        edit = mc.currentScreen instanceof ChatScreen;
        down = edit && GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (!down && dragging != null) {
            dragging = null;
            Config.save();
        }
        AREAS.clear();
        int midX = g.getScaledWindowWidth() / 2, midY = g.getScaledWindowHeight() / 2;

        if (Config.I.hud) {
            text(g, mc, "main", 6, 6, "NEDOTROGA  " + mc.getCurrentFps() + " FPS  " + LocalTime.now().format(TIME));
            text(g, mc, "coords", 6, 24, "XYZ " + MathHelper.floor(p.getX()) + " " + MathHelper.floor(p.getY()) + " "
                    + MathHelper.floor(p.getZ()) + "  " + p.getHorizontalFacing().asString().toUpperCase());
            text(g, mc, "cps", 6, 42, "CPS " + LEFT.size() + " | " + RIGHT.size());
            armor(g, mc);
            effects(g, mc);
            target(g, mc, midX + 20, midY + 10);

            int combo = Pvp.combo();
            if (combo > 0 || edit) text(g, mc, "combo", midX - 30, midY + 30, "Серия: " + combo);

        }

        if (Config.I.gpsOn || edit) {
            double dx = Config.I.gpsX + 0.5 - p.getX(), dz = Config.I.gpsZ + 0.5 - p.getZ();
            float angle = MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - p.getYaw());
            String[] arrows = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
            String label = Config.I.gpsOn ? "GPS " + arrows[Math.floorMod(Math.round(angle / 45f), 8)]
                    + "  " + (int) Math.sqrt(dx * dx + dz * dz) + " м" : "GPS";
            text(g, mc, "gps", midX - 30, 46, label);
        }
        int w = g.getScaledWindowWidth(), height = g.getScaledWindowHeight();
        if (Config.I.hotkeys) list(g, mc, "hotkeys", w - 110, 130, "Горячие клавиши", Extra.hotkeys());
        if (Config.I.social) list(g, mc, "social", w - 120, 200, "Игроки рядом", Extra.nearby(mc));
        if (Config.I.inventory) inventory(g, mc, 6, height - 80);
        if (Config.I.island) island(g, mc);
        if (Config.I.keystrokes) keys(g, mc, 6, height - 150);
        if (Config.I.stats) {
            long seconds = (System.currentTimeMillis() - START) / 1000;
            list(g, mc, "stats", 6, 170, "Статистика", List.of("Убийства: " + Effects.kills, "Смерти: " + Effects.deaths,
                    String.format("В игре: %d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)));
        }
        if (Config.I.compass) text(g, mc, "compass", midX - 70, 62, compass(p.getYaw()));
        wasDown = down;
    }

    private static String compass(float yaw) {
        String[] marks = {"Ю", "·", "ЮЗ", "·", "З", "·", "СЗ", "·", "С", "·", "СВ", "·", "В", "·", "ЮВ", "·"};
        int middle = Math.floorMod(Math.round(yaw / 22.5f), 16);
        StringBuilder line = new StringBuilder();
        for (int i = -3; i <= 3; i++) {
            String mark = marks[Math.floorMod(middle + i, 16)];
            line.append(i == 0 ? "[" + mark + "]" : mark).append("  ");
        }
        return line.toString().trim();
    }

    private static void list(DrawContext g, MinecraftClient mc, String id, int defX, int defY, String title, List<String> lines) {
        if (!shown(id)) return;
        int w = mc.textRenderer.getWidth(title) + 12;
        for (String line : lines) w = Math.max(w, mc.textRenderer.getWidth(line) + 12);
        int h = lines.size() * 11 + 17;
        int[] pos = place(g, mc, id, defX, defY, w, h);
        box(g, pos[0], pos[1], w, h, accent(id));
        g.drawTextWithShadow(mc.textRenderer, title, pos[0] + 7, pos[1] + 4, accent(id));
        for (int i = 0; i < lines.size(); i++) {
            g.drawTextWithShadow(mc.textRenderer, lines.get(i), pos[0] + 7, pos[1] + 15 + i * 11, WHITE);
        }
        g.getMatrices().popMatrix();
    }

    private static void inventory(DrawContext g, MinecraftClient mc, int defX, int defY) {
        if (!shown("inventory")) return;
        int w = 9 * 18 + 6, h = 3 * 18 + 17;
        int[] pos = place(g, mc, "inventory", defX, defY, w, h);
        box(g, pos[0], pos[1], w, h, accent("inventory"));
        int free = 0;
        for (int i = 0; i < 27; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i + 9);
            int x = pos[0] + 4 + (i % 9) * 18, y = pos[1] + 14 + (i / 9) * 18;
            g.fill(x, y, x + 16, y + 16, 0x30FFFFFF);
            if (stack.isEmpty()) {
                free++;
            } else {
                g.drawItem(stack, x, y);
                g.drawStackOverlay(mc.textRenderer, stack, x, y);
            }
        }
        g.drawTextWithShadow(mc.textRenderer, "Свободно: " + free + "/27", pos[0] + 7, pos[1] + 3, accent("inventory"));
        g.getMatrices().popMatrix();
    }

    /** Нажатые клавиши движения и прыжка. */
    private static void keys(DrawContext g, MinecraftClient mc, int defX, int defY) {
        if (!shown("keys")) return;
        int[] pos = place(g, mc, "keys", defX, defY, 62, 56);
        var o = mc.options;
        key(g, mc, "W", pos[0] + 21, pos[1], 20, o.forwardKey.isPressed());
        key(g, mc, "A", pos[0], pos[1] + 21, 20, o.leftKey.isPressed());
        key(g, mc, "S", pos[0] + 21, pos[1] + 21, 20, o.backKey.isPressed());
        key(g, mc, "D", pos[0] + 42, pos[1] + 21, 20, o.rightKey.isPressed());
        key(g, mc, "ПРОБЕЛ", pos[0], pos[1] + 42, 62, o.jumpKey.isPressed());
        g.getMatrices().popMatrix();
    }

    private static void key(DrawContext g, MinecraftClient mc, String name, int x, int y, int w, boolean pressed) {
        int h = name.length() > 1 ? 14 : 20;
        g.fill(x, y, x + w, y + h, pressed ? accent("keys") : 0x80000000);
        g.drawCenteredTextWithShadow(mc.textRenderer, name, x + w / 2, y + (h - 8) / 2, WHITE);
    }

    private static final String[] QUICK = {"hud", "hitbox", "fullbright", "fpsboost"};
    private static final String[] QUICK_NAMES = {"HUD", "Бокс", "Свет", "FPS"};
    private static float islandWidth = 90;

    /** Чёрная «капсула» сверху: время, уведомления, музыка; в чате появляются кнопки. */
    private static void island(DrawContext g, MinecraftClient mc) {
        String note = Extra.note(), music = Extra.music();
        String text = note != null ? note : music != null ? "♪ " + music
                : LocalTime.now().format(TIME) + "  •  день " + (mc.world.getTimeOfDay() / 24000 + 1);
        int wanted = Math.max(mc.textRenderer.getWidth(text) + 28, edit ? 200 : 90);
        islandWidth += (wanted - islandWidth) * 0.15f;
        int w = (int) islandWidth, h = edit ? 36 : 18, x = g.getScaledWindowWidth() / 2 - w / 2, y = 4;
        g.fill(x + 4, y, x + w - 4, y + h, 0xF0000000);
        g.fill(x + 1, y + 2, x + 4, y + h - 2, 0xF0000000);
        g.fill(x + w - 4, y + 2, x + w - 1, y + h - 2, 0xF0000000);
        g.drawCenteredTextWithShadow(mc.textRenderer, text, x + w / 2, y + 5, WHITE);
        g.fill(x + 7, y + 7, x + 11, y + 11, note != null ? 0xFFFFD23D : 0xFF22FF55);
        if (!edit) return;
        int mx = (int) mc.mouse.getScaledX(mc.getWindow()), my = (int) mc.mouse.getScaledY(mc.getWindow());
        for (int i = 0; i < QUICK.length; i++) {
            int bx = g.getScaledWindowWidth() / 2 - 94 + i * 48, by = y + 19;
            g.fill(bx, by, bx + 44, by + 13, Modules.isOn(QUICK[i]) ? 0xFF6C4CD8 : 0xFF2A2A38);
            g.drawCenteredTextWithShadow(mc.textRenderer, QUICK_NAMES[i], bx + 22, by + 3, WHITE);
            if (down && !wasDown && mx >= bx && mx < bx + 44 && my >= by && my < by + 13) Modules.toggle(QUICK[i]);
        }
    }

    private static void text(DrawContext g, MinecraftClient mc, String id, int defX, int defY, String value) {
        if (!shown(id)) return;
        int w = mc.textRenderer.getWidth(value) + 12;
        int[] pos = place(g, mc, id, defX, defY, w, 16);
        box(g, pos[0], pos[1], w, 16, accent(id));
        g.drawTextWithShadow(mc.textRenderer, value, pos[0] + 7, pos[1] + 4, accent(id));
        g.getMatrices().popMatrix();
    }

    private static void armor(DrawContext g, MinecraftClient mc) {
        if (!shown("armor")) return;
        int[] pos = place(g, mc, "armor", 6, 62, 52, 94);
        box(g, pos[0], pos[1], 52, 94, accent("armor"));
        int y = pos[1] + 3;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND}) {
            ItemStack stack = mc.player.getEquippedStack(slot);
            if (!stack.isEmpty()) {
                g.drawItem(stack, pos[0] + 4, y);
                if (stack.isDamageable()) {
                    g.drawTextWithShadow(mc.textRenderer, String.valueOf(stack.getMaxDamage() - stack.getDamage()),
                            pos[0] + 23, y + 4, accent("armor"));
                }
            }
            y += 18;
        }
        g.getMatrices().popMatrix();
    }

    /** Список эффектов с таймерами. */
    private static void effects(DrawContext g, MinecraftClient mc) {
        if (!shown("effects")) return;
        List<String> lines = new ArrayList<>();
        for (StatusEffectInstance e : mc.player.getStatusEffects()) {
            if (Config.I.fullbright && e.isInfinite() && e.getEffectType().equals(StatusEffects.NIGHT_VISION)) continue;
            int seconds = e.getDuration() / 20;
            String time = e.isInfinite() ? "∞" : String.format("%d:%02d", seconds / 60, seconds % 60);
            String level = e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : "";
            lines.add(e.getEffectType().value().getName().getString() + level + "  " + time);
        }
        if (lines.isEmpty()) {
            if (!edit) return;
            lines.add("Эффекты");
        }
        int w = 40;
        for (String line : lines) w = Math.max(w, mc.textRenderer.getWidth(line) + 12);
        int h = lines.size() * 11 + 6;
        int[] pos = place(g, mc, "effects", g.getScaledWindowWidth() - w - 6, 60, w, h);
        box(g, pos[0], pos[1], w, h, accent("effects"));
        for (int i = 0; i < lines.size(); i++) {
            g.drawTextWithShadow(mc.textRenderer, lines.get(i), pos[0] + 7, pos[1] + 4 + i * 11, accent("effects"));
        }
        g.getMatrices().popMatrix();
    }

    private static void target(DrawContext g, MinecraftClient mc, int defX, int defY) {
        if (!shown("target")) return;
        LivingEntity target = mc.targetedEntity instanceof LivingEntity l ? l : null;
        if (target == null && !edit) return;
        int w = 130;
        int[] pos = place(g, mc, "target", defX, defY, w, 28);
        box(g, pos[0], pos[1], w, 28, accent("target"));
        float part = target == null ? 1f : MathHelper.clamp(target.getHealth() / target.getMaxHealth(), 0f, 1f);
        g.drawTextWithShadow(mc.textRenderer, target == null ? "Цель" : target.getName().getString(),
                pos[0] + 7, pos[1] + 6, WHITE);
        g.fill(pos[0] + 7, pos[1] + 19, pos[0] + w - 6, pos[1] + 22, 0x80000000);
        g.fill(pos[0] + 7, pos[1] + 19, pos[0] + 7 + (int) ((w - 13) * part), pos[1] + 22, accent("target"));
        g.getMatrices().popMatrix();
    }

    /** Возвращает позицию элемента и двигает его, пока открыт чат. */
    private static int[] place(DrawContext g, MinecraftClient mc, String id, int defX, int defY, int w, int h) {
        int[] pos = Config.I.hudPos.getOrDefault(id, new int[]{defX, defY});
        if (edit) {
            int mx = (int) mc.mouse.getScaledX(mc.getWindow()), my = (int) mc.mouse.getScaledY(mc.getWindow());
            float size = Config.I.hudScale.getOrDefault(id, 1f);
            boolean over = mx >= pos[0] && mx < pos[0] + w * size && my >= pos[1] && my < pos[1] + h * size;
            if (down && !wasDown && over && dragging == null) {
                dragging = id;
                grabX = mx - pos[0];
                grabY = my - pos[1];
            }
            if (id.equals(dragging)) {
                pos = new int[]{mx - grabX, my - grabY};
                Config.I.hudPos.put(id, pos);
            }
        }
        float s = Config.I.hudScale.getOrDefault(id, 1f);
        int sw = Math.round(w * s), sh = Math.round(h * s);
        int x = MathHelper.clamp(pos[0], 0, Math.max(0, g.getScaledWindowWidth() - sw));
        int y = MathHelper.clamp(pos[1], 0, Math.max(0, g.getScaledWindowHeight() - sh));
        AREAS.put(id, new int[]{x, y, sw, sh});
        // всё, что нарисуют после этого, масштабируется; вызывающий метод делает popMatrix
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(x, y);
        g.getMatrices().scale(s, s);
        g.getMatrices().translate(-x, -y);
        if (edit) g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0x60FFFFFF);
        return new int[]{x, y};
    }

    private static void box(DrawContext g, int x, int y, int w, int h, int accent) {
        g.fill(x, y, x + w, y + h, Config.I.hudMinimal ? 0x50000000 : 0xD0111117);
        g.fill(x, y, x + 2, y + h, accent);
        if (!Config.I.hudMinimal) g.fill(x, y, x + w, y + 1, accent);
    }
}
