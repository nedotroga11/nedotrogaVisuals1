package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** HUD. Открой чат (T) и перетаскивай элементы мышью. */
public final class Hud {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final int PANEL = 0xD0111117, ACCENT = 0xFF8B6CFF, WHITE = 0xFFFFFFFF, GRAY = 0xFFB9B9C8;
    private static String dragging;
    private static int grabX, grabY;
    private static boolean wasDown;

    private Hud() {}

    public static void render(DrawContext g, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        var p = mc.player;
        boolean edit = mc.currentScreen instanceof ChatScreen;
        boolean down = edit && GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (!down && dragging != null) {
            dragging = null;
            Config.save();
        }

        if (Config.I.hud) {
            // название визуалов рядом с информацией
            String title = "NEDOTROGA VISUALS";
            String info = mc.getCurrentFps() + " FPS  •  " + LocalTime.now().format(TIME);
            int titleW = mc.textRenderer.getWidth(title) + 12;
            int w = titleW + mc.textRenderer.getWidth(info) + 14;
            int[] pos = place(g, mc, "main", 6, 6, w, 18, edit, down);
            box(g, pos[0], pos[1], w, 18);
            g.fillGradient(pos[0] + 2, pos[1] + 2, pos[0] + titleW, pos[1] + 16, ACCENT, 0xFF4A3AB0);
            g.drawTextWithShadow(mc.textRenderer, title, pos[0] + 7, pos[1] + 5, WHITE);
            g.drawTextWithShadow(mc.textRenderer, info, pos[0] + titleW + 7, pos[1] + 5, GRAY);

            String xyz = "XYZ " + MathHelper.floor(p.getX()) + " " + MathHelper.floor(p.getY()) + " "
                    + MathHelper.floor(p.getZ()) + "  " + p.getHorizontalFacing().asString().toUpperCase();
            int cw = mc.textRenderer.getWidth(xyz) + 12;
            int[] cp = place(g, mc, "coords", 6, 28, cw, 18, edit, down);
            box(g, cp[0], cp[1], cw, 18);
            g.drawTextWithShadow(mc.textRenderer, xyz, cp[0] + 6, cp[1] + 5, WHITE);

            int[] ap = place(g, mc, "armor", 6, 50, 52, 94, edit, down);
            box(g, ap[0], ap[1], 52, 94);
            int y = ap[1] + 3;
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND}) {
                ItemStack stack = p.getEquippedStack(slot);
                if (!stack.isEmpty()) {
                    g.drawItem(stack, ap[0] + 4, y);
                    if (stack.isDamageable()) {
                        g.drawTextWithShadow(mc.textRenderer, String.valueOf(stack.getMaxDamage() - stack.getDamage()),
                                ap[0] + 23, y + 4, WHITE);
                    }
                }
                y += 18;
            }

            LivingEntity target = mc.targetedEntity instanceof LivingEntity l ? l : null;
            if (target != null || edit) {
                int tw = 130;
                int[] tp = place(g, mc, "target", g.getScaledWindowWidth() / 2 + 20, g.getScaledWindowHeight() / 2 + 10,
                        tw, 28, edit, down);
                box(g, tp[0], tp[1], tw, 28);
                float part = target == null ? 1f : MathHelper.clamp(target.getHealth() / target.getMaxHealth(), 0f, 1f);
                g.drawTextWithShadow(mc.textRenderer, target == null ? "Цель" : target.getName().getString(),
                        tp[0] + 6, tp[1] + 6, WHITE);
                g.fill(tp[0] + 6, tp[1] + 19, tp[0] + tw - 6, tp[1] + 23, 0xFF2A2A38);
                g.fill(tp[0] + 6, tp[1] + 19, tp[0] + 6 + (int) ((tw - 12) * part), tp[1] + 23, ACCENT);
            }
        }
        wasDown = down;

        if (Config.I.gpsOn) {
            double dx = Config.I.gpsX + 0.5 - p.getX(), dz = Config.I.gpsZ + 0.5 - p.getZ();
            float angle = MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - p.getYaw());
            String[] arrows = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
            g.drawCenteredTextWithShadow(mc.textRenderer, "GPS " + arrows[Math.floorMod(Math.round(angle / 45f), 8)]
                    + "  " + (int) Math.sqrt(dx * dx + dz * dz) + " м", g.getScaledWindowWidth() / 2, 28, 0xFF6CFF8F);
        }
    }

    /** Возвращает позицию элемента и двигает его, пока открыт чат. */
    private static int[] place(DrawContext g, MinecraftClient mc, String id, int defX, int defY,
                               int w, int h, boolean edit, boolean down) {
        int[] pos = Config.I.hudPos.getOrDefault(id, new int[]{defX, defY});
        if (edit) {
            int mx = (int) mc.mouse.getScaledX(mc.getWindow()), my = (int) mc.mouse.getScaledY(mc.getWindow());
            boolean over = mx >= pos[0] && mx < pos[0] + w && my >= pos[1] && my < pos[1] + h;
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
        int x = MathHelper.clamp(pos[0], 0, Math.max(0, g.getScaledWindowWidth() - w));
        int y = MathHelper.clamp(pos[1], 0, Math.max(0, g.getScaledWindowHeight() - h));
        if (edit) g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0x80FFFFFF);
        return new int[]{x, y};
    }

    private static void box(DrawContext g, int x, int y, int w, int h) {
        g.fill(x + 1, y, x + w - 1, y + h, PANEL);
        g.fill(x, y + 1, x + 1, y + h - 1, PANEL);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, PANEL);
    }
}
