package com.angel.erosionflow.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.fluids.ForgeFlowingFluid;

/**
 * Lodo ácido con clases propias solo para prohibir la fuente infinita
 * 2x2 (si no, cada hondonada sería un manantial eterno de cubos).
 * Sin cubeta: el lodo se recoge... no se recoge (se seca a tierra).
 */
public final class MudFluid {
    private MudFluid() {}

    public static class Source extends ForgeFlowingFluid.Source {
        public Source(Properties properties) {
            super(properties);
        }

        @Override
        public boolean canConvertToSource(FluidState state, Level level, BlockPos pos) {
            return false;
        }
    }

    public static class Flowing extends ForgeFlowingFluid.Flowing {
        public Flowing(Properties properties) {
            super(properties);
        }

        @Override
        public boolean canConvertToSource(FluidState state, Level level, BlockPos pos) {
            return false;
        }
    }
}
