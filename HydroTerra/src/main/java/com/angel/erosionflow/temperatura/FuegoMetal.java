package com.angel.erosionflow.temperatura;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Ignición de bloques inflamables cercanos al metal fundido (H3-F7). */
public final class FuegoMetal {
    private FuegoMetal() {}

    public static boolean esInflamable(BlockState state) {
        if (state == null || state.isAir()) return false;
        if (state.ignitedByLava()) return true;
        if (state.is(BlockTags.PLANKS) || state.is(BlockTags.LOGS)
                || state.is(BlockTags.LEAVES) || state.is(BlockTags.WOOL)
                || state.is(BlockTags.WOOL_CARPETS) || state.is(BlockTags.WOODEN_SLABS)
                || state.is(BlockTags.WOODEN_STAIRS) || state.is(BlockTags.WOODEN_FENCES)
                || state.is(BlockTags.WOODEN_DOORS) || state.is(BlockTags.WOODEN_TRAPDOORS)
                || state.is(BlockTags.BANNERS)) {
            return true;
        }
        var key = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(state.getBlock());
        String path = key == null ? "" : key.getPath();
        return path.endsWith("_planks") || path.endsWith("_log") || path.endsWith("_wood")
                || path.endsWith("_leaves") || path.contains("wool") || path.endsWith("_carpet")
                || path.endsWith("_slab") || path.endsWith("_stairs") || path.endsWith("_fence")
                || path.endsWith("_door") || path.endsWith("_trapdoor") || path.endsWith("_banner");
    }

    public static int ignitar(ServerLevel sl, BlockPos pos) {
        int encendidos = 0;
        for (Direction d : Direction.values()) {
            BlockPos np = pos.relative(d);
            if (!sl.isLoaded(np)) continue;
            if (!esInflamable(sl.getBlockState(np))) continue;
            BlockPos fuego = np.above();
            if (sl.getBlockState(fuego).isAir() && BaseFireBlock.canBePlacedAt(sl, fuego, Direction.UP)) {
                sl.setBlockAndUpdate(fuego, BaseFireBlock.getState(sl, fuego));
                encendidos++;
            } else if (sl.getBlockState(fuego).isAir()) {
                sl.setBlockAndUpdate(fuego, net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState());
                encendidos++;
            }
        }
        // también los bloques justo encima del metal
        BlockPos arriba = pos.above();
        if (sl.getBlockState(arriba).isAir() && BaseFireBlock.canBePlacedAt(sl, arriba, Direction.UP)) {
            sl.setBlockAndUpdate(arriba, BaseFireBlock.getState(sl, arriba));
            encendidos++;
        }
        return encendidos;
    }
}
