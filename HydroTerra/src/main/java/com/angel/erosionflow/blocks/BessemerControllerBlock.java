package com.angel.erosionflow.blocks;

import com.angel.erosionflow.bessemer.BessemerEstructura;
import com.angel.erosionflow.bessemer.BessemerLogica;
import com.angel.erosionflow.bessemer.ControladorBessemer;
import com.angel.erosionflow.edad.Era;
import com.angel.erosionflow.edad.ErasJugador;
import com.angel.erosionflow.items.CucharonColada;
import com.angel.erosionflow.multiblock.BessemerControllerBlockEntity;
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
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Controlador del convertidor Bessemer fijo (H12-F2). Propiedades:
 * {@code facing} (fachada), {@code valido}, {@code llama} (0 sin llama,
 * 1 soplado, 2 listo/baja, 3 exceso) y {@code grietas} (0..2, desgaste del
 * revestimiento de sílice).
 */
public class BessemerControllerBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty VALIDO =
            net.minecraft.world.level.block.state.properties.BooleanProperty.create("valido");
    public static final IntegerProperty LLAMA = IntegerProperty.create("llama", 0, 3);
    public static final IntegerProperty GRIETAS = IntegerProperty.create("grietas", 0, 2);

    public BessemerControllerBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(VALIDO, false)
                .setValue(LLAMA, 0)
                .setValue(GRIETAS, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, VALIDO, LLAMA, GRIETAS);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BessemerControllerBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                   BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return (lvl, pos, st, be) -> {
            if (be instanceof BessemerControllerBlockEntity c && lvl instanceof ServerLevel sl) {
                c.tick(sl, pos, st, sl.getGameTime());
            }
        };
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        super.onPlace(state, level, pos, oldState, moving);
        if (level instanceof ServerLevel sl) {
            ControladorBessemer.registrar(sl, pos);
            ControladorBessemer.solicitar(sl, pos);
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel sl)) return InteractionResult.PASS;
        if (!(sl.getBlockEntity(pos) instanceof BessemerControllerBlockEntity be)) return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        if (sp != null && !BessemerLogica.eraPermite(ErasJugador.eraDe(sp), sp.isCreative())) {
            sp.displayClientMessage(Component.translatable("mensaje.erosionflow.era_requerida",
                    Component.translatable(Era.ACERO.translationKey())), false);
            return InteractionResult.CONSUME;
        }
        // Revestir con ladrillo de sílice (nivel 2, bloque existente de H3)
        if (stack.is(EFBlocks.SILICA_BRICKS.get().asItem())) {
            be.revestir(sp, stack, sl);
            return InteractionResult.CONSUME;
        }
        // Cargar arrabio con cucharón por la boca superior
        if (stack.getItem() instanceof CucharonColada && CucharonColada.lleno(stack)) {
            be.recibirCucharón(stack, player, sl);
            return InteractionResult.CONSUME;
        }
        // Detener manualmente el soplado
        if (be.soplando()) {
            be.detenerManualmente(sl);
            if (sp != null) sp.displayClientMessage(
                    Component.translatable("mensaje.erosionflow.bessemer_soplado_detenido"), false);
            return InteractionResult.CONSUME;
        }
        // Sin objeto: validar y mostrar estado
        ControladorBessemer.validarAhora(sl, pos, sp);
        if (sp != null) sp.displayClientMessage(estadoComponent(be), false);
        return InteractionResult.CONSUME;
    }

    private static Component estadoComponent(BessemerControllerBlockEntity be) {
        if (be.soplando()) {
            return Component.translatable("mensaje.erosionflow.bessemer_estado_soplando",
                    Math.round(be.temperaturaC()), be.ticksSoplado(),
                    Math.round(be.cargaMb()));
        }
        if (be.aceroPendienteMb() > 0) {
            return Component.translatable("mensaje.erosionflow.bessemer_estado_listo",
                    Math.round(be.aceroPendienteMb()),
                    Component.translatable(com.angel.erosionflow.cobre.EstadoAcero.claveTraduccion(be.estadoAcero())));
        }
        return Component.translatable("mensaje.erosionflow.bessemer_estado",
                Math.round(be.cargaMb()), Math.round(be.temperaturaC()),
                be.usadosRevestimiento(), be.vidaMaxima());
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level instanceof ServerLevel sl
                && sl.getBlockEntity(pos) instanceof BessemerControllerBlockEntity be) {
            be.soltarContenido(sl, pos);
        }
        super.playerWillDestroy(level, pos, state, player);
    }
}
