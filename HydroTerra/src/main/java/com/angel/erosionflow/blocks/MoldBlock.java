package com.angel.erosionflow.blocks;

import com.angel.erosionflow.multiblock.MoldBlockEntity;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Molde para lingote, lámina o bloque (H3-F7). */
public class MoldBlock extends BaseEntityBlock {
    public enum Tipo {
        LINGOTE(9), LAMINA(9), BLOQUE(81), BARRA(9);
        private final int pepitas;
        Tipo(int pepitas) { this.pepitas = pepitas; }
        public int capacidadPepitas() { return pepitas; }
        public double capacidadMb() {
            return com.angel.erosionflow.temperatura.MetalPepitas.mb(pepitas);
        }
    }

    private final Tipo tipo;

    public MoldBlock(Properties props, Tipo tipo) {
        super(props);
        this.tipo = tipo;
    }

    public Tipo tipo() { return tipo; }
    public double capacidadMb() { return tipo.capacidadMb(); }
    public int capacidadPepitas() { return tipo.capacidadPepitas(); }

    @Override
    public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MoldBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                   BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return (lvl, pos, st, be) -> {
            if (be instanceof MoldBlockEntity m && lvl instanceof ServerLevel sl) {
                m.tick(sl, pos, st, sl.getGameTime());
            }
        };
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                 Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof MoldBlockEntity be)) return InteractionResult.PASS;
        ServerLevel sl = (ServerLevel) level;
        long ahora = sl.getGameTime();
        if (be.tienePieza()) {
            if (be.recoger(sl, pos, player)) {
                player.displayClientMessage(Component.literal("Pieza recogida"), false);
            }
            return InteractionResult.CONSUME;
        }
        net.minecraft.world.item.ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() instanceof com.angel.erosionflow.items.CucharonColada) {
            String msg = be.verterDesdeCucharon(sl, pos, player, stack);
            player.displayClientMessage(Component.literal(msg), false);
            return InteractionResult.CONSUME;
        }
        String msg = be.verterDesde(sl, pos, ahora);
        player.displayClientMessage(Component.literal(msg), false);
        return InteractionResult.CONSUME;
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level instanceof ServerLevel sl
                && level.getBlockEntity(pos) instanceof MoldBlockEntity be) {
            be.soltarContenido(sl, pos);
        }
        super.playerWillDestroy(level, pos, state, player);
    }
}
