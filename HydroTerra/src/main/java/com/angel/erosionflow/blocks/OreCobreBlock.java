package com.angel.erosionflow.blocks;

import com.angel.erosionflow.cobre.MineralesCobre;
import com.angel.erosionflow.cobre.Rocas;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import com.angel.erosionflow.cobre.Grado;

/**
 * Mena de cobre con grado visible (H18-F4): {@code erosionflow:malachite_ore}
 * (malaquita en caliza) y {@code erosionflow:native_copper_ore} (cobre nativo
 * en basalto). Conserva la API histórica ({@link #GRADO}, {@link #tipo()})
 * sobre la base genérica {@link OreMineralBlock} de H1-F6.
 */
public class OreCobreBlock extends OreMineralBlock {
    public static final EnumProperty<Grado> GRADO = OreMineralBlock.GRADO;
    private final MineralesCobre.Tipo tipo;

    public OreCobreBlock(Properties props, MineralesCobre.Tipo tipo) {
        super(props, tipo == MineralesCobre.Tipo.MALAQUITA
                ? Rocas.Mineral.MALAQUITA : Rocas.Mineral.COBRE_NATIVO);
        this.tipo = tipo;
    }

    public MineralesCobre.Tipo tipo() {
        return tipo;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(GRADO);
    }
}
