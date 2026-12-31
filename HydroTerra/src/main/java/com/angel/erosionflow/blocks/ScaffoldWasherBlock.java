package com.angel.erosionflow.blocks;

import com.angel.erosionflow.multiblock.ScaffoldWasherBlockEntity;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/** Bloque de lavado: tercer módulo central (polvo + agua → polvo mineral + agua sucia). */
public class ScaffoldWasherBlock extends ScaffoldModuleBlock {
    public ScaffoldWasherBlock() {
        super(MapColor.COLOR_LIGHT_BLUE);
    }

    @Override
    protected BlockEntityType<? extends com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity> beType() {
        return EFBlockEntities.SCAFFOLD_WASHER.get();
    }

    @Override
    protected com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity makeEntity(BlockPos pos, BlockState state) {
        return new ScaffoldWasherBlockEntity(pos, state);
    }
}
