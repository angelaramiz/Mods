package com.angel.erosionflow.blocks;

import com.angel.erosionflow.cobre.ControladoresMarco;
import com.angel.erosionflow.multiblock.FrameControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Controlador mínimo de estructuras de marco (H18-F5, H2-F3 lo adoptará).
 * Valida la estructura de marcos de cobre conectada: altura, carga y
 * temperatura. La propiedad {@code valido} cambia el modelo (luz verde/roja).
 * Clic derecho valida al instante y responde con el resultado. Sin ticker.
 */
public class FrameControllerBlock extends BaseEntityBlock {
    public static final BooleanProperty VALIDO = BooleanProperty.create("valido");

    public FrameControllerBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(VALIDO, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(VALIDO);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FrameControllerBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level instanceof ServerLevel sl
                && sl.getBlockEntity(pos) instanceof FrameControllerBlockEntity be) {
            ControladoresMarco.validarAhora(sl, pos, player instanceof ServerPlayer sp ? sp : null);
            ControladoresMarco.solicitar(sl, pos);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }
}
