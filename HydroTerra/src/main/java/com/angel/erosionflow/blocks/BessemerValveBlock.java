package com.angel.erosionflow.blocks;

import com.angel.erosionflow.bessemer.BessemerLogica;
import com.angel.erosionflow.edad.ErasJugador;
import com.angel.erosionflow.items.CucharonColada;
import com.angel.erosionflow.multiblock.BessemerControllerBlockEntity;
import com.angel.erosionflow.multiblock.BessemerValveBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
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
 * Válvula de sangrado lateral del Bessemer (H12-F2). Se abre con clic
 * derecho (palanca manual) o con redstone (propiedad {@code senal}). El
 * acero pendiente sale por su cara {@code facing} hacia un canal de colada,
 * un molde o un cucharón.
 */
public class BessemerValveBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ABIERTA = BooleanProperty.create("abierta");
    public static final BooleanProperty SENAL = BooleanProperty.create("senal");

    public BessemerValveBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(ABIERTA, false)
                .setValue(SENAL, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ABIERTA, SENAL);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState st = defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
        boolean senal = ctx.getLevel().hasNeighborSignal(ctx.getClickedPos());
        return st.setValue(SENAL, senal);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BessemerValveBlockEntity(pos, state);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                                BlockPos fromPos, boolean moving) {
        super.neighborChanged(state, level, pos, block, fromPos, moving);
        if (level.isClientSide) return;
        boolean senal = level.hasNeighborSignal(pos);
        if (state.getValue(SENAL) != senal) {
            level.setBlock(pos, state.setValue(SENAL, senal), 3);
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel sl)) return InteractionResult.PASS;
        if (!(sl.getBlockEntity(pos) instanceof BessemerValveBlockEntity be)) return InteractionResult.PASS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        if (sp != null && !BessemerLogica.eraPermite(ErasJugador.eraDe(sp), sp.isCreative())) {
            sp.displayClientMessage(Component.translatable("mensaje.erosionflow.era_requerida",
                    Component.translatable(com.angel.erosionflow.edad.Era.ACERO.translationKey())), false);
            return InteractionResult.CONSUME;
        }
        ItemStack stack = player.getItemInHand(hand);
        BessemerControllerBlockEntity ctrl = be.resolver(sl);
        if (stack.getItem() instanceof CucharonColada && !CucharonColada.lleno(stack) && ctrl != null
                && ctrl.aceroPendienteMb() > 0) {
            ctrl.llenarCucharonDesdeValvula(stack, player, sl, ahora(sl));
            return InteractionResult.CONSUME;
        }
        boolean nueva = !state.getValue(ABIERTA);
        sl.setBlock(pos, state.setValue(ABIERTA, nueva), 3);
        player.displayClientMessage(Component.translatable(
                nueva ? "mensaje.erosionflow.valvula_abierta" : "mensaje.erosionflow.valvula_cerrada"), false);
        return InteractionResult.CONSUME;
    }

    private static long ahora(ServerLevel sl) {
        return sl.getGameTime();
    }

    public static boolean estaAbierta(Level level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        if (!(st.getBlock() instanceof BessemerValveBlock)) return false;
        return BessemerLogica.valvulaAbierta(st.getValue(ABIERTA), level.hasNeighborSignal(pos));
    }
}
