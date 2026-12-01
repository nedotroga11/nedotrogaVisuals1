package ru.nedotroga.nv;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;
import net.minecraft.world.Heightmap;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Снег на траве. Блоки видны только вам, не мешают играть и убираются при выключении. */
public final class Snow {
    private static final int RADIUS = 32, FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
    private static final Set<BlockPos> PLACED = ConcurrentHashMap.newKeySet();
    private static Object lastWorld;
    private static int cursor, timer;

    private Snow() {}

    public static boolean isDecoration(BlockView world, BlockPos pos) {
        return !PLACED.isEmpty() && world == MinecraftClient.getInstance().world && PLACED.contains(pos);
    }

    public static void tick(MinecraftClient mc) {
        if (lastWorld != mc.world) {
            PLACED.clear();
            lastWorld = mc.world;
        }
        if (++timer % 5 == 0) cleanup(mc);
        if (Config.I.weather != 4) {
            restore(mc);
            return;
        }
        int side = RADIUS * 2 + 1, total = side * side;
        for (int n = 0; n < 200; n++) {
            cursor = (cursor + 1571) % total; // обходит колонки вразброс, снег ложится постепенно
            int x = mc.player.getBlockX() + cursor % side - RADIUS;
            int z = mc.player.getBlockZ() + cursor / side - RADIUS;
            BlockPos top = mc.world.getTopPosition(Heightmap.Type.MOTION_BLOCKING, new BlockPos(x, 0, z));
            if (mc.world.getBlockState(top).isAir() && mc.world.getBlockState(top.down()).isOf(Blocks.GRASS_BLOCK)) {
                PLACED.add(top.toImmutable());
                mc.world.setBlockState(top, Blocks.SNOW.getDefaultState(), FLAGS);
            }
        }
    }

    /** Забывает позиции, где уже стоит настоящий блок, и убирает снег без опоры. */
    private static void cleanup(MinecraftClient mc) {
        for (BlockPos pos : PLACED) {
            if (!mc.world.getBlockState(pos).isOf(Blocks.SNOW)) {
                PLACED.remove(pos);
            } else if (!mc.world.getBlockState(pos.down()).isOf(Blocks.GRASS_BLOCK)) {
                PLACED.remove(pos);
                mc.world.setBlockState(pos, Blocks.AIR.getDefaultState(), FLAGS);
            }
        }
    }

    private static void restore(MinecraftClient mc) {
        int n = 0;
        for (BlockPos pos : PLACED) {
            if (++n > 500) break;
            PLACED.remove(pos);
            if (mc.world.getBlockState(pos).isOf(Blocks.SNOW)) mc.world.setBlockState(pos, Blocks.AIR.getDefaultState(), FLAGS);
        }
    }
}
