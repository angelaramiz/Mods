package com.angel.erosionflow.blocks;

import com.angel.erosionflow.fluid.BucketExchange;
import com.angel.erosionflow.fluid.BucketTank;
import com.angel.erosionflow.multiblock.BasicFluidTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Tanque básico de fluidos (50000 mb, cubo de cristal). Ticker de 20t
 * solo para el óxido. Cubetas y tooltip Jade vía {@link BucketTank}.
 */
public class BasicFluidTankBlock extends BaseEntityBlock {
    public BasicFluidTankBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(1.5F)
                .requiresCorrectToolForDrops().noOcclusion());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BasicFluidTankBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
            Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, com.angel.erosionflow.registry.EFBlockEntities.BASIC_FLUID_TANK.get(),
                (lvl, pos, st, be) -> {
                    if (lvl.getGameTime() % 20 == 0) be.rustTick(lvl, pos);
                });
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof BasicFluidTankBlockEntity tank) {
            net.minecraft.world.item.ItemStack held = player.getItemInHand(hand);
            if (!level.isClientSide && tank.isRusted()
                    && (held.is(net.minecraft.world.item.Items.IRON_INGOT)
                        || held.is(net.minecraft.world.item.Items.COPPER_INGOT))) {
                tank.scrubRust();
                if (!player.getAbilities().instabuild) held.shrink(1);
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            return BucketExchange.use(level, pos, player, hand, tank);
        }
        return InteractionResult.PASS;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
}
