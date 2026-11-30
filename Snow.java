package ru.nedotroga.nv;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

import java.util.HashMap;
import java.util.Map;

/** Снег на траве. Блоки ставятся только на вашей стороне и убираются при выключении. */
public final class Snow {
    private static final int RADIUS = 32, FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
    private static final Map<BlockPos, BlockState> PLACED = new HashMap<>();
    private static Object lastWorld;
    private static int cursor;

    private Snow() {}

    public static void tick(MinecraftClient mc) {
        if (lastWorld != mc.world) {
            PLACED.clear();
            lastWorld = mc.world;
        }
        if (Config.I.weather != 4) {
            restore(mc);
            return;
        }
        int side = RADIUS * 2 + 1, total = side * side;
        for (int n = 0; n < 300; n++) {
            cursor = (cursor + 1571) % total; // обходит колонки вразброс, снег ложится постепенно
            int x = mc.player.getBlockX() + cursor % side - RADIUS;
            int z = mc.player.getBlockZ() + cursor / side - RADIUS;
            BlockPos top = mc.world.getTopPosition(Heightmap.Type.MOTION_BLOCKING, new BlockPos(x, 0, z));
            BlockState here = mc.world.getBlockState(top);
            boolean free = here.isAir() || here.isOf(Blocks.SHORT_GRASS);
            if (free && mc.world.getBlockState(top.down()).isOf(Blocks.GRASS_BLOCK)) {
                PLACED.putIfAbsent(top.toImmutable(), here);
                mc.world.setBlockState(top, Blocks.SNOW.getDefaultState(), FLAGS);
            }
        }
    }

    private static void restore(MinecraftClient mc) {
        var it = PLACED.entrySet().iterator();
        for (int n = 0; n < 500 && it.hasNext(); n++) {
            var entry = it.next();
            if (mc.world.getBlockState(entry.getKey()).isOf(Blocks.SNOW)) {
                mc.world.setBlockState(entry.getKey(), entry.getValue(), FLAGS);
            }
            it.remove();
        }
    }
}
