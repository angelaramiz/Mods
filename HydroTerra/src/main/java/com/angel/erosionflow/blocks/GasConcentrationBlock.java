package com.angel.erosionflow.blocks;

import com.angel.erosionflow.atmos.AtmosGas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * Bloque de concentración de gas (cubo completo, LEVEL 1-4).
 *
 * <p>Ciclo: 8 capas con presión → concentración 1 (lo hace el ticker).
 * Dos concentraciones del mismo gas y nivel adyacentes se fusionan a
 * nivel+1: al detectar al vecino se programa un tick (20) y la fusión se
 * resuelve ahí, de una en una, sin cascadas instantáneas.</p>
 */
public class GasConcentrationBlock extends Block {
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 1, ConcentrationRule.MAX_LEVEL);

    private final AtmosGas gas;

    /** Propiedades canónicas (las usa el registro y los tests). */
    public static BlockBehaviour.Properties props(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(0.5F).sound(SoundType.SNOW)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos) -> false);
    }

    public GasConcentrationBlock(BlockBehaviour.Properties props, AtmosGas gas) {
        super(props);
        this.gas = gas;
        registerDefaultState(defaultBlockState().setValue(LEVEL, 1));
    }

    public AtmosGas gas() {
        return gas;
    }

    /**
     * Intangible SOLO para entidades (contexto de entidad no choca); el
     * raycast de apuntar/romper sí lo ve. La concentración sí se puede
     * picar a mano (gasta la polución acumulada, ver {@code CommonEvents}).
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
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL);
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor,
                                 LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (!level.isClientSide() && neighbor.getBlock() instanceof GasConcentrationBlock other
                && ConcentrationRule.shouldMerge(gas, state.getValue(LEVEL), other.gas, neighbor.getValue(LEVEL))) {
            level.scheduleTick(pos, this, 20);
        }
        return state;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int myLevel = state.getValue(LEVEL);
        for (Direction dir : Direction.values()) {
            BlockPos npos = pos.relative(dir);
            BlockState n = level.getBlockState(npos);
            if (n.getBlock() instanceof GasConcentrationBlock other
                    && ConcentrationRule.shouldMerge(gas, myLevel, other.gas, n.getValue(LEVEL))) {
                level.setBlock(pos, state.setValue(LEVEL, ConcentrationRule.mergedLevel(myLevel)), 3);
                level.removeBlock(npos, false);
                return;
            }
        }
    }

    /** Las concentraciones de sulfuro corroeve sin energía externa. */
    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return gas == AtmosGas.SO2;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // Más nivel = más ácido concentrado = corrosión más frecuente.
        if (random.nextInt((5 - state.getValue(LEVEL)) * 2) == 0) {
            com.angel.erosionflow.corrode.CorrosionHelper.tryCorrodeAround(level, pos, random);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of();
    }
}
