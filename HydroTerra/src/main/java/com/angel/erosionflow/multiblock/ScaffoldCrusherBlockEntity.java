package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Módulo de trituración: muele las recetas de SU módulo
 * (grava→arena, roca→piedra). Ver {@link ScaffoldModuleBlockEntity}.
 */
public class ScaffoldCrusherBlockEntity extends ScaffoldModuleBlockEntity {
    public ScaffoldCrusherBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.SCAFFOLD_CRUSHER.get(), pos, state);
    }

    @Override
    public String moduleId() {
        return ScaffoldPattern.CRUSHER_ID;
    }
}
