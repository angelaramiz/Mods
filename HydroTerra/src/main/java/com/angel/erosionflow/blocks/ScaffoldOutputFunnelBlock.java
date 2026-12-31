package com.angel.erosionflow.blocks;

import com.angel.erosionflow.multiblock.ScaffoldOutputFunnelBlockEntity;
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
 * Embudo de salida: recogida alternativa en la base (vale tolva vanilla
 * o este bloque). Empuja su buffer de 1 slot hacia abajo cada segundo.
 * Modelo de tolva vanilla para distinguirlo del de entrada.
 */
public class ScaffoldOutputFunnelBlock extends BaseEntityBlock {
    public ScaffoldOutputFunnelBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0F)
                .requiresCorrectToolForDrops());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ScaffoldOutputFunnelBlockEntity(pos, state);
    }

    /**
     * Clic derecho: abre la interfaz del buffer (4 slots). El empuje hacia
     * abajo es automático.
     */
    @Override
    public net.minecraft.world.InteractionResult use(BlockState state, Level level, BlockPos pos,
                                                     net.minecraft.world.entity.player.Player player,
                                                     net.minecraft.world.InteractionHand hand,
                                                     net.minecraft.world.phys.BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ScaffoldOutputFunnelBlockEntity) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                net.minecraftforge.network.NetworkHooks.openScreen(sp,
                        new net.minecraft.world.SimpleMenuProvider(
                                (id, inv, pl) -> new com.angel.erosionflow.gui.HatchMenu(id, inv,
                                        pos),
                                getTitle(state)),
                        buf -> buf.writeBlockPos(pos));
            }
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static net.minecraft.network.chat.Component getTitle(BlockState state) {
        return state.getBlock().getName();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, EFBlockEntities.SCAFFOLD_OUTPUT_FUNNEL.get(),
                (lvl, pos, st, be) -> {
                    if (lvl.getGameTime() % 20 == 0) be.pushDown(lvl, pos);
                });
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
}
