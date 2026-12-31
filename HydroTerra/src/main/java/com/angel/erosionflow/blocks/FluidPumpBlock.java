package com.angel.erosionflow.blocks;

import com.angel.erosionflow.fluid.BucketExchange;
import com.angel.erosionflow.fluid.BucketTank;
import com.angel.erosionflow.multiblock.FluidPumpBlockEntity;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Bomba de fluidos: recoge fuentes del entorno (3x3x2 debajo) y empuja
 * al inventario de debajo. Buffer 4000 mb. Textura lateral de pistón.
 */
public class FluidPumpBlock extends BaseEntityBlock {
    public FluidPumpBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5F)
                .requiresCorrectToolForDrops());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluidPumpBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, EFBlockEntities.FLUID_PUMP.get(),
                (lvl, pos, st, be) -> {
                    if (lvl.getGameTime() % 20 == 0) be.pumpTick(lvl, pos);
                });
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof FluidPumpBlockEntity pump) {
            net.minecraft.world.item.ItemStack held = player.getItemInHand(hand);
            if (!level.isClientSide && pump.isRusted()
                    && (held.is(net.minecraft.world.item.Items.IRON_INGOT)
                        || held.is(net.minecraft.world.item.Items.COPPER_INGOT))) {
                pump.scrubRust();
                if (!player.getAbilities().instabuild) held.shrink(1);
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        if (level.getBlockEntity(pos) instanceof BucketTank tank) {
            return BucketExchange.use(level, pos, player, hand, tank);
        }
        return InteractionResult.PASS;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
}
