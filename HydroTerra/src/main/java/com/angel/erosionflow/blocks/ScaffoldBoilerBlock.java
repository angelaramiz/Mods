package com.angel.erosionflow.blocks;

import com.angel.erosionflow.multiblock.ScaffoldBoilerBlockEntity;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * Bloque de caldera: centro del multibloque. Quema combustible y calienta
 * agua a vapor de alta presión.
 */
public class ScaffoldBoilerBlock extends ScaffoldModuleBlock {
    public ScaffoldBoilerBlock() {
        super(MapColor.COLOR_GRAY);
    }

    @Override
    protected BlockEntityType<? extends com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity> beType() {
        return EFBlockEntities.SCAFFOLD_BOILER.get();
    }

    @Override
    protected com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity makeEntity(BlockPos pos, BlockState state) {
        return new ScaffoldBoilerBlockEntity(pos, state);
    }
}
