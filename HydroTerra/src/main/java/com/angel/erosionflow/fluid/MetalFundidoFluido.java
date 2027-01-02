package com.angel.erosionflow.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.fluids.ForgeFlowingFluid;

/**
 * H3-F16: fluidos de metal fundido SIN propagación vanilla. El metal ya no
 * usa el esparcimiento infinito de {@code FlowingFluid}; su movimiento lo
 * gobierna el motor finito de celdas ({@code FundidosActivos}). Estos
 * fluidos siguen registrados para tanques/crisol/cucharón/recetas y para
 * conservar los blockstates legados de mundos guardados.
 */
public final class MetalFundidoFluido {
    private MetalFundidoFluido() {}

    /** Fluido fuente sin tick ni spread vanilla. */
    public static class Fuente extends ForgeFlowingFluid.Source {
        public Fuente(Properties properties) {
            super(properties);
        }

        @Override
        protected void spread(Level level, BlockPos pos, FluidState state) {
            // El metal finito se mueve solo por FundidosActivos (celdas 0..81 pepitas).
        }

        @Override
        public void tick(Level level, BlockPos pos, FluidState state) {
            // Sin tick de fluido vanilla.
        }
    }

    /** Fluido en movimiento sin tick ni spread vanilla. */
    public static class Flujo extends ForgeFlowingFluid.Flowing {
        public Flujo(Properties properties) {
            super(properties);
        }

        @Override
        protected void spread(Level level, BlockPos pos, FluidState state) {
            // El metal finito se mueve solo por FundidosActivos (celdas 0..81 pepitas).
        }

        @Override
        public void tick(Level level, BlockPos pos, FluidState state) {
            // Sin tick de fluido vanilla.
        }
    }
}
