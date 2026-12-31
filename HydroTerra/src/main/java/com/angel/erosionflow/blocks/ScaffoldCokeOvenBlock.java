package com.angel.erosionflow.blocks;

import com.angel.erosionflow.multiblock.ScaffoldCokeOvenBlockEntity;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/** Horno de coque: quinto módulo central (cocción lenta con creosota). */
public class ScaffoldCokeOvenBlock extends ScaffoldModuleBlock {
    public ScaffoldCokeOvenBlock() {
        super(MapColor.COLOR_BROWN);
    }

    @Override
    protected BlockEntityType<? extends com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity> beType() {
        return EFBlockEntities.SCAFFOLD_COKE_OVEN.get();
    }

    @Override
    protected com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity makeEntity(BlockPos pos, BlockState state) {
        return new ScaffoldCokeOvenBlockEntity(pos, state);
    }
}
