package com.angel.erosionflow.blocks;

import com.angel.erosionflow.multiblock.AirPumpBlockEntity;
import com.angel.erosionflow.registry.EFBlockEntities;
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
 * Bomba de aire standalone (como la bomba de agua: solo el bloque, sin
 * multibloque). Scrubber: cada segundo succiona 2 del gas dominante de
 * su chunk. Sin GUI ni combustible: colocarla ya es ponerla a limpiar.
 */
public class ScaffoldAirPumpBlock extends BaseEntityBlock {
    public ScaffoldAirPumpBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5F)
                .requiresCorrectToolForDrops());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AirPumpBlockEntity(pos, state);
    }

    /**
     * Reparación a mano: clic derecho con lingote de hierro/cobre cuando
     * está gastada (sin embudo donde echarlo). Fuera de eso, pasa.
     */
    @Override
    public net.minecraft.world.InteractionResult use(BlockState state, Level level, BlockPos pos,
                                                     net.minecraft.world.entity.player.Player player,
                                                     net.minecraft.world.InteractionHand hand,
                                                     net.minecraft.world.phys.BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof AirPumpBlockEntity pump
                && pump.isWornOut()) {
            net.minecraft.world.item.ItemStack held = player.getItemInHand(hand);
            if (!held.isEmpty() && pump.repair(held)) {
                if (!player.getAbilities().instabuild) held.shrink(1);
                return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        return net.minecraft.world.InteractionResult.PASS;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, EFBlockEntities.SCAFFOLD_AIR_PUMP.get(),
                (lvl, pos, st, be) -> {
                    if (lvl.getGameTime() % 20 == 0) be.scrubTick(lvl, pos);
                });
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
}
