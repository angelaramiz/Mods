package com.angel.erosionflow.blocks;

import com.angel.erosionflow.multiblock.ScaffoldFluidPortBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Puerto de fluido del multibloque (misma clase para entrada y salida;
 * el modelo/textura los distingue). El facing horizontal fijado al colocar
 * solo orienta la textura del visor (las pipes se conectan por las 6
 * caras). Ticker de 20t solo para el óxido: la lavadora tira/mete en su
 * propio latido y las pipes operan cuando quieren.
 */
public class ScaffoldFluidPortBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public ScaffoldFluidPortBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.0F)
                .requiresCorrectToolForDrops());
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ScaffoldFluidPortBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type,
                com.angel.erosionflow.registry.EFBlockEntities.SCAFFOLD_FLUID_PORT.get(),
                (lvl, pos, st, be) -> {
                    if (lvl.getGameTime() % 20 == 0) be.rustTick(lvl, pos);
                });
    }

    /**
     * Cubeta llena → mete 1000 mb al tanque (todo o nada). Cubeta vacía →
     * saca 1000 mb si el fluido tiene forma de cubeta (agua/lava sí, agua
     * sucia no: esa solo sale por pipes o lavadora).
     */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof com.angel.erosionflow.multiblock.ScaffoldFluidPortBlockEntity port) {
            net.minecraft.world.item.ItemStack held = player.getItemInHand(hand);
            if (!level.isClientSide && port.isRusted()
                    && (held.is(net.minecraft.world.item.Items.IRON_INGOT)
                        || held.is(net.minecraft.world.item.Items.COPPER_INGOT))) {
                port.scrubRust();
                if (!player.getAbilities().instabuild) held.shrink(1);
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            return com.angel.erosionflow.fluid.BucketExchange.use(level, pos, player, hand, port);
        }
        return InteractionResult.PASS;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
}
