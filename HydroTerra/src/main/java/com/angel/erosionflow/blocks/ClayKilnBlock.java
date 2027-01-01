package com.angel.erosionflow.blocks;

import com.angel.erosionflow.cobre.HornoArcillaLogica;
import com.angel.erosionflow.multiblock.ClayKilnBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Horno de arcilla (H18-F1-C2). Horno cerrado que conserva el calor; con
 * carbón vegetal y fuelle manual (aire forzado) alcanza ~1,085 °C. Solo se
 * tickea mientras está encendido (propiedad {@code encendido}); apagado no
 * guarda datos activos ni tickea. Toda la operación es manual: no expone
 * capability de inventario a tolvas.
 */
public class ClayKilnBlock extends BaseEntityBlock {
    public static final BooleanProperty ENCENDIDO = BooleanProperty.create("encendido");
    public static final IntegerProperty AGRIETADO = IntegerProperty.create("agrietado", 0, 2);

    public ClayKilnBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any()
                .setValue(ENCENDIDO, false)
                .setValue(AGRIETADO, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ENCENDIDO, AGRIETADO);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ClayKilnBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                   BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        // Apagado = sin ticker: los hornos apagados no hacen tick innecesario.
        if (!ClayKilnBlockEntity.debeTickear(state.getValue(ENCENDIDO))) return null;
        return (lvl, pos, st, be) -> {
            if (be instanceof ClayKilnBlockEntity k && lvl instanceof ServerLevel sl) {
                k.tick(sl, pos, st, sl.getGameTime());
            }
        };
    }

    private static void decir(Player player, net.minecraft.network.chat.Component msg) {
        player.displayClientMessage(msg, true);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel sl)) return InteractionResult.PASS;
        if (!(sl.getBlockEntity(pos) instanceof ClayKilnBlockEntity be)) return InteractionResult.PASS;
        long ahora = sl.getGameTime();
        ItemStack stack = player.getItemInHand(hand);
        String id = com.angel.erosionflow.temperatura.Termica.idItem(stack);

        // 1) Revestir de nuevo con arcilla.
        if (!stack.isEmpty() && stack.is(Items.CLAY_BALL)) {
            if (be.desgaste() <= 0) {
                decir(player, net.minecraft.network.chat.Component.translatable(
                        "mensaje.erosionflow.horno_revestimiento_intacto"));
                return InteractionResult.CONSUME;
            }
            be.repararRevestimiento(1);
            if (!player.isCreative()) stack.shrink(1);
            be.actualizarEstadoBloque(sl, pos);
            be.sync(sl);
            decir(player, net.minecraft.network.chat.Component.translatable(
                    "mensaje.erosionflow.horno_revestido", be.desgaste()));
            return InteractionResult.CONSUME;
        }

        // 2) Cargar mineral de cobre (cobre nativo o malaquita, con su grado).
        if (!stack.isEmpty() && com.angel.erosionflow.cobre.MineralesCobre.esMineralDeCobre(id)) {
            var msg = be.cargarMineral(id, stack, player.isCreative());
            decir(player, msg);
            return InteractionResult.CONSUME;
        }

        // 3) Combustible con clic. Si hay malaquita cargada, el mismo clic con
        // carbón vegetal carga además 1 carbono reductor (consume 2 carbones en supervivencia).
        if (!stack.isEmpty()
                && com.angel.erosionflow.temperatura.FuentesCalor.tipoDeCombustible(id) != null) {
            var msg = be.cargarCombustible(id, stack, sl, pos, ahora, player.isCreative());
            decir(player, msg);
            return InteractionResult.CONSUME;
        }

        // 4) Mano vacía: estado del horno + desbloqueo de la Edad del Cobre.
        if (stack.isEmpty()) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) be.registrarCobreParaJugador(sp);
            double t = be.temperaturaActual(sl, ahora);
            decir(player, net.minecraft.network.chat.Component.translatable(
                    "mensaje.erosionflow.horno_estado",
                    com.angel.erosionflow.temperatura.ModeloTemperatura.formatearCelsius(t),
                    com.angel.erosionflow.temperatura.ModeloTemperatura.formatearCelsius(
                            HornoArcillaLogica.maxTemperatura(com.angel.erosionflow.edad.Era.COBRE)),
                    be.combustibleRestante(),
                    be.cantidadEntrada(),
                    be.reductor(),
                    be.fundidoMb()));
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!level.isClientSide && state.getBlock() != newState.getBlock()
                && level instanceof ServerLevel sl) {
            com.angel.erosionflow.temperatura.MapaCalor.get(sl).eliminar(pos);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level instanceof ServerLevel sl
                && sl.getBlockEntity(pos) instanceof ClayKilnBlockEntity be) {
            be.soltarContenido(sl, pos);
        }
        super.playerWillDestroy(level, pos, state, player);
    }
}
