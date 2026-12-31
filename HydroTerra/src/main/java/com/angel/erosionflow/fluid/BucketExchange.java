package com.angel.erosionflow.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;

/**
 * Clic derecho con cubetas sobre tanques: llena mete 1000 mb todo-o-nada
 * (devuelve cubeta vacía); vacía saca 1000 mb solo si el fluido tiene
 * forma de cubeta (agua/lava sí, agua sucia no).
 */
public final class BucketExchange {
    private BucketExchange() {}

    @SuppressWarnings("unused")
    public static InteractionResult use(Level level, BlockPos pos, Player player,
                                        InteractionHand hand, BucketTank tank) {
        ItemStack held = player.getItemInHand(hand);
        FluidStack contained = FluidUtil.getFluidContained(held).orElse(FluidStack.EMPTY).copy();
        if (!contained.isEmpty()) {
            contained.setAmount(FluidType.BUCKET_VOLUME);
            if (!level.isClientSide) {
                int filled = tank.fill(contained, FluidAction.EXECUTE);
                if (filled >= FluidType.BUCKET_VOLUME && !player.isCreative()) {
                    player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (held.is(Items.BUCKET)) {
            FluidStack stored = tank.stored();
            ItemStack filledBucket = stored.isEmpty() || stored.getAmount() < FluidType.BUCKET_VOLUME
                    ? ItemStack.EMPTY
                    : FluidUtil.getFilledBucket(new FluidStack(stored.getFluid(), FluidType.BUCKET_VOLUME));
            if (filledBucket.isEmpty()) return InteractionResult.PASS;
            if (!level.isClientSide) {
                tank.drain(FluidType.BUCKET_VOLUME, FluidAction.EXECUTE);
                if (!player.isCreative()) {
                    if (held.getCount() == 1) {
                        player.setItemInHand(hand, filledBucket);
                    } else {
                        held.shrink(1);
                        if (!player.getInventory().add(filledBucket)) {
                            player.drop(filledBucket, false);
                        }
                    }
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }
}
