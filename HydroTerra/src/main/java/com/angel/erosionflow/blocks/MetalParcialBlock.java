package com.angel.erosionflow.blocks;

import com.angel.erosionflow.temperatura.FundicionMetal;
import com.angel.erosionflow.temperatura.MapaCalor;
import com.angel.erosionflow.temperatura.MetalPepitas;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * H3-F17 + adenda: bloque parcial recuperable de metal solidificado.
 * 1–8 pepitas = salpicadura/pedazos (textura de costra, al romper suelta
 * 1 pepita por pepita); 9–80 pepitas = plancha (al romper conserva la masa
 * como lingotes y pepitas). La altura visual/física es pepitas / 81. No usa
 * BlockEntity ni NBT: la cuenta vive en la propiedad {@code pepitas} del
 * blockstate. Hereda la temperatura de H3-F12 en MapaCalor y los pedazos
 * salen calientes y marcados con costra.
 */
public class MetalParcialBlock extends Block {
    public static final IntegerProperty PEPITAS = IntegerProperty.create("pepitas", 1, 80);

    private final String materialId;

    public MetalParcialBlock(String materialId, Properties props) {
        super(props.noLootTable());
        this.materialId = materialId;
        registerDefaultState(stateDefinition.any().setValue(PEPITAS, 1));
    }

    public String materialId() {
        return materialId;
    }

    public boolean esSalpicadura(BlockState state) {
        return state.hasProperty(PEPITAS) && state.getValue(PEPITAS) < MetalPepitas.PEPITAS_LINGOTE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PEPITAS);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int p = state.hasProperty(PEPITAS) ? state.getValue(PEPITAS) : 1;
        float h = MetalPepitas.alturaParcial(p) * 16.0f;
        return Shapes.box(0.0, 0.0, 0.0, 1.0, Math.max(1.0 / 32.0, h / 16.0), 1.0);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        // La masa se suelta en onRemove para conservar también la temperatura;
        // nunca se usa una tabla de loot por defecto (evita duplicar).
        return List.of();
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level instanceof ServerLevel sl) {
            int p = state.hasProperty(PEPITAS) ? state.getValue(PEPITAS) : 0;
            if (p > 0) {
                long ahora = sl.getGameTime();
                double temp = ModeloTemperatura.AMBIENTE_C;
                try {
                    temp = MapaCalor.get(sl).getTemperatura(pos, ahora,
                            com.angel.erosionflow.config.EFConfig.velocidadTermica());
                } catch (RuntimeException | LinkageError ignorado) {
                    // sin config en pruebas aisladas
                }
                for (ItemStack stack : FundicionMetal.crearPiezasCostra(
                        materialId, p, temp, ahora)) {
                    if (!stack.isEmpty()) popResource(sl, pos, stack);
                }
                try {
                    MapaCalor.get(sl).eliminar(pos);
                } catch (RuntimeException | LinkageError ignorado) {
                    // sin mapa de calor
                }
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }
}
