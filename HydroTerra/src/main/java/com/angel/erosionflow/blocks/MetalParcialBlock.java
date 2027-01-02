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
                // H3-F17 mejora ronda 1: el derrame solidificado suelta piezas
                // sin efTempC flotante para que se apilen por metal; la masa y
                // la marca Costra se conservan exactas. La temperatura del
                // bloque en MapaCalor se elimina al romper.
                // H3-F20: cada pieza hereda la oxidación/déficit del bloque parcial.
                var oxMundo = com.angel.erosionflow.oxidacion.OxidacionMundo.get(sl);
                var datoOx = oxMundo.datoCopia(pos);
                if (datoOx != null) oxMundo.eliminar(pos);
                boolean sinOxidacion = datoOx == null
                        || (datoOx.oxidacion <= 0.0 && datoOx.perdidaMb <= 0);
                for (ItemStack stack : sinOxidacion
                        ? FundicionMetal.crearPiezasDerrameSolidificado(materialId, p, ahora)
                        : FundicionMetal.crearPiezasConOxidacion(
                                materialId, p, ModeloTemperatura.AMBIENTE_C, ahora,
                                datoOx.oxidacion, datoOx.perdidaMb, datoOx.perdidaBaseMb)) {
                    if (!stack.isEmpty()) {
                        stack.getOrCreateTag().putBoolean("Costra", true);
                        popResource(sl, pos, stack);
                    }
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
