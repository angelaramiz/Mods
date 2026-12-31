package com.angel.erosionflow.blocks;

import com.angel.erosionflow.multiblock.ScaffoldCrusherBlockEntity;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * Bloque de trituración: centro del nivel medio del multibloque. Migra
 * el trabajo del controlador v1 (que era procesar) al corazón del cubo;
 * su entrada es física: ítems lanzados a la chimenea (aire encima).
 */
public class ScaffoldCrusherBlock extends ScaffoldModuleBlock {
    public ScaffoldCrusherBlock() {
        super(MapColor.METAL);
    }

    @Override
    protected BlockEntityType<? extends com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity> beType() {
        return EFBlockEntities.SCAFFOLD_CRUSHER.get();
    }

    @Override
    protected com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity makeEntity(BlockPos pos, BlockState state) {
        return new ScaffoldCrusherBlockEntity(pos, state);
    }
}
