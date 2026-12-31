package com.angel.erosionflow.corrode;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Aplica {@link CorrosionRule} sobre un vecino aleatorio del bloque de
 * gas (6 direcciones). Los llamadores (capas/concentraciones de sulfuro)
 * deciden la probabilidad; aquí solo se elige vecino y se convierte.
 */
public final class CorrosionHelper {
    private CorrosionHelper() {}

    /**
     * Intenta corroeir un vecino aleatorio de la posición.
     * Devuelve true si aplicó corrosión (público para logs/partículas).
     */
    public static boolean tryCorrodeAround(ServerLevel level, BlockPos pos, RandomSource random) {
        Direction dir = Direction.values()[random.nextInt(Direction.values().length)];
        BlockPos npos = pos.relative(dir);
        BlockState neighbor = level.getBlockState(npos);
        Block result = CorrosionRule.next(neighbor.getBlock());
        if (result == null) {
            return false;
        }
        level.setBlock(npos, result.defaultBlockState(), 3);
        return true;
    }
}
