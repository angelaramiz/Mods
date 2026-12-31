package com.angel.erosionflow.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.fluids.ForgeFlowingFluid;

/**
 * Agua ácida como el agua, salvo dos cosas: sin fuente infinita (el 2x2
 * no regenera: si no, cada tormenta dejaría manantiales eternos) y con
 * película persistente mientras llueve (el motor vainilla evapora un
 * film solitario en 0,25 s; sin esto la lluvia no dejaría nada visible).
 * Al escampar, la física retoma y los films se disipan solos.
 */
public final class AcidWaterFluid {
    private AcidWaterFluid() {}

    /** La película aguanta mientras llueve; si no, física vainilla.
     * Además solo fluye conectada: el film solitario se queda quieto
     * (wash localizado) y el conectado se comporta normal (lagunas y
     * ríos). Así el ácido no pavimenta como el agua. */
    static FluidState rainKept(FluidState current, Level level, BlockPos pos,
            java.util.function.Supplier<FluidState> vanilla) {
        if (!current.isSource() && level.isRaining() && isAcid(current)) {
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
                if (isAcid(level.getFluidState(pos.relative(dir)))) {
                    return vanilla.get();
                }
            }
            return current;
        }
        return vanilla.get();
    }

    static boolean isAcid(FluidState state) {
        return state.getType() == com.angel.erosionflow.registry.EFFluids.ACID_WATER.get()
                || state.getType() == com.angel.erosionflow.registry.EFFluids.ACID_WATER_FLOWING.get();
    }

    public static class Source extends ForgeFlowingFluid.Source {
        public Source(Properties properties) {
            super(properties);
        }

        @Override
        public boolean canConvertToSource(FluidState state, Level level, BlockPos pos) {
            return false;
        }

        @Override
        protected FluidState getNewLiquid(Level level, BlockPos pos, BlockState state) {
            return rainKept(level.getFluidState(pos), level, pos,
                    () -> super.getNewLiquid(level, pos, state));
        }

        @Override
        public net.minecraft.world.item.Item getBucket() {
            return com.angel.erosionflow.registry.EFItems.ACID_WATER_BUCKET.get();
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

        @Override
        protected FluidState getNewLiquid(Level level, BlockPos pos, BlockState state) {
            return rainKept(level.getFluidState(pos), level, pos,
                    () -> super.getNewLiquid(level, pos, state));
        }

        @Override
        public net.minecraft.world.item.Item getBucket() {
            return com.angel.erosionflow.registry.EFItems.ACID_WATER_BUCKET.get();
        }
    }
}
