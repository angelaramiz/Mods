package com.angel.erosionflow.blocks;

import com.angel.erosionflow.cobre.CarbonizacionLogica;
import com.angel.erosionflow.cobre.EmisionesH18;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Pila o fosa de carbonización (H18-F1-C1). Se carga con troncos (hasta 4)
 * y madura sola: 24,000 ticks con multiplicadorTiempo=1. No tiene tick
 * continuo; el avance se calcula por gameTime al consultar o cargar el
 * bloque. Se cobra con clic derecho vacío y emite humo una sola vez al
 * completarse (ApiEmisiones).
 */
public class CarbonizationPileBlock extends BaseEntityBlock {
    public static final IntegerProperty ESTADO = IntegerProperty.create("estado", 0, 2);

    public CarbonizationPileBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(ESTADO, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ESTADO);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CarbonizationPileBlockEntity(pos, state);
    }

    private static void decir(Player player, Component msg) {
        player.displayClientMessage(msg, true);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel sl)) return InteractionResult.PASS;
        if (!(sl.getBlockEntity(pos) instanceof CarbonizationPileBlockEntity be)) return InteractionResult.PASS;
        long ahora = sl.getGameTime();
        be.actualizar(sl, ahora);
        ItemStack stack = player.getItemInHand(hand);

        if (!stack.isEmpty() && stack.is(ItemTags.LOGS) && !be.listo()) {
            if (be.troncos() >= CarbonizacionLogica.MAX_TRONCOS) {
                decir(player, Component.translatable("mensaje.erosionflow.pila_llena"));
                return InteractionResult.CONSUME;
            }
            if (!player.isCreative()) stack.shrink(1);
            be.agregarTronco(ahora);
            be.sincronizar(sl);
            decir(player, Component.translatable("mensaje.erosionflow.pila_cargada", be.troncos()));
            return InteractionResult.CONSUME;
        }
        if (stack.isEmpty() && player.isShiftKeyDown()) {
            double pct = be.progreso(ahora) * 100.0;
            decir(player, Component.translatable("mensaje.erosionflow.pila_estado", be.troncos(),
                    String.format(java.util.Locale.ROOT, "%.0f", pct)));
            return InteractionResult.CONSUME;
        }
        if (be.listo()) {
            int n = be.troncos();
            be.cobrar();
            ItemStack carbon = new ItemStack(Items.CHARCOAL, n);
            if (!player.getInventory().add(carbon)) {
                Block.popResource(sl, pos.above(), carbon);
            }
            sl.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7F, 1.2F);
            be.sincronizar(sl);
            decir(player, Component.translatable("mensaje.erosionflow.pila_carbon", n));
            return InteractionResult.CONSUME;
        }
        if (be.troncos() > 0) {
            double pct = be.progreso(ahora) * 100.0;
            decir(player, Component.translatable("mensaje.erosionflow.pila_estado", be.troncos(),
                    String.format(java.util.Locale.ROOT, "%.0f", pct)));
        }
        return InteractionResult.PASS;
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level instanceof ServerLevel sl
                && sl.getBlockEntity(pos) instanceof CarbonizationPileBlockEntity be) {
            be.soltarContenido(sl, pos, be.listo());
        }
        super.playerWillDestroy(level, pos, state, player);
    }
}
