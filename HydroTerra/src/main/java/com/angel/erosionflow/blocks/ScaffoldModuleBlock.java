package com.angel.erosionflow.blocks;

import com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * Base de los bloques módulo (trituradora, fundidora, lavadora, centrífuga,
 * coquera, compactadora, caldera, bomba de aire). Solo varía el color del
 * mapa y el BlockEntity: mismas propiedades, mismo ticker de revalidación
 * (cada 20 ticks) y mismo render de modelo.
 */
public abstract class ScaffoldModuleBlock extends BaseEntityBlock {
    protected ScaffoldModuleBlock(MapColor color) {
        super(BlockBehaviour.Properties.of().mapColor(color).strength(3F)
                .requiresCorrectToolForDrops());
    }

    /** Tipo de BlockEntity del módulo (para el ticker del servidor). */
    protected abstract BlockEntityType<? extends ScaffoldModuleBlockEntity> beType();

    /** Crea el BlockEntity concreto del módulo. */
    protected abstract ScaffoldModuleBlockEntity makeEntity(BlockPos pos, BlockState state);

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return makeEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, (BlockEntityType<ScaffoldModuleBlockEntity>) beType(),
                (lvl, pos, st, be) -> {
                    if (lvl.getGameTime() % 20 == 0) be.revalidate(lvl, pos);
                });
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
}
