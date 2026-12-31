package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Módulo de compactación (espejo de la prensa GTCEu): comprime las
 * recetas de SU módulo (4 polvo de piedra → roca, 4 arena → arenisca).
 * Seco como la trituradora. Ver {@link ScaffoldModuleBlockEntity}.
 */
public class ScaffoldCompactorBlockEntity extends ScaffoldModuleBlockEntity {
    public ScaffoldCompactorBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.SCAFFOLD_COMPACTOR.get(), pos, state);
    }

    @Override
    public String moduleId() {
        return ScaffoldPattern.COMPACTOR_ID;
    }
}
