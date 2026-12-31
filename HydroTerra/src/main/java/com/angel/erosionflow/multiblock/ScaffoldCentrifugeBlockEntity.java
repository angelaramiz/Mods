package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Módulo de centrifugado: separa el polvo mineral de la grava en seco.
 * Ver {@link ScaffoldModuleBlockEntity}.
 */
public class ScaffoldCentrifugeBlockEntity extends ScaffoldModuleBlockEntity {
    public ScaffoldCentrifugeBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.SCAFFOLD_CENTRIFUGE.get(), pos, state);
    }

    @Override
    public String moduleId() {
        return ScaffoldPattern.CENTRIFUGE_ID;
    }
}
