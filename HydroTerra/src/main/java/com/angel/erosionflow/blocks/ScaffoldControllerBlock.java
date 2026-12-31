package com.angel.erosionflow.blocks;

import com.angel.erosionflow.multiblock.ScaffoldControllerBlockEntity;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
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
 * Controlador del multibloque de andamio: ocupa el centro de la cara
 * norte del nivel medio (orientación fija, estilo horno de coque).
 * Clic derecho abre el PANEL DE DIAGNÓSTICO (estado + lo que el módulo
 * ve: puertos, buffer, salida): su rol es validar la estructura y
 * exponer {@code formed}/{@code tier} al módulo.
 */
public class ScaffoldControllerBlock extends BaseEntityBlock {
    public ScaffoldControllerBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(3.5F).requiresCorrectToolForDrops());
    }

    @Override
    public net.minecraft.world.InteractionResult use(BlockState state, Level level, BlockPos pos,
                                                     net.minecraft.world.entity.player.Player player,
                                                     net.minecraft.world.InteractionHand hand,
                                                     net.minecraft.world.phys.BlockHitResult hit) {
        if (!level.isClientSide
                && level.getBlockEntity(pos) instanceof ScaffoldControllerBlockEntity be
                && player instanceof net.minecraft.server.level.ServerPlayer sp) {
            CompoundTag data = com.angel.erosionflow.gui.ControllerPanel.buildData(level, be);
            var title = net.minecraft.network.chat.Component.translatable("gui.erosionflow.controller");
            net.minecraftforge.network.NetworkHooks.openScreen(sp,
                    new net.minecraft.world.SimpleMenuProvider(
                            (id, inv, pl) -> new com.angel.erosionflow.gui.ControllerMenu(
                                    id, data, level, pos, sp),
                            title),
                    buf -> buf.writeNbt(data));
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ScaffoldControllerBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, EFBlockEntities.SCAFFOLD_CONTROLLER.get(),
                (lvl, pos, st, be) -> {
                    if (lvl.getGameTime() % 20 == 0) be.revalidate(lvl, pos);
                });
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
}
