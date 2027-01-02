package com.angel.erosionflow.blocks;

import com.angel.erosionflow.temperatura.AireForzado;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Fuelle manual (H3-F3): al usarlo inyecta aire forzado durante unos segundos
 * en el propio bloque; las fuentes adyacentes (carbón, coque, crisol) suben
 * a su máximo con aire forzado. No usa energía animal.
 *
 * H3-F12b: orientación horizontal (la boquilla mira hacia {@code facing}) y
 * animación visual de compresión mientras hay aire forzado. Sin entidad de
 * bloque ni NBT: en reposo no tickea; solo se programa un tick mientras la
 * propiedad {@code activo} está encendida (y se limpia al terminar).
 */
public class BellowsBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ACTIVO = BooleanProperty.create("activo");
    public static final BooleanProperty COMPRESION = BooleanProperty.create("compresion");
    /** Ticks entre fotogramas de la bomba mientras hay aire forzado. */
    private static final int TICKS_FOTOGRAMA = 4;

    public BellowsBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(ACTIVO, false)
                .setValue(COMPRESION, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVO, COMPRESION);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        // La boquilla apunta hacia donde mira el jugador (hacia el horno al colocarlo a su lado).
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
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

    /**
     * Arranque visual del fuelle cuando {@link AireForzado#activar} lo enciende
     * (clic manual, manivela o banco de pruebas). Solo cambia propiedades del
     * blockstate; no altera duración, aire forzado ni balance.
     */
    public void iniciarSoplido(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() != this) return;
        if (!state.getValue(ACTIVO)) {
            level.setBlock(pos, state.setValue(ACTIVO, true).setValue(COMPRESION, true),
                    Block.UPDATE_CLIENTS);
            level.scheduleTick(pos, this, TICKS_FOTOGRAMA);
        } else if (!state.getValue(COMPRESION)) {
            level.setBlock(pos, state.setValue(COMPRESION, true), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void tick(BlockState ignored, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() != this) return;
        if (AireForzado.activo(level, pos, level.getGameTime())) {
            boolean comprimido = !state.getValue(COMPRESION);
            level.setBlock(pos, state.setValue(ACTIVO, true).setValue(COMPRESION, comprimido),
                    Block.UPDATE_CLIENTS);
            level.scheduleTick(pos, this, TICKS_FOTOGRAMA);
        } else if (state.getValue(ACTIVO) || state.getValue(COMPRESION)) {
            // Fin del soplo: vuelve a la pose de reposo y deja de programar ticks.
            level.setBlock(pos, state.setValue(ACTIVO, false).setValue(COMPRESION, false),
                    Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                 Player player, InteractionHand hand, BlockHitResult hit) {
        if (level instanceof ServerLevel sl) {
            int dur = AireForzado.duracionTicks();
            AireForzado.activar(sl, pos, dur);
            sl.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.55F, 1.35F);
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
                    pos.getX() + 0.5, pos.getY() + 0.55, pos.getZ() + 0.5,
                    4, 0.18, 0.1, 0.18, 0.015);
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable("message.erosionflow.fuelle", dur / 20), true);
            }
            return InteractionResult.CONSUME;
        }
        return InteractionResult.SUCCESS;
    }
}
