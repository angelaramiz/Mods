package com.angel.erosionflow.lith;

import com.angel.erosionflow.atmos.AtmosGas;
import com.angel.erosionflow.atmos.AtmosphereSim;
import com.angel.erosionflow.atmos.AtmosphereStorage;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.sediment.SedimentAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;

import java.util.Optional;

public class LithificationTicker {
    /** Columnas muestreadas por chunk y tick (bloque de superficie vía heightmap). */
    static final int SAMPLES_PER_TICK = 16;
    /** Tope de conversiones por chunk y tick: picos de lag acotados. */
    static final int MAX_CONVERSIONS_PER_TICK = 4;

    public static void tickChunk(ServerLevel level, ChunkPos pos, int tickCount) {
        tickChunk(level, pos, tickCount, EFConfig.LITH_TICK_INTERVAL.get());
    }

    /**
     * Overload con intervalo inyectado: verificable sin config cargada ni
     * servidor (con {@code level == null} vuelve tras la compuerta).
     */
    static void tickChunk(ServerLevel level, ChunkPos pos, int tickCount, int interval) {
        if (!TickGate.shouldTickForChunk(tickCount, pos.x, pos.z, interval)) return;
        if (level == null) return;
        if (level.getChunkSource().getChunkNow(pos.x, pos.z) == null) return;

        // Aire del chunk: el SO2 concentrado erosiona sin lava (ácido en
        // el aire) y el CO2 denso litifica sin agua (aire húmedo que
        // cementa; CO2+agua → carbonatación).
        boolean gasAcidic = false;
        boolean gasHumid = false;
        int cap = MAX_CONVERSIONS_PER_TICK;
        if (EFConfig.ENABLE_ATMOSPHERE.get()) {
            int[] air = AtmosphereStorage.peek(level, pos);
            gasAcidic = AtmosphereSim.tierOf(air[AtmosGas.SO2.index]) >= 1;
            gasHumid = AtmosphereSim.tierOf(air[AtmosGas.CO2.index]) >= 2;
        }

        int converted = 0;
        int[] indices = TickGate.sampleIndices(tickCount, pos.x, pos.z, SAMPLES_PER_TICK);
        for (int i = 0; i < indices.length && converted < cap; i++) {
            int idx = indices[i];
            BlockPos target = surfaceTarget(level, pos, idx & 15, (idx >> 4) & 15);
            if (target == null) continue;
            Optional<BlockState> next = conversionFor(level, target, gasAcidic, gasHumid);
            if (next.isPresent()) {
                level.setBlock(target, next.get(), 3);
                converted++;
            }
        }
        if (converted > 0) {
            LithificationChunkStorage storage = LithificationChunkStorage.get(level);
            for (int i = 0; i < converted; i++) {
                storage.inc();
            }
        }
    }

    /** Bloque sólido de superficie de la columna (dx, dz) del chunk, o null si fuera de altura. */
    private static BlockPos surfaceTarget(ServerLevel level, ChunkPos chunk, int dx, int dz) {
        BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING,
                new BlockPos(chunk.getMinBlockX() + dx, level.getMinBuildHeight(), chunk.getMinBlockZ() + dz));
        BlockPos target = surface.below();
        if (target.getY() < level.getMinBuildHeight()) return null;
        return target;
    }

    /** Conversión aplicable al bloque según fluidos vecinos o aire (ácido/húmedo). Vacío si no toca nada. */
    private static Optional<BlockState> conversionFor(ServerLevel level, BlockPos target,
                                                      boolean gasAcidic, boolean gasHumid) {
        BlockState current = level.getBlockState(target);
        boolean cementing = false;
        boolean acidic = false;
        for (Direction dir : Direction.values()) {
            BlockPos vecino = target.relative(dir);
            // No forzar la carga síncrona de chunks vecinos no cargados al
            // borde de la zona explorada (evita tirones de TPS en exploración).
            if (!level.hasChunkAt(vecino)) continue;
            FluidState fluid = level.getFluidState(vecino);
            if (!cementing && SedimentAPI.isCementing(fluid)) cementing = true;
            if (!acidic && SedimentAPI.isAcidic(fluid)) acidic = true;
            if (cementing && acidic) break;
        }
        if (cementing || gasHumid) {
            Optional<BlockState> lithified = LithificationRule.convertForCementing(current);
            if (lithified.isPresent()) return lithified;
        }
        if (acidic || gasAcidic) {
            return LithificationRule.convertForAcidic(current);
        }
        return Optional.empty();
    }
}
