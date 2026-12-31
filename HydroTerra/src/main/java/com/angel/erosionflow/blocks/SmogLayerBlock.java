package com.angel.erosionflow.blocks;

import com.angel.erosionflow.atmos.AtmosGas;
import com.angel.erosionflow.atmos.AtmosphereSim;
import com.angel.erosionflow.atmos.AtmosphereStorage;
import com.angel.erosionflow.config.EFConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * Capa de smog al estilo nieve (LAYERS 1-8): a más concentración de gas,
 * más capas.
 *
 * <p>Sin colisión de entidad (se atraviesa), sin drops, sin oclusión: es
 * aire visible. Diferencias clave con la nieve: flota (el humo no cae) y
 * se MUEVE solo — mecanismo de AdPother ({@code GasEntity}): cada bloque
 * lleva un tick programado aleatorio (20-120) que lo hace subir 1 bloque
 * si tiene aire encima; así el humo sube al cielo sin columnas rígidas.</p>
 */
public class SmogLayerBlock extends SnowLayerBlock {
    private final AtmosGas gas;

    /** Propiedades canónicas (las usa el registro y los tests). */
    public static BlockBehaviour.Properties props(MapColor color) {
        // Rompible a mano (romper GASTA la polución del chunk, como el
        // spend de AdPother). Sin colisión de entidad ni asfixia.
        return BlockBehaviour.Properties.of().mapColor(color).replaceable()
                .noCollission().strength(0.2F).sound(SoundType.SNOW).noOcclusion()
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos) -> false);
    }

    public SmogLayerBlock(BlockBehaviour.Properties props, AtmosGas gas) {
        super(props);
        this.gas = gas;
    }

    public AtmosGas gas() {
        return gas;
    }

    /** El humo flota: no exige suelo sólido (la nieve sí). */
    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return true;
    }

    /** Retardo del tick propio: aleatorio 20-120 (espejo de AdPother). */
    private static int moveDelay(RandomSource random) {
        return 20 + random.nextInt(100);
    }

    @Override
    public void onPlace(BlockState state, net.minecraft.world.level.Level level, BlockPos pos,
                        BlockState oldState, boolean moved) {
        if (level instanceof ServerLevel sl && !state.is(oldState.getBlock())) {
            sl.scheduleTick(pos, this, moveDelay(sl.random));
        }
        super.onPlace(state, level, pos, oldState, moved);
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        // Fallback para bloques heredados sin tick programado guardado.
        return true;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        handleTick(state, level, pos, random);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        handleTick(state, level, pos, random);
        if (level.getBlockState(pos).getBlock() == this) {
            level.scheduleTick(pos, this, moveDelay(random));
        }
    }

    /** Decisión del tick: en aire limpio se derrite; si no, sube 1 bloque. */
    private void handleTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!EFConfig.ENABLE_ATMOSPHERE.get()) {
            melt(state, level, pos);
            return;
        }
        AtmosphereStorage existing = AtmosphereStorage.existing(level);
        int tier = 0;
        if (existing != null) {
            int[] v = existing.copyOf(new ChunkPos(pos));
            tier = AtmosphereSim.chunkTier(v[0], v[1], v[2], v[3]);
        }
        if (tier == 0) {
            melt(state, level, pos);
            return;
        }
        maybeCorrode(level, pos, random);
        tryRise(state, level, pos);
    }

    /** El sulfuro es ácido: corroe un vecino aleatorio de vez en cuando. */
    private void maybeCorrode(ServerLevel level, BlockPos pos, RandomSource random) {
        if (gas == AtmosGas.SO2 && random.nextInt(4) == 0) {
            com.angel.erosionflow.corrode.CorrosionHelper.tryCorrodeAround(level, pos, random);
        }
    }

    private void melt(BlockState state, ServerLevel level, BlockPos pos) {
        int layers = state.getValue(LAYERS);
        if (layers <= 1) level.removeBlock(pos, false);
        else level.setBlock(pos, state.setValue(LAYERS, layers - 1), 3);
    }

    /** Sube el bloque entero (capas incluidas) si tiene aire encima. */
    private void tryRise(BlockState state, ServerLevel level, BlockPos pos) {
        // Solo sube LLENA: la boca acumula hasta 8 antes de soltar (antes
        // se iba con 3-4 y el 8 no se veía nunca al aire libre).
        if (state.getValue(LAYERS) < SnowLayerBlock.MAX_HEIGHT) return;
        int ceiling = Math.min(level.getMaxBuildHeight(), EFConfig.RISE_MAX_Y.get());
        BlockPos above = pos.above();
        if (above.getY() >= ceiling) {
            level.removeBlock(pos, false); // llegó al cielo: se disipa
            return;
        }
        BlockState target = level.getBlockState(above);
        boolean free = (target.isAir() || target.canBeReplaced())
                && level.getFluidState(above).isEmpty();
        if (free) {
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(above, state, 3);
        }
        // Si arriba hay otro gas, espera al próximo tick (la pluma se estira sola).
    }

    /**
     * Intangible SOLO para entidades (es humo): el contexto de entidad no
     * choca; el raycast de apuntar/romper/reemplazar usa
     * {@code CollisionContext.empty()} y sí lo ve — por eso el barril ya
     * reemplaza al humo en vez de irse encima y Jade lo inspecciona.
     */
    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (ctx instanceof net.minecraft.world.phys.shapes.EntityCollisionContext) {
            return Shapes.empty();
        }
        return super.getCollisionShape(state, level, pos, ctx);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of();
    }
}
