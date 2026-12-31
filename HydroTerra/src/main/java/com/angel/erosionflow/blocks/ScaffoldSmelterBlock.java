package com.angel.erosionflow.blocks;

import com.angel.erosionflow.multiblock.ScaffoldSmelterBlockEntity;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/** Bloque de fundición: segundo módulo central del multibloque (arena→vidrio). */
public class ScaffoldSmelterBlock extends ScaffoldModuleBlock {
    public ScaffoldSmelterBlock() {
        super(MapColor.COLOR_ORANGE);
    }

    @Override
    protected BlockEntityType<? extends com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity> beType() {
        return EFBlockEntities.SCAFFOLD_SMELTER.get();
    }

    @Override
    protected com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity makeEntity(BlockPos pos, BlockState state) {
        return new ScaffoldSmelterBlockEntity(pos, state);
    }
}
