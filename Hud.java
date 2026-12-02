package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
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

/** HUD. Открой чат (T) и перетаскивай элементы мышью, колёсико меняет размер. */
public final class Hud {
    public static final String[] IDS = {"main", "coords", "armor", "cps", "target", "effects", "combo", "gps", "hotkeys", "social", "inventory", "keys", "stats", "compass", "staff", "net", "newyear", "supplies", "modules", "pops", "reach", "cooldowns", "timers", "toasts"};
    public static final String[] NAMES = {"Название", "Координаты", "Броня", "CPS", "Цель", "Эффекты", "Серия ударов", "GPS", "Горячие клавиши", "Игроки рядом", "Инвентарь", "Клавиши WASD", "Статистика", "Компас", "Staff List", "Пинг и скорость", "До Нового года", "Запасы", "Список модулей", "Тотемы", "Дистанция удара", "Перезарядка", "Таймеры", "Уведомления"};
    public static final String[] THEMES = {"Фиолет", "Океан", "Закат", "Мята", "Новый год", "Монохром"};
    private static final int[][] THEME_COLORS = {{0x9B6CFF, 0x4FD1FF}, {0x2AE8FF, 0x4F7BFF}, {0xFF9A3A, 0xFF4F9E},
            {0x3DFFB0, 0x2AC6FF}, {0xFF5252, 0xFFD36B}, {0xFFFFFF, 0x9A9AB4}};
    private static final int LOGO = 0, FPS = 1, PING = 2, CLOCK = 3, USER = 4, PIN = 5, BOLT = 6, POTION = 7, KEYBOARD = 8,
            SHIELD = 9, TARGET = 10, TIMER = 11, HEART = 12, STAR = 13, ARROW = 14, LIST = 15;
    private static final Identifier ICONS = Identifier.of("nedotroga_nv", "textures/gui/hud_icons.png");
    private static final Identifier SHADOW = Identifier.of("nedotroga_nv", "textures/gui/hud_shadow.png");
    private static final Style FONT = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("nedotroga_nv", "ui")));
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final int WHITE = 0xFFFFFFFF, GRAY = 0xFFA4A4B8;

    private static String dragging;
    private static int grabX, grabY;
    private static boolean wasDown, leftWas, rightWas, edit, down;
    private static final Map<String, int[]> AREAS = new HashMap<>();
    private static final long START = System.currentTimeMillis();
    private static final Deque<Long> LEFT = new ArrayDeque<>(), RIGHT = new ArrayDeque<>();
    private static final List<Toast> TOASTS = new ArrayList<>();
    private static final Map<String, Float> ANIM = new HashMap<>();
    private static long lastFrame;
    private static float step = 0.2f;

    private static LivingEntity shownTarget;
    private static long targetSeen;
    private static float health = 1f, ghost = 1f, appear;

    private record Toast(String text, long start) {}
    private record Row(String left, String right, int rightColor) {}

    private Hud() {}

    public static void toast(String text) {
        TOASTS.add(new Toast(text, System.currentTimeMillis()));
        if (TOASTS.size() > 5) TOASTS.remove(0);
    }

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

    // ---------- цвета, текст, значки ----------

    private static boolean shown(String id) {
        return !Config.I.hudHidden.getOrDefault(id, false);
    }

    private static int blend(int a, int b, double k) {
        int result = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = (a >> shift) & 255, to = (b >> shift) & 255;
            result |= (from + (int) ((to - from) * MathHelper.clamp(k, 0, 1))) << shift;
        }
        return result;
    }

    /** Переливающийся цвет темы; offset сдвигает волну вдоль строки или списка. */
    private static int theme(String id, double offset) {
        double k = (Math.sin(System.currentTimeMillis() / 600.0 - offset) + 1) / 2;
        int own = Config.I.hudColors.getOrDefault(id, -1);
        if (own >= 0) return blend(Effects.palette(own), 0xFFFFFF, k * 0.45);
        int[] pair = THEME_COLORS[Math.floorMod(Config.I.hudTheme, THEME_COLORS.length)];
        return blend(pair[0], pair[1], k);
    }

    private static int alpha(int color, float a) {
        int value = Math.max(5, (int) ((color >>> 24) * MathHelper.clamp(a, 0f, 1f)));
        return (value << 24) | (color & 0xFFFFFF);
    }

    /** Свой шрифт знает латиницу и кириллицу; для остальных символов берётся обычный. */
    private static Text styled(String value) {
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            boolean known = ch >= 32 && ch < 127 || ch >= 'А' && ch <= 'я' || "Ёё•×…‹›«»—–№°∞·".indexOf(ch) >= 0;
            if (!known) return Text.literal(value);
        }
        return Text.literal(value).setStyle(FONT);
    }

    private static int width(String value) {
        return MinecraftClient.getInstance().textRenderer.getWidth(styled(value));
    }

    private static void write(DrawContext g, String value, int x, int y, int color) {
        g.drawText(MinecraftClient.getInstance().textRenderer, styled(value), x, y, color, true);
    }

    private static void gradient(DrawContext g, String id, String value, int x, int y) {
        for (int i = 0; i < value.length(); i++) {
            String letter = value.substring(i, i + 1);
            write(g, letter, x, y, theme(id, i * 0.45));
            x += width(letter);
        }
    }

    private static void icon(DrawContext g, int index, int x, int y, int size, int color) {
        g.drawTexture(RenderPipelines.GUI_TEXTURED, ICONS, x, y, (index % 8) * 32f, (index / 8) * 32f,
                size, size, 32, 32, 256, 64, color);
    }

    private static void piece(DrawContext g, int x, int y, int w, int h, int u, int v, int rw, int rh) {
        if (w > 0 && h > 0) g.drawTexture(RenderPipelines.GUI_TEXTURED, SHADOW, x, y, u, v, w, h, rw, rh, 64, 64);
    }

    /** Мягкая тень вокруг панели (картинка, растянутая по девяти частям). */
    private static void shadow(DrawContext g, int x, int y, int w, int h) {
        int out = 8, c = 12;
        int left = x - out, top = y - out, fullW = w + out * 2, fullH = h + out * 2;
        int cw = Math.min(c, fullW / 2), ch = Math.min(c, fullH / 2);
        int midW = fullW - cw * 2, midH = fullH - ch * 2;
        piece(g, left, top, cw, ch, 0, 0, 24, 24);
        piece(g, left + cw, top, midW, ch, 24, 0, 16, 24);
        piece(g, left + fullW - cw, top, cw, ch, 40, 0, 24, 24);
        piece(g, left, top + ch, cw, midH, 0, 24, 24, 16);
        piece(g, left + fullW - cw, top + ch, cw, midH, 40, 24, 24, 16);
        piece(g, left, top + fullH - ch, cw, ch, 0, 40, 24, 24);
        piece(g, left + cw, top + fullH - ch, midW, ch, 24, 40, 16, 24);
        piece(g, left + fullW - cw, top + fullH - ch, cw, ch, 40, 40, 24, 24);
    }

    private static int glass() {
        int a = MathHelper.clamp(Config.I.hudOpacity, 0, 100) * 255 / 100;
        return (a << 24) | 0x0C0C13;
    }

    /** Основная панель: тень, тёмное стекло, тонкий блик сверху. */
    private static void panel(DrawContext g, String id, int x, int y, int w, int h) {
        if (Config.I.hudOpacity > 20) shadow(g, x, y, w, h);
        Ui.round(g, x, y, w, h, 6, glass());
        g.fill(x + 6, y, x + w - 6, y + 1, 0x24FFFFFF);
        if (Config.I.newYear) {
            Ui.round(g, x + 5, y - 1.5f, w - 10, 3, 1.5f, 0xF0F4FAFF);
            for (int i = 9; i < w - 12; i += 19) Ui.round(g, x + i, y - 2.5f, 7, 4, 2, 0xF0FFFFFF);
        }
    }

    /** Квадратик со значком в цвете темы. */
    private static void badge(DrawContext g, String id, int index, int x, int y) {
        Ui.round(g, x, y, 12, 12, 4, alpha(theme(id, 0), 0.28f));
        icon(g, index, x + 2, y + 2, 8, theme(id, 0));
    }

    private static float approach(String key, float target) {
        float now = ANIM.getOrDefault(key, target);
        now += (target - now) * step;
        ANIM.put(key, now);
        return now;
    }

    // ---------- перетаскивание ----------

    /** Возвращает позицию элемента и двигает его, пока открыт чат. Вызывающий делает popMatrix. */
    private static int[] place(DrawContext g, String id, int defX, int defY, int w, int h) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int[] pos = Config.I.hudPos.getOrDefault(id, new int[]{defX, defY});
        float s = Config.I.hudScale.getOrDefault(id, 1f);
        if (edit) {
            int mx = (int) mc.mouse.getScaledX(mc.getWindow()), my = (int) mc.mouse.getScaledY(mc.getWindow());
            boolean over = mx >= pos[0] && mx < pos[0] + w * s && my >= pos[1] && my < pos[1] + h * s;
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
        int sw = Math.round(w * s), sh = Math.round(h * s);
        int x = MathHelper.clamp(pos[0], 0, Math.max(0, g.getScaledWindowWidth() - sw));
        int y = MathHelper.clamp(pos[1], 0, Math.max(0, g.getScaledWindowHeight() - sh));
        AREAS.put(id, new int[]{x, y, sw, sh});
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(x, y);
        g.getMatrices().scale(s, s);
        g.getMatrices().translate(-x, -y);
        if (edit) g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0x50FFFFFF);
        return new int[]{x, y};
    }

    private static void done(DrawContext g) {
        g.getMatrices().popMatrix();
    }

    // ---------- главный цикл ----------

    public static void render(DrawContext g, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        var p = mc.player;
        Config c = Config.I;
        long now = System.nanoTime();
        step = 1 - (float) Math.exp(-Math.min(0.05, (now - lastFrame) / 1e9) * 14);
        lastFrame = now;
        countClicks(mc);
        healthAlert(g, mc);
        if (Effects.flash > 0) {
            g.fill(0, 0, g.getScaledWindowWidth(), g.getScaledWindowHeight(), ((int) (Effects.flash * 120) << 24) | 0xFFC060);
        }
        edit = mc.currentScreen instanceof ChatScreen;
        down = edit && GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (!down && dragging != null) {
            dragging = null;
            Config.save();
        }
        AREAS.clear();
        int w = g.getScaledWindowWidth(), h = g.getScaledWindowHeight(), midX = w / 2, midY = h / 2;

        if (c.hud) {
            watermark(g, mc);
            coords(g, mc, 6, h - 40);
            chip(g, "cps", BOLT, "CPS " + LEFT.size() + " | " + RIGHT.size(), 6, 28);
            armor(g, mc, midX + 8, h - 62);
            effects(g, mc, w - 130, 70);
            target(g, mc, midX + 24, midY + 14);
            int combo = Pvp.combo();
            if (combo > 0 || edit) chip(g, "combo", STAR, "Серия " + combo, midX - 30, midY + 30);
        }
        if (c.gpsOn || edit) gps(g, mc, midX - 36, 30);
        if (c.hotkeys) hotkeys(g, w - 120, 150);
        if (c.social && !ServerHelper.safe()) simple(g, "social", USER, "Рядом", Extra.nearby(mc), w - 120, 210);
        if (c.inventory) inventory(g, mc, 6, h - 108);
        if (c.island) island(g, mc);
        if (c.keystrokes) keys(g, mc, 6, h - 175);
        if (c.stats) {
            long seconds = (System.currentTimeMillis() - START) / 1000;
            panelList(g, "stats", LIST, "Статистика", List.of(
                    new Row("Убийства", String.valueOf(Effects.kills), WHITE),
                    new Row("Смерти", String.valueOf(Effects.deaths), WHITE),
                    new Row("В игре", String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60), GRAY)), 6, 130);
        }
        if (c.compass) compass(g, p.getYaw(), midX - 70, 50);
        if (c.staffList) staff(g, mc, 6, 70);
        if (c.netInfo) {
            double speed = Math.hypot(p.getX() - p.lastX, p.getZ() - p.lastZ) * 20;
            chip(g, "net", BOLT, String.format("%.1f бл/с", speed), 80, 28);
        }
        if (c.newYear && c.countdown) chip(g, "newyear", STAR, Festive.countdown(), midX - 90, 72);
        if (c.supplies) supplies(g, mc, midX + 100, h - 24);
        if (c.moduleList) arrayList(g, w - 4, 6);
        if (c.popCounter) {
            List<String> pops = Combat.popLines();
            if (!pops.isEmpty() || edit) simple(g, "pops", HEART, "Тотемы", pops, w - 120, 90);
        }
        if (c.reachInfo && !ServerHelper.safe()) chip(g, "reach", TARGET, Combat.reachLine(), midX + 24, midY + 66);
        if (c.cooldownHud) cooldowns(g, mc, midX - 50, midY + 46);
        if (c.timers) {
            List<String> timers = ServerHelper.timerLines();
            if (!timers.isEmpty() || edit) simple(g, "timers", TIMER, "Таймеры", timers, w - 120, 34);
        }
        toasts(g, w - 6, h - 70);
        Combat.hud(g, mc);
        wasDown = down;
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

    // ---------- элементы ----------

    /** Маленькая плашка: значок и одна строка. */
    private static void chip(DrawContext g, String id, int index, String value, int defX, int defY) {
        if (!shown(id)) return;
        int w = width(value) + 24;
        int[] pos = place(g, id, defX, defY, w, 18);
        panel(g, id, pos[0], pos[1], w, 18);
        badge(g, id, index, pos[0] + 3, pos[1] + 3);
        write(g, value, pos[0] + 19, pos[1] + 5, WHITE);
        done(g);
    }

    private static void watermark(DrawContext g, MinecraftClient mc) {
        if (!shown("main")) return;
        var entry = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        String name = "nedotroga";
        String[] values = {mc.player.getName().getString(), mc.getCurrentFps() + " fps",
                (entry == null ? 0 : entry.getLatency()) + " ms", LocalTime.now().format(TIME)};
        int[] icons = {USER, FPS, PING, CLOCK};
        int brand = 22 + width(name) + 6;
        int info = 6;
        for (String value : values) info += width(value) + 18;
        int w = brand + 4 + info;
        int[] pos = place(g, "main", 6, 6, w, 18);
        int x = pos[0], y = pos[1];
        panel(g, "main", x, y, brand, 18);
        Ui.round(g, x + 3, y + 3, 15, 12, 4, theme("main", 0));
        icon(g, LOGO, x + 5, y + 4, 11, WHITE);
        gradient(g, "main", name, x + 22, y + 5);
        panel(g, "main", x + brand + 4, y, info, 18);
        int at = x + brand + 10;
        for (int i = 0; i < values.length; i++) {
            icon(g, icons[i], at, y + 5, 8, theme("main", i * 0.8));
            write(g, values[i], at + 11, y + 5, 0xFFE6E6F0);
            at += width(values[i]) + 18;
        }
        done(g);
    }

    private static void coords(DrawContext g, MinecraftClient mc, int defX, int defY) {
        var p = mc.player;
        String value = MathHelper.floor(p.getX()) + "  " + MathHelper.floor(p.getY()) + "  " + MathHelper.floor(p.getZ())
                + "  ·  " + p.getHorizontalFacing().asString().toUpperCase();
        chip(g, "coords", PIN, value, defX, defY);
    }

    private static void panelList(DrawContext g, String id, int index, String title, List<Row> rows, int defX, int defY) {
        if (!shown(id)) return;
        int wanted = width(title) + 34;
        for (Row row : rows) wanted = Math.max(wanted, width(row.left()) + width(row.right()) + 26);
        wanted = Math.max(wanted, 88);
        int w = Math.round(approach(id + "w", wanted));
        int h = 19 + rows.size() * 12 + (rows.isEmpty() ? 0 : 3);
        int[] pos = place(g, id, defX, defY, w, h);
        int x = pos[0], y = pos[1];
        panel(g, id, x, y, w, h);
        badge(g, id, index, x + 4, y + 4);
        write(g, title, x + 20, y + 6, WHITE);
        if (!rows.isEmpty()) {
            for (int i = 0; i < w - 12; i += 4) g.fill(x + 6 + i, y + 18, x + 6 + Math.min(i + 4, w - 12), y + 19, alpha(theme(id, i * 0.04), 0.7f));
        }
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            int ry = y + 22 + i * 12;
            write(g, row.left(), x + 7, ry, 0xFFE2E2EC);
            write(g, row.right(), x + w - 7 - width(row.right()), ry, row.rightColor());
        }
        done(g);
    }

    private static void simple(DrawContext g, String id, int index, String title, List<String> lines, int defX, int defY) {
        List<Row> rows = new ArrayList<>();
        for (String line : lines) rows.add(new Row(line.replace("• ", "").replace("★ ", "+ "), "", GRAY));
        panelList(g, id, index, title, rows, defX, defY);
    }

    private static void hotkeys(DrawContext g, int defX, int defY) {
        List<Row> rows = new ArrayList<>();
        Config.I.binds.forEach((module, code) -> {
            String key = code >= GLFW.GLFW_KEY_F1 && code <= GLFW.GLFW_KEY_F12
                    ? "F" + (code - GLFW.GLFW_KEY_F1 + 1) : String.valueOf((char) code.intValue());
            rows.add(new Row(module, "[" + key + "]", Modules.isOn(module) ? theme("hotkeys", 0) : 0xFF6E6E80));
        });
        if (!rows.isEmpty() || edit) panelList(g, "hotkeys", KEYBOARD, "Бинды", rows, defX, defY);
    }

    private static void effects(DrawContext g, MinecraftClient mc, int defX, int defY) {
        if (!shown("effects")) return;
        List<StatusEffectInstance> list = new ArrayList<>();
        for (StatusEffectInstance e : mc.player.getStatusEffects()) {
            if (Config.I.fullbright && e.isInfinite() && e.getEffectType().equals(StatusEffects.NIGHT_VISION)) continue;
            list.add(e);
        }
        if (list.isEmpty() && !edit) return;
        int wanted = 90;
        for (StatusEffectInstance e : list) wanted = Math.max(wanted, width(effectName(e)) + 62);
        int w = Math.round(approach("effectsw", wanted));
        int h = 19 + list.size() * 13 + (list.isEmpty() ? 0 : 3);
        int[] pos = place(g, "effects", defX, defY, w, h);
        int x = pos[0], y = pos[1];
        panel(g, "effects", x, y, w, h);
        badge(g, "effects", POTION, x + 4, y + 4);
        write(g, "Эффекты", x + 20, y + 6, WHITE);
        for (int i = 0; i < list.size(); i++) {
            StatusEffectInstance e = list.get(i);
            int ry = y + 21 + i * 13;
            var key = e.getEffectType().getKey();
            if (key.isPresent()) {
                g.drawGuiTexture(RenderPipelines.GUI_TEXTURED,
                        Identifier.ofVanilla("mob_effect/" + key.get().getValue().getPath()), x + 6, ry - 1, 10, 10);
            }
            write(g, effectName(e), x + 20, ry, 0xFFE2E2EC);
            int seconds = e.getDuration() / 20;
            String time = e.isInfinite() ? "∞" : String.format("%d:%02d", seconds / 60, seconds % 60);
            int color = !e.isInfinite() && seconds < 10 ? 0xFFFF6464 : theme("effects", i * 0.6);
            write(g, time, x + w - 7 - width(time), ry, color);
        }
        done(g);
    }

    private static String effectName(StatusEffectInstance e) {
        String level = e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : "";
        return e.getEffectType().value().getName().getString() + level;
    }

    private static void face(DrawContext g, MinecraftClient mc, LivingEntity entity, int x, int y, int size) {
        var entry = entity instanceof PlayerEntity && mc.getNetworkHandler() != null
                ? mc.getNetworkHandler().getPlayerListEntry(entity.getUuid()) : null;
        if (entry != null) {
            PlayerSkinDrawer.draw(g, entry.getSkinTextures(), x, y, size, WHITE);
        } else {
            Ui.round(g, x, y, size, size, 5, alpha(theme("target", 0), 0.3f));
            icon(g, TARGET, x + size / 4, y + size / 4, size / 2, theme("target", 0));
        }
    }

    private static void staff(DrawContext g, MinecraftClient mc, int defX, int defY) {
        List<String> names = Staff.online(mc);
        if (names.isEmpty() && !edit) return;
        List<Row> rows = new ArrayList<>();
        for (String name : names) rows.add(new Row(name.replace("• ", ""), "в сети", 0xFFFF8A5C));
        panelList(g, "staff", SHIELD, "Staff " + names.size(), rows, defX, defY);
    }

    private static void target(DrawContext g, MinecraftClient mc, int defX, int defY) {
        if (!shown("target")) return;
        long now = System.currentTimeMillis();
        LivingEntity looking = mc.targetedEntity instanceof LivingEntity l ? l : null;
        if (looking == null && edit) looking = mc.player;
        if (looking != null) {
            if (looking != shownTarget) health = ghost = MathHelper.clamp(looking.getHealth() / looking.getMaxHealth(), 0f, 1f);
            shownTarget = looking;
            targetSeen = now;
        }
        boolean visible = shownTarget != null && now - targetSeen < 900 && !shownTarget.isRemoved();
        appear += ((visible ? 1f : 0f) - appear) * step;
        if (shownTarget == null || appear < 0.04f) return;
        LivingEntity target = shownTarget;
        float part = MathHelper.clamp(target.getHealth() / target.getMaxHealth(), 0f, 1f);
        health += (part - health) * step;
        ghost += (health - ghost) * step * 0.25f; // «след» от урона догоняет медленнее

        int w = 148, h = 44;
        int[] pos = place(g, "target", defX, defY, w, h);
        int x = pos[0], y = pos[1];
        float scale = 0.85f + 0.15f * appear;
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(x + w / 2f, y + h / 2f);
        g.getMatrices().scale(scale, scale);
        g.getMatrices().translate(-(x + w / 2f), -(y + h / 2f));
        panel(g, "target", x, y, w, h);
        face(g, mc, target, x + 5, y + 6, 32);
        if (target.hurtTime > 0) Ui.round(g, x + 5, y + 6, 32, 32, 3, ((target.hurtTime * 14) << 24) | 0xFF3030);

        boolean extra = Config.I.targetExtra && !ServerHelper.safe();
        String name = target.getName().getString();
        while (name.length() > 3 && width(name) > 100) name = name.substring(0, name.length() - 1);
        write(g, name, x + 42, y + 6, WHITE);
        int bar = w - 48;
        Ui.round(g, x + 42, y + 33, bar, 5, 2.5f, 0x60000000);
        Ui.round(g, x + 42, y + 33, bar * ghost, 5, 2.5f, 0xC0FFFFFF);
        int steps = Math.max(1, Math.round(bar * health / 6));
        for (int i = 0; i < steps; i++) {
            float from = x + 42 + bar * health * i / steps;
            Ui.round(g, from, y + 33, bar * health / steps + 0.5f, 5, i == 0 || i == steps - 1 ? 2.5f : 0, theme("target", i * 0.3));
        }
        if (extra) {
            String info = String.format("%.1f HP · %.1f м", target.getHealth() + target.getAbsorptionAmount(), mc.player.distanceTo(target));
            write(g, info, x + 42, y + 16, GRAY);
            g.getMatrices().pushMatrix();
            g.getMatrices().translate(x + 42, y + 24);
            g.getMatrices().scale(0.5f, 0.5f);
            int ix = 0;
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
                ItemStack stack = target.getEquippedStack(slot);
                if (stack.isEmpty()) continue;
                g.drawItem(stack, ix, 0);
                ix += 18;
            }
            g.getMatrices().popMatrix();
        }
        g.getMatrices().popMatrix();
        done(g);
    }

    private static void armor(DrawContext g, MinecraftClient mc, int defX, int defY) {
        if (!shown("armor")) return;
        List<ItemStack> items = new ArrayList<>();
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND}) {
            ItemStack stack = mc.player.getEquippedStack(slot);
            if (!stack.isEmpty()) items.add(stack);
        }
        if (items.isEmpty() && !edit) return;
        int w = Math.max(1, items.size()) * 20 + 6;
        int[] pos = place(g, "armor", defX, defY, w, 24);
        panel(g, "armor", pos[0], pos[1], w, 24);
        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i);
            int x = pos[0] + 5 + i * 20, y = pos[1] + 2;
            g.drawItem(stack, x, y);
            if (stack.isDamageable() && stack.getMaxDamage() > 0) {
                float left = MathHelper.clamp(1f - stack.getDamage() / (float) stack.getMaxDamage(), 0f, 1f);
                Ui.round(g, x + 1, y + 18, 14, 2, 1, 0x80000000);
                Ui.round(g, x + 1, y + 18, 14 * left, 2, 1, blend(0xFF4040, 0x4CFF8A, left));
            }
        }
        done(g);
    }

    private static void inventory(DrawContext g, MinecraftClient mc, int defX, int defY) {
        if (!shown("inventory")) return;
        int w = 9 * 18 + 8, h = 3 * 18 + 22;
        int[] pos = place(g, "inventory", defX, defY, w, h);
        panel(g, "inventory", pos[0], pos[1], w, h);
        int free = 0;
        for (int i = 0; i < 27; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i + 9);
            int x = pos[0] + 5 + (i % 9) * 18, y = pos[1] + 19 + (i / 9) * 18;
            Ui.round(g, x, y, 16, 16, 4, 0x20FFFFFF);
            if (stack.isEmpty()) {
                free++;
            } else {
                g.drawItem(stack, x, y);
                g.drawStackOverlay(mc.textRenderer, stack, x, y);
            }
        }
        badge(g, "inventory", LIST, pos[0] + 4, pos[1] + 4);
        write(g, "Инвентарь  " + free + "/27", pos[0] + 20, pos[1] + 6, WHITE);
        done(g);
    }

    private static void supplies(DrawContext g, MinecraftClient mc, int defX, int defY) {
        if (!shown("supplies")) return;
        Item[] items = {Items.TOTEM_OF_UNDYING, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, Items.ARROW};
        int[] count = new int[items.length];
        var inventory = mc.player.getInventory();
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            for (int k = 0; k < items.length; k++) if (stack.isOf(items[k])) count[k] += stack.getCount();
        }
        int used = 0;
        for (int n : count) if (n > 0) used++;
        if (used == 0 && !edit) return;
        int w = Math.max(1, used) * 38 + 8;
        int[] pos = place(g, "supplies", defX, defY, w, 22);
        panel(g, "supplies", pos[0], pos[1], w, 22);
        int x = pos[0] + 6;
        for (int k = 0; k < items.length; k++) {
            if (count[k] == 0) continue;
            g.drawItem(new ItemStack(items[k]), x, pos[1] + 3);
            write(g, String.valueOf(count[k]), x + 19, pos[1] + 7, WHITE);
            x += 38;
        }
        done(g);
    }

    private static void cooldowns(DrawContext g, MinecraftClient mc, int defX, int defY) {
        if (!shown("cooldowns")) return;
        var manager = mc.player.getItemCooldownManager();
        List<ItemStack> waiting = new ArrayList<>();
        List<Item> seen = new ArrayList<>();
        for (int i = 0; i <= 9; i++) {
            ItemStack stack = i == 9 ? mc.player.getOffHandStack() : mc.player.getInventory().getStack(i);
            if (stack.isEmpty() || seen.contains(stack.getItem())) continue;
            seen.add(stack.getItem());
            if (manager.getCooldownProgress(stack, 0f) > 0f) waiting.add(stack);
        }
        if (waiting.isEmpty() && !edit) return;
        int w = Math.max(1, waiting.size()) * 22 + 6;
        int[] pos = place(g, "cooldowns", defX, defY, w, 26);
        panel(g, "cooldowns", pos[0], pos[1], w, 26);
        for (int i = 0; i < waiting.size(); i++) {
            ItemStack stack = waiting.get(i);
            int x = pos[0] + 6 + i * 22;
            g.drawItem(stack, x, pos[1] + 3);
            float left = manager.getCooldownProgress(stack, 0f);
            Ui.round(g, x, pos[1] + 21, 16, 2.5f, 1.2f, 0x80000000);
            Ui.round(g, x, pos[1] + 21, 16 * left, 2.5f, 1.2f, theme("cooldowns", i * 0.5));
        }
        done(g);
    }

    private static void keys(DrawContext g, MinecraftClient mc, int defX, int defY) {
        if (!shown("keys")) return;
        int[] pos = place(g, "keys", defX, defY, 64, 60);
        var o = mc.options;
        key(g, "W", pos[0] + 22, pos[1], 20, 20, o.forwardKey.isPressed());
        key(g, "A", pos[0], pos[1] + 22, 20, 20, o.leftKey.isPressed());
        key(g, "S", pos[0] + 22, pos[1] + 22, 20, 20, o.backKey.isPressed());
        key(g, "D", pos[0] + 44, pos[1] + 22, 20, 20, o.rightKey.isPressed());
        key(g, "SPACE", pos[0], pos[1] + 44, 64, 14, o.jumpKey.isPressed());
        done(g);
    }

    private static void key(DrawContext g, String name, int x, int y, int w, int h, boolean pressed) {
        float k = approach("key" + name, pressed ? 1f : 0f);
        Ui.round(g, x, y, w, h, 5, glass());
        if (k > 0.03f) Ui.round(g, x, y, w, h, 5, alpha(theme("keys", 0), k * 0.85f));
        write(g, name, x + (w - width(name)) / 2, y + (h - 8) / 2, WHITE);
    }

    private static void gps(DrawContext g, MinecraftClient mc, int defX, int defY) {
        if (!shown("gps")) return;
        var p = mc.player;
        double dx = Config.I.gpsX + 0.5 - p.getX(), dz = Config.I.gpsZ + 0.5 - p.getZ();
        float angle = MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - p.getYaw());
        String value = Config.I.gpsOn ? (int) Math.sqrt(dx * dx + dz * dz) + " м" : "GPS";
        int w = width(value) + 30;
        int[] pos = place(g, "gps", defX, defY, w, 22);
        panel(g, "gps", pos[0], pos[1], w, 22);
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(pos[0] + 12, pos[1] + 11);
        g.getMatrices().rotate((float) Math.toRadians(angle));
        icon(g, ARROW, -7, -7, 14, theme("gps", 0));
        g.getMatrices().popMatrix();
        write(g, value, pos[0] + 24, pos[1] + 7, WHITE);
        done(g);
    }

    private static void compass(DrawContext g, float yaw, int defX, int defY) {
        if (!shown("compass")) return;
        int w = 140;
        int[] pos = place(g, "compass", defX, defY, w, 18);
        panel(g, "compass", pos[0], pos[1], w, 18);
        String[] marks = {"Ю", "ЮЗ", "З", "СЗ", "С", "СВ", "В", "ЮВ"};
        for (int i = 0; i < 8; i++) {
            float delta = MathHelper.wrapDegrees(i * 45f - yaw);
            if (Math.abs(delta) > 90) continue;
            int x = pos[0] + w / 2 + Math.round(delta * 0.68f);
            float fade = 1f - Math.abs(delta) / 100f;
            write(g, marks[i], x - width(marks[i]) / 2, pos[1] + 5, alpha(i % 2 == 0 ? WHITE : GRAY, fade));
        }
        Ui.round(g, pos[0] + w / 2f - 1, pos[1] + 15, 2, 3, 1, theme("compass", 0));
        done(g);
    }

    private static void arrayList(DrawContext g, int right, int defY) {
        if (!shown("modules")) return;
        List<String> on = new ArrayList<>();
        for (String name : Modules.NAMES) if (Modules.isOn(name)) on.add(name);
        on.sort((a, b) -> width(b) - width(a));
        int w = 20;
        for (String name : on) w = Math.max(w, width(name) + 12);
        int[] pos = place(g, "modules", right - w, defY, w, Math.max(12, on.size() * 11));
        for (int i = 0; i < on.size(); i++) {
            int tw = width(on.get(i)), y = pos[1] + i * 11, x = pos[0] + w - tw - 9;
            g.fill(x, y, pos[0] + w - 2, y + 11, glass());
            g.fill(pos[0] + w - 2, y, pos[0] + w, y + 11, theme("modules", i * 0.35));
            write(g, on.get(i), x + 4, y + 2, theme("modules", i * 0.35));
        }
        done(g);
    }

    private static void toasts(DrawContext g, int right, int bottom) {
        if (!shown("toasts")) return;
        long now = System.currentTimeMillis();
        TOASTS.removeIf(t -> now - t.start() > 2600);
        List<Toast> list = new ArrayList<>(TOASTS);
        if (list.isEmpty()) {
            if (!edit) return;
            list.add(new Toast("Уведомления: вкл", now - 600));
        }
        int w = 100;
        for (Toast t : list) w = Math.max(w, width(t.text()) + 28);
        int h = list.size() * 24;
        int[] pos = place(g, "toasts", right - w, bottom - h, w, h);
        for (int i = 0; i < list.size(); i++) {
            Toast t = list.get(i);
            float age = now - t.start();
            float in = Math.min(1f, age / 220f), out = Math.min(1f, Math.max(0f, (2600 - age) / 250f));
            float show = 1 - (1 - Math.min(in, out)) * (1 - Math.min(in, out));
            int x = pos[0] + Math.round((1 - show) * (w + 10)), y = pos[1] + i * 24;
            boolean off = t.text().endsWith("выкл");
            int color = off ? 0xFFFF6464 : t.text().endsWith("вкл") ? 0xFF4CFF8A : theme("toasts", 0);
            panel(g, "toasts", x, y, w, 20);
            Ui.round(g, x + 4, y + 4, 12, 12, 4, alpha(color, 0.28f));
            icon(g, off ? TIMER : BOLT, x + 6, y + 6, 8, color);
            write(g, t.text(), x + 21, y + 6, WHITE);
            Ui.round(g, x + 5, y + 18, (w - 10) * Math.max(0f, 1 - age / 2600f), 1.5f, 0.7f, color);
        }
        done(g);
    }

    private static void healthAlert(DrawContext g, MinecraftClient mc) {
        var p = mc.player;
        if (!Config.I.healthAlert || p.isCreative() || p.isSpectator() || p.getHealth() > 6f || p.isDead()) return;
        int w = g.getScaledWindowWidth(), h = g.getScaledWindowHeight();
        float pulse = 0.6f + 0.4f * (float) Math.sin(System.currentTimeMillis() / 180.0);
        for (int i = 0; i < 14; i++) {
            int color = ((int) (pulse * (14 - i) * 9) << 24) | 0xD01020, edge = i * 3;
            g.fill(edge, edge, w - edge, edge + 3, color);
            g.fill(edge, h - edge - 3, w - edge, h - edge, color);
            g.fill(edge, edge + 3, edge + 3, h - edge - 3, color);
            g.fill(w - edge - 3, edge + 3, w - edge, h - edge - 3, color);
        }
    }

    // ---------- Dynamic Island ----------

    private static final String[] QUICK = {"hud", "hitbox", "fullbright", "fpsboost"};
    private static final String[] QUICK_NAMES = {"HUD", "Бокс", "Свет", "FPS"};
    private static float islandWidth = 90;

    private static void island(DrawContext g, MinecraftClient mc) {
        String note = Extra.note(), music = Extra.music();
        String value = note != null ? note : music != null ? music
                : LocalTime.now().format(TIME) + "  ·  день " + (mc.world.getTimeOfDay() / 24000 + 1);
        int wanted = Math.max(width(value) + 34, edit ? 200 : 90);
        islandWidth += (wanted - islandWidth) * step;
        int w = Math.round(islandWidth), h = edit ? 36 : 18, x = g.getScaledWindowWidth() / 2 - w / 2, y = 4;
        shadow(g, x, y, w, h);
        Ui.round(g, x, y, w, h, 9, 0xF0000000);
        icon(g, note != null ? BOLT : music != null ? STAR : CLOCK, x + 7, y + 5, 8, theme("main", 0));
        write(g, value, x + (w - width(value)) / 2 + 5, y + 5, WHITE);
        if (!edit) return;
        int mx = (int) mc.mouse.getScaledX(mc.getWindow()), my = (int) mc.mouse.getScaledY(mc.getWindow());
        for (int i = 0; i < QUICK.length; i++) {
            int bx = g.getScaledWindowWidth() / 2 - 94 + i * 48, by = y + 19;
            Ui.round(g, bx, by, 44, 13, 6, Modules.isOn(QUICK[i]) ? theme("main", i * 0.5) : 0xFF2A2A38);
            write(g, QUICK_NAMES[i], bx + (44 - width(QUICK_NAMES[i])) / 2, by + 3, WHITE);
            if (down && !wasDown && mx >= bx && mx < bx + 44 && my >= by && my < by + 13) Modules.toggle(QUICK[i]);
        }
    }
}
