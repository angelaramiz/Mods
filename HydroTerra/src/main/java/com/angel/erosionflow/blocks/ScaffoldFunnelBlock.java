package com.angel.erosionflow.blocks;

import com.angel.erosionflow.multiblock.ScaffoldFunnelBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
 * Embudo de entrada: centro del nivel superior. Buffer de 1 slot con
 * capability (las pipes lo ven) que tira del inventario de arriba cada
 * segundo; además aspira entidades en 3x2x3 (vía el módulo) y acepta
 * clic derecho para inserción directa. Modelo de caldero vanilla.
 */
public class ScaffoldFunnelBlock extends BaseEntityBlock {
    public ScaffoldFunnelBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.0F)
                .requiresCorrectToolForDrops());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ScaffoldFunnelBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, EFBlockEntities.SCAFFOLD_FUNNEL.get(),
                (lvl, pos, st, be) -> {
                    if (lvl.getGameTime() % 20 == 0) be.pullFromAbove(lvl, pos);
                });
    }

    /**
     * Clic derecho: con ítem en mano lo mete directo (si hay receta y está
     * formada); sin receta posible o con mano vacía, abre la interfaz del
     * buffer (4 slots).
     */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        boolean metido = false;
        if (!level.isClientSide
                && level.getBlockEntity(pos.below()) instanceof ScaffoldModuleBlockEntity module
                && module.isFormed() && !held.isEmpty()) {
            metido = module.tryInsertFromHand(held);
        }
        if (!metido && !level.isClientSide
                && player instanceof net.minecraft.server.level.ServerPlayer sp) {
            net.minecraftforge.network.NetworkHooks.openScreen(sp,
                    new net.minecraft.world.SimpleMenuProvider(
                            (id, inv, pl) -> new com.angel.erosionflow.gui.HatchMenu(id, inv, pos),
                            state.getBlock().getName()),
                    buf -> buf.writeBlockPos(pos));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
}
