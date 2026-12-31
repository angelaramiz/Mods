package com.angel.erosionflow.blocks;

import com.angel.erosionflow.multiblock.ScaffoldCentrifugeBlockEntity;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/** Bloque de centrifugado: cuarto módulo central (grava → polvo mineral en seco). */
public class ScaffoldCentrifugeBlock extends ScaffoldModuleBlock {
    public ScaffoldCentrifugeBlock() {
        super(MapColor.METAL);
    }

    @Override
    protected BlockEntityType<? extends com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity> beType() {
        return EFBlockEntities.SCAFFOLD_CENTRIFUGE.get();
    }

    @Override
    protected com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity makeEntity(BlockPos pos, BlockState state) {
        return new ScaffoldCentrifugeBlockEntity(pos, state);
    }
}
