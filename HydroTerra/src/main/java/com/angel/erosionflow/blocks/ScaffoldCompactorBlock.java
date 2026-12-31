package com.angel.erosionflow.blocks;

import com.angel.erosionflow.multiblock.ScaffoldCompactorBlockEntity;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * Bloque de compactación: centro del nivel medio del multibloque.
 * Su entrada es física: ítems lanzados a la chimenea (aire encima).
 */
public class ScaffoldCompactorBlock extends ScaffoldModuleBlock {
    public ScaffoldCompactorBlock() {
        super(MapColor.METAL);
    }

    @Override
    protected BlockEntityType<? extends com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity> beType() {
        return EFBlockEntities.SCAFFOLD_COMPACTOR.get();
    }

    @Override
    protected com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity makeEntity(BlockPos pos, BlockState state) {
        return new ScaffoldCompactorBlockEntity(pos, state);
    }
}
