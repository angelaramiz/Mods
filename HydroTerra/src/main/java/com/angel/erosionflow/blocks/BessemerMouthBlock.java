package com.angel.erosionflow.blocks;

import com.angel.erosionflow.bessemer.BessemerLogica;
import com.angel.erosionflow.edad.Era;
import com.angel.erosionflow.edad.ErasJugador;
import com.angel.erosionflow.items.CucharonColada;
import com.angel.erosionflow.multiblock.BessemerControllerBlockEntity;
import com.angel.erosionflow.multiblock.BessemerMouthBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Boca superior del Bessemer (H12-F2): carga por arriba con cucharón y capability de fluidos. */
public class BessemerMouthBlock extends BaseEntityBlock {
    public BessemerMouthBlock(Properties props) {
        super(props);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BessemerMouthBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel sl)) return InteractionResult.PASS;
        if (!(sl.getBlockEntity(pos) instanceof BessemerMouthBlockEntity be)) return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof CucharonColada) || !CucharonColada.lleno(stack)) {
            return InteractionResult.PASS;
        }
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        if (sp != null && !BessemerLogica.eraPermite(ErasJugador.eraDe(sp), sp.isCreative())) {
            sp.displayClientMessage(Component.translatable("mensaje.erosionflow.era_requerida",
                    Component.translatable(Era.ACERO.translationKey())), false);
            return InteractionResult.CONSUME;
        }
        BessemerControllerBlockEntity ctrl = be.resolver();
        if (ctrl == null) {
            player.displayClientMessage(Component.translatable("mensaje.erosionflow.bessemer_sin_controlador"), false);
            return InteractionResult.CONSUME;
        }
        ctrl.recibirCucharón(stack, player, sl);
        return InteractionResult.CONSUME;
    }
}
