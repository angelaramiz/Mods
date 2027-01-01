package com.angel.erosionflow.blocks;

import com.angel.erosionflow.atmos.Filtros;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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

import java.util.List;

/**
 * Filtro de chimenea (H6-F3): bloque normal con BlockEntity. Se instala en
 * la chimenea o entre el emisor y la chimenea. Clic derecho retira los
 * subproductos cuando ha capturado algo; la señal de comparador indica lo lleno.
 */
public class FiltroBlock extends BaseEntityBlock {
    private final Filtros.TipoFiltro tipo;

    public FiltroBlock(Filtros.TipoFiltro tipo, Properties props) {
        super(props);
        this.tipo = tipo;
    }

    public Filtros.TipoFiltro tipo() {
        return tipo;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FiltroBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                 Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof FiltroBlockEntity be)) return InteractionResult.PASS;
        if (!be.tieneDatos()) {
            player.displayClientMessage(Component.translatable("message.erosionflow.filtro_vacio"), true);
            return InteractionResult.CONSUME;
        }
        List<ItemStack> items = be.retirar();
        int total = 0;
        for (ItemStack stack : items) {
            total += stack.getCount();
            player.getInventory().placeItemBackInInventory(stack);
        }
        player.displayClientMessage(Component.translatable("message.erosionflow.filtro_retirado", total), true);
        if (level instanceof ServerLevel sl) {
            sl.sendBlockUpdated(pos, state, state, 3);
            sl.updateNeighbourForOutputSignal(pos, this);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof FiltroBlockEntity be && be.capacidad() > 0) {
            return Math.min(15, 15 * be.carga() / be.capacidad());
        }
        return 0;
    }
}
