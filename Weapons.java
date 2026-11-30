package ru.nedotroga.nv;

import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** 3D-модели мечей: встроенный пакет ресурсов, который можно включать и выключать. */
public final class Weapons {
    private static final Identifier ID = Identifier.of("nedotroga_nv", "weapons");

    private Weapons() {}

    public static void register() {
        FabricLoader.getInstance().getModContainer("nedotroga_nv").ifPresent(mod ->
                ResourceLoader.registerBuiltinPack(ID, mod, Text.literal("Nedotroga: 3D оружие"), PackActivationType.NORMAL));
    }

    public static boolean enabled() {
        return MinecraftClient.getInstance().getResourcePackManager().getEnabledIds().contains(ID.toString());
    }

    /** Игра перезагрузит ресурсы, это занимает несколько секунд. */
    public static void toggle() {
        MinecraftClient mc = MinecraftClient.getInstance();
        var manager = mc.getResourcePackManager();
        if (enabled()) {
            manager.disable(ID.toString());
        } else {
            manager.enable(ID.toString());
        }
        mc.options.refreshResourcePacks(manager);
    }
}
