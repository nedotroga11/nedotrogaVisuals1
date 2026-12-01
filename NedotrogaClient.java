package ru.nedotroga.nv;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class NedotrogaClient implements ClientModInitializer {
    private static KeyBinding menuKey;
    public static KeyBinding zoomKey;
    private final Set<Integer> held = new HashSet<>();
    private boolean wasDead, sprintForced, durabilityWarned;

    @Override
    public void onInitializeClient() {
        Config.load();
        Extra.register();
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("nedotroga_nv", "main"));
        menuKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.nedotroga_nv.menu", GLFW.GLFW_KEY_RIGHT_SHIFT, category));

        zoomKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.nedotroga_nv.zoom", GLFW.GLFW_KEY_C, category));

        HudElementRegistry.addLast(Identifier.of("nedotroga_nv", "hud"), Hud::render);

        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(context -> Render.frame());

        HudElementRegistry.replaceElement(VanillaHudElements.CHAT, original -> (context, counter) -> {
            boolean open = MinecraftClient.getInstance().currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen;
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(Extra.chatOffset(open), 0f);
            original.render(context, counter);
            context.getMatrices().popMatrix();
        });
        HudElementRegistry.replaceElement(VanillaHudElements.PLAYER_LIST, original -> (context, counter) -> {
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(0f, Extra.tabOffset(MinecraftClient.getInstance().options.playerListKey.isPressed()));
            original.render(context, counter);
            context.getMatrices().popMatrix();
        });
        HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, original -> (context, counter) -> {
            var player = MinecraftClient.getInstance().player;
            context.getMatrices().pushMatrix();
            if (player != null) context.getMatrices().translate(0f, Extra.hotbarOffset(player.getInventory().getSelectedSlot()));
            original.render(context, counter);
            context.getMatrices().popMatrix();
        });

        WorldRenderEvents.AFTER_ENTITIES.register(Sky::render);

        // новогоднее оформление главного меню и паузы
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof TitleScreen || screen instanceof GameMenuScreen) {
                ScreenEvents.afterRender(screen).register((s, g, mouseX, mouseY, delta) -> {
                    if (!Config.I.newYear) return;
                    Festive.garland(g, 0, 0, s.width);
                    if (s instanceof TitleScreen) {
                        g.drawCenteredTextWithShadow(client.textRenderer, Festive.countdown(), s.width / 2, 34, 0xFFFFE6A8);
                    }
                });
            }
        });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (player == MinecraftClient.getInstance().player) {
                Pvp.attacked(entity);
                Combat.attacked(entity);
                Effects.attacked(entity);
            }
            return ActionResult.PASS;
        });

        ClientSendMessageEvents.ALLOW_CHAT.register(message -> !Commands.handle(message));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    public static void say(String message) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) mc.player.sendMessage(Text.literal("§b[NV]§r " + message), false);
    }

    private void tick(MinecraftClient mc) {
        while (menuKey.wasPressed()) {
            if (mc.currentScreen == null) mc.setScreen(new Menu());
        }
        ServersScreen.replace(mc);
        if (mc.player == null || mc.world == null) return;
        Config c = Config.I;

        for (Map.Entry<String, Integer> bind : c.binds.entrySet()) {
            int code = bind.getValue();
            boolean down = InputUtil.isKeyPressed(mc.getWindow(), code);
            if (down && held.add(code) && mc.currentScreen == null) {
                // одна клавиша может переключать несколько модулей
                c.binds.forEach((name, k) -> { if (k == code) say(Modules.toggle(name)); });
                break;
            }
            if (!down) held.remove(code);
        }

        if (c.sprint && !ServerHelper.safe()) {
            mc.options.sprintKey.setPressed(true);
            sprintForced = true;
        } else if (sprintForced) {
            mc.options.sprintKey.setPressed(false);
            sprintForced = false;
        }

        boolean dead = mc.player.isDead();
        if (dead && !wasDead) Effects.deaths++;
        if (dead && !wasDead && c.deathPoint) {
            c.gpsOn = true;
            c.gpsX = (int) Math.floor(mc.player.getX());
            c.gpsZ = (int) Math.floor(mc.player.getZ());
            Config.save();
            say("Точка смерти: " + c.gpsX + " " + c.gpsZ + " (убрать: .gps off)");
        }
        wasDead = dead;

        var item = mc.player.getMainHandStack();
        boolean low = item.isDamageable() && item.getMaxDamage() - item.getDamage() < item.getMaxDamage() / 10;
        if (c.durabilityWarn && low && !durabilityWarned) say("§cОружие/инструмент скоро сломается!");
        durabilityWarned = low;

        Extra.tick(mc);
        Pvp.tick(mc);
        Effects.tick(mc);
        Ambient.tick(mc);
        Snow.tick(mc);
        Winter.tick(mc);
        Combat.tick(mc);
        ServerHelper.tick();
    }
}
