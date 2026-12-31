package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.recipe.ErosionFlowRecipe;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;

/**
 * Módulo de coque: carbón → coque + creosota, troncos → carbón vegetal
 * + creosota. Solo gestiona la SALIDA de creosota (no consume líquidos):
 * si no hay hueco, pausa como la lavadora.
 *
 * <p>EXENTO del acople de caldera (la pirolisis real va SIN aire) y
 * exento de combustible externo (sus propios gases alimentan el fuego).
 * Emite gas de coquería mientras trabaja: CH4 + CO2 por segundo.</p>
 */
public class ScaffoldCokeOvenBlockEntity extends ScaffoldModuleBlockEntity {
    public ScaffoldCokeOvenBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.SCAFFOLD_COKE_OVEN.get(), pos, state);
    }

    @Override
    public String moduleId() {
        return ScaffoldPattern.COKE_OVEN_ID;
    }

    @Override
    protected boolean checkFinishFluids(Level level, BlockPos pos, ErosionFlowRecipe recipe, int lane) {
        FluidStack toFill = recipe.getByproductFluid();
        if (toFill.isEmpty()) return true;
        var ports = boundFluidPorts(false);
        return ScaffoldFluidPortBlockEntity.spaceIn(ports, toFill.getFluid()) >= toFill.getAmount();
    }

    @Override
    protected void applyFinishFluids(Level level, BlockPos pos, ErosionFlowRecipe recipe, int lane) {
        FluidStack toFill = recipe.getByproductFluid();
        if (toFill.isEmpty()) return;
        var ports = boundFluidPorts(false);
        ScaffoldFluidPortBlockEntity.fillHandlers(ports, toFill.copy(), FluidAction.EXECUTE);
    }

    @Override
    protected void onActiveTick(Level level, BlockPos pos) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel sl)) return;
        // Gas de coquería: CH4 + CO2 al aire (la pirolisis del carbón los suelta).
        var chunk = new net.minecraft.world.level.ChunkPos(pos);
        var storage = com.angel.erosionflow.atmos.AtmosphereStorage.get(sl);
        storage.add(chunk, com.angel.erosionflow.atmos.AtmosGas.CH4, 4);
        storage.add(chunk, com.angel.erosionflow.atmos.AtmosGas.CO2, 4);
        // Y ventea vapor por la chimenea (1 capa cada ~80 ticks).
        if (sl.random.nextInt(4) != 0) return;
        BlockPos above = pos.above().above();
        BlockState existing = sl.getBlockState(above);
        net.minecraft.world.level.block.Block steam =
                com.angel.erosionflow.blocks.EFBlocks.STEAM_LAYER.get();
        if (existing.isAir()) {
            sl.setBlock(above, steam.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 1), 3);
        } else if (existing.is(steam) && existing.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS) < 8) {
            sl.setBlock(above, existing.cycle(net.minecraft.world.level.block.SnowLayerBlock.LAYERS), 3);
        }
    }
}
