package com.angel.erosionflow.blocks;

import com.angel.erosionflow.multiblock.MoltenMetalBlockEntity;
import com.angel.erosionflow.registry.EFBlockEntities;
import com.angel.erosionflow.temperatura.FundicionMetal;
import com.angel.erosionflow.temperatura.FundidosActivos;
import com.angel.erosionflow.temperatura.MetalPepitas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * H3-F15: bloque de celda activa de metal fundido. Conserva el blockstate
 * legado {@code level} para que los mundos guardados sigan cargando, pero
 * los datos reales viven en {@link MoltenMetalBlockEntity}: cuenta entera
 * 0..81 pepitas, material y temperatura. El fluido Forge ya no se propaga
 * solo; el movimiento finito lo hace {@link FundidosActivos}.
 */
public class MoltenMetalBlock extends LiquidBlock implements EntityBlock {
    private final String materialId;

    public MoltenMetalBlock(String materialId, Supplier<? extends FlowingFluid> fluid) {
        super(fluid, BlockBehaviour.Properties.of().mapColor(MapColor.FIRE).replaceable()
                .noCollission().strength(100.0F).noLootTable().noOcclusion()
                .pushReaction(PushReaction.DESTROY).sound(SoundType.EMPTY)
                .lightLevel(st -> 11));
        this.materialId = materialId;
    }

    public String materialId() {
        return materialId;
    }

    /** El modelo base no se dibuja: los voxels 3×3×9 los pinta RenderMetalFundido. */
    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
                                        CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MoltenMetalBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                   BlockEntityType<T> type) {
        // Sin ticker por bloque: solo se visitan las celdas activas de FundidosActivos.
        return null;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        // No se llama a super.onPlace: evita programar ticks del fluido vanilla.
        if (level instanceof ServerLevel sl) {
            FundidosActivos.registrar(sl, pos, materialId);
            FundidosActivos.despertarVecinos(sl, pos);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel sl) {
            // Devuelve exactamente la masa contabilizada de esta celda (0 si el
            // motor la vació/solidificó internamente: nunca duplica ni pierde).
            int pepitas = FundidosActivos.retirar(sl, pos);
            if (pepitas > 0) {
                if (pepitas < MetalPepitas.PEPITAS_LINGOTE) {
                    FundicionMetal.soltarPepitas(sl, pos, materialId, pepitas);
                } else {
                    FundicionMetal.soltarPiezas(sl, pos, materialId, pepitas);
                }
            }
            // Limpia el BlockEntity de la celda (sin datos activos en aire/frío).
            sl.removeBlockEntity(pos);
            FundidosActivos.despertarVecinos(sl, pos);
        }
        // Sin super.onRemove: el bloque no usa el ciclo del fluido vanilla.
    }

    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (level instanceof ServerLevel sl) FundidosActivos.despertar(sl, pos);
        return state;
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, net.minecraft.world.level.block.Block block,
                                BlockPos fromPos, boolean isMoving) {
        if (level instanceof ServerLevel sl) {
            FundidosActivos.despertar(sl, pos);
            FundidosActivos.despertar(sl, fromPos);
        }
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        // Vacío: evita que LiquidBlockRenderer dibuje un cubo de fluido encima
        // de los voxels 3×3×9. El fluido Forge sigue registrado para tanques,
        // crisol, cucharón y recetas; el mundo usa el motor finito de celdas.
        return net.minecraft.world.level.material.Fluids.EMPTY.defaultFluidState();
    }
}
