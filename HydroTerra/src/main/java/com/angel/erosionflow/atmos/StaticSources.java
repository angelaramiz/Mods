package com.angel.erosionflow.atmos;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Fuentes estáticas de gas (sin block entity): magma, fuegos y compostera.
 * Pura y testeable; el muestreo con mundo vive en {@code AtmosphereTicker}.
 *
 * <p>Física: la quema abierta emite CO2; el fuego de almas y el magma
 * sueltan SO2 (el azufre es lo que corroe la piedra al gotear); la materia
 * orgánica en descomposición (compostera con nivel) suelta N2O, el gas de
 * los fertilizantes.</p>
 */
public final class StaticSources {
    private StaticSources() {}

    /**
     * Emisión por muestreo (~1/s) al encontrar este bloque:
     * indexada por {@link AtmosGas#index}. La quema de árboles se cubre
     * sola (las hojas ardiendo son bloques de fuego).
     */
    public static int[] emissionFor(BlockState state) {
        int[] out = new int[AtmosGas.values().length];
        if (state.is(Blocks.MAGMA_BLOCK)) out[AtmosGas.SO2.index] = 2;
        else if (state.is(Blocks.SOUL_FIRE)) out[AtmosGas.SO2.index] = 3;
        else if (state.is(Blocks.FIRE)) out[AtmosGas.CO2.index] = 3;
        else if (state.getBlock() instanceof net.minecraft.world.level.block.ComposterBlock
                && state.getValue(net.minecraft.world.level.block.ComposterBlock.LEVEL) > 0) {
            out[AtmosGas.N2O.index] = 2;
        }
        return out;
    }
}
