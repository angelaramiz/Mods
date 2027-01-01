package com.angel.erosionflow.blocks;

import com.angel.erosionflow.multiblock.SteamBlowerBlockEntity;
import net.minecraft.core.BlockPos;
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

/** Soplador a vapor (H12-F2): consume vapor; sin combustible ni tracción de tiro. */
public class SteamBlowerBlock extends BaseEntityBlock {
    public static final BooleanProperty ACTIVO = BooleanProperty.create("activo");

    public SteamBlowerBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(ACTIVO, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVO);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SteamBlowerBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level instanceof net.minecraft.server.level.ServerLevel sl
                && level.getBlockEntity(pos) instanceof SteamBlowerBlockEntity be) {
            boolean vapor = be.disponible(sl, 1);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    vapor ? "mensaje.erosionflow.soplador_con_vapor" : "mensaje.erosionflow.soplador_sin_vapor"), false);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }
}
