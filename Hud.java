package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public final class Hud {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final int PANEL = 0xB0101426, ACCENT = 0xFF3D8BFF, WHITE = 0xFFFFFFFF;

    private Hud() {}

    public static void render(DrawContext g, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Config.I.hud || mc.player == null || mc.options.hudHidden) return;
        var p = mc.player;

        panel(g, mc, 6, 6, "Nedotroga Visuals-NV  |  " + mc.getCurrentFps() + " FPS  |  " + LocalTime.now().format(TIME));
        panel(g, mc, 6, 24, "XYZ " + MathHelper.floor(p.getX()) + " " + MathHelper.floor(p.getY()) + " "
                + MathHelper.floor(p.getZ()) + "  " + p.getHorizontalFacing().asString().toUpperCase());

        // броня и предмет в руке с прочностью
        int y = 44;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND}) {
            ItemStack stack = p.getEquippedStack(slot);
            if (stack.isEmpty()) continue;
            g.drawItem(stack, 8, y);
            if (stack.isDamageable()) {
                g.drawTextWithShadow(mc.textRenderer, String.valueOf(stack.getMaxDamage() - stack.getDamage()), 28, y + 4, WHITE);
            }
            y += 18;
        }

        // информация о цели
        if (mc.targetedEntity instanceof LivingEntity target) {
            int w = 130, x = g.getScaledWindowWidth() / 2 + 20, ty = g.getScaledWindowHeight() / 2 + 10;
            float part = MathHelper.clamp(target.getHealth() / target.getMaxHealth(), 0f, 1f);
            g.fill(x, ty, x + w, ty + 28, PANEL);
            g.drawTextWithShadow(mc.textRenderer, target.getName(), x + 5, ty + 5, WHITE);
            g.fill(x + 5, ty + 18, x + w - 5, ty + 22, 0xFF303448);
            g.fill(x + 5, ty + 18, x + 5 + (int) ((w - 10) * part), ty + 22, ACCENT);
        }

        if (Config.I.gpsOn) {
            double dx = Config.I.gpsX + 0.5 - p.getX(), dz = Config.I.gpsZ + 0.5 - p.getZ();
            float angle = MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - p.getYaw());
            String[] arrows = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
            String arrow = arrows[Math.floorMod(Math.round(angle / 45f), 8)];
            g.drawCenteredTextWithShadow(mc.textRenderer,
                    "GPS " + arrow + "  " + (int) Math.sqrt(dx * dx + dz * dz) + " м",
                    g.getScaledWindowWidth() / 2, 28, 0xFF6CFF8F);
        }
    }

    private static void panel(DrawContext g, MinecraftClient mc, int x, int y, String text) {
        int w = mc.textRenderer.getWidth(text) + 12;
        g.fill(x, y, x + w, y + 15, PANEL);
        g.fill(x, y, x + 2, y + 15, ACCENT);
        g.drawTextWithShadow(mc.textRenderer, text, x + 7, y + 4, WHITE);
    }
}
