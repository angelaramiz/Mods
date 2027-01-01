package com.angel.erosionflow.blocks;

import com.angel.erosionflow.canales.CanalColadaLogica;
import com.angel.erosionflow.items.CucharonColada;
import com.angel.erosionflow.multiblock.CanalColadaBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Canal de colada abierto (H3-F11): bloque normal con forma de artesa,
 * revestido de ladrillo de arcilla refractaria de nivel 1 (el bloque en sí
 * es el revestimiento; hasta ~1,500 °C). Tiene orientación (hacia dónde
 * baja) y se conecta con los canales vecinos del mismo nivel. Solo lleva
 * metal fundido dentro; ningún bloque sólido se mueve.
 */
public class CanalColadaBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty TAPON = BooleanProperty.create("tapon");
    public static final BooleanProperty NORTE = BooleanProperty.create("norte");
    public static final BooleanProperty ESTE = BooleanProperty.create("este");
    public static final BooleanProperty SUR = BooleanProperty.create("sur");
    public static final BooleanProperty OESTE = BooleanProperty.create("oeste");

    public CanalColadaBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(TAPON, false)
                .setValue(NORTE, false).setValue(ESTE, false)
                .setValue(SUR, false).setValue(OESTE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TAPON, NORTE, ESTE, SUR, OESTE);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    private static BooleanProperty propPara(Direction d) {
        return switch (d) {
            case NORTH -> NORTE;
            case EAST -> ESTE;
            case SOUTH -> SUR;
            case WEST -> OESTE;
            default -> null;
        };
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state = defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BooleanProperty p = propPara(d);
            boolean con = level.getBlockState(pos.relative(d)).getBlock() instanceof CanalColadaBlock;
            state = state.setValue(p, con);
        }
        return state;
    }

    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        BooleanProperty p = propPara(dir);
        if (p != null) {
            boolean con = neighborState.getBlock() instanceof CanalColadaBlock
                    && neighborPos.getY() == pos.getY();
            return state.setValue(p, con);
        }
        return super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CanalColadaBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof CanalColadaBlockEntity be)) return InteractionResult.PASS;
        if (!(level instanceof net.minecraft.server.level.ServerLevel sl)) return InteractionResult.PASS;
        if (be.tapon()) {
            be.retirarTapon(sl, pos, player);
            return InteractionResult.CONSUME;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() instanceof CucharonColada) {
            if (CucharonColada.lleno(stack)) {
                be.recibirDelCucharon(stack, sl, pos, player);
            } else {
                be.llenarCucharon(stack, sl, pos, player);
            }
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level instanceof net.minecraft.server.level.ServerLevel sl
                && level.getBlockEntity(pos) instanceof CanalColadaBlockEntity be) {
            be.soltarContenido(sl, pos);
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    /** Límite de temperatura del revestimiento de nivel 1 (~1,500 °C), para Jade y documentación. */
    public static double limiteTemperaturaC() {
        return CanalColadaLogica.limiteTemperatura();
    }
}
