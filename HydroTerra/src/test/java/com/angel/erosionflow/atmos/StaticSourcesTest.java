package com.angel.erosionflow.atmos;

import com.angel.erosionflow.BootstrapTest;
import net.minecraft.world.level.block.Blocks;
import org.junit.Test;

import static org.junit.Assert.*;

public class StaticSourcesTest extends BootstrapTest {

    @Test
    public void emissionFor_magma_so2() {
        int[] e = StaticSources.emissionFor(Blocks.MAGMA_BLOCK.defaultBlockState());
        assertEquals(2, e[AtmosGas.SO2.index]);
        assertEquals(0, e[AtmosGas.CO2.index]);
    }

    @Test
    public void emissionFor_fuegoDeAlmas_so2() {
        int[] e = StaticSources.emissionFor(Blocks.SOUL_FIRE.defaultBlockState());
        assertEquals(3, e[AtmosGas.SO2.index]);
        assertEquals(0, e[AtmosGas.CO2.index]);
    }

    @Test
    public void emissionFor_fuego_co2() {
        int[] e = StaticSources.emissionFor(Blocks.FIRE.defaultBlockState());
        assertEquals(3, e[AtmosGas.CO2.index]);
        assertEquals(0, e[AtmosGas.SO2.index]);
    }

    @Test
    public void emissionFor_piedra_nada() {
        assertArrayEquals(new int[AtmosGas.values().length],
                StaticSources.emissionFor(Blocks.STONE.defaultBlockState()));
    }

    @Test
    public void emissionFor_composteraLlena_n2o() {
        int[] e = StaticSources.emissionFor(Blocks.COMPOSTER.defaultBlockState()
                .setValue(net.minecraft.world.level.block.ComposterBlock.LEVEL, 3));
        assertEquals(2, e[AtmosGas.N2O.index]);
        assertEquals(0, e[AtmosGas.CO2.index]);
    }

    @Test
    public void emissionFor_composteraVacia_nada() {
        assertArrayEquals(new int[AtmosGas.values().length],
                StaticSources.emissionFor(Blocks.COMPOSTER.defaultBlockState()));
    }
}
