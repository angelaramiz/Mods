package com.angel.erosionflow.atmos;

import org.junit.Test;

import static org.junit.Assert.*;

public class AtmosphereSimTest {

    @Test
    public void tierOf_umbrales() {
        assertEquals(0, AtmosphereSim.tierOf(0));
        assertEquals(0, AtmosphereSim.tierOf(399));
        assertEquals(1, AtmosphereSim.tierOf(400));
        assertEquals(1, AtmosphereSim.tierOf(1799));
        assertEquals(2, AtmosphereSim.tierOf(1800));
        assertEquals(3, AtmosphereSim.tierOf(4500));
        assertEquals(4, AtmosphereSim.tierOf(8000));
        assertEquals(4, AtmosphereSim.tierOf(10000));
        assertEquals(0, AtmosphereSim.tierOf(-5));
    }

    @Test
    public void chunkTier_usaElGasDominante() {
        assertEquals(0, AtmosphereSim.chunkTier(new int[AtmosGas.values().length]));
        int[] v1 = new int[AtmosGas.values().length];
        v1[AtmosGas.CO2.index] = 500;
        assertEquals(1, AtmosphereSim.chunkTier(v1));
        int[] v4 = new int[AtmosGas.values().length];
        v4[AtmosGas.CO2.index] = 500;
        v4[AtmosGas.SO2.index] = 9000;
        assertEquals(4, AtmosphereSim.chunkTier(v4));
        int[] v2 = new int[AtmosGas.values().length];
        v2[AtmosGas.CH4.index] = 2000;
        assertEquals(2, AtmosphereSim.chunkTier(v2));
        int[] v3 = new int[AtmosGas.values().length];
        v3[AtmosGas.STEAM.index] = 5000;
        assertEquals(3, AtmosphereSim.chunkTier(v3));
        // array corto (paquete viejo): los faltantes cuentan como 0.
        assertEquals(1, AtmosphereSim.chunkTier(new int[]{500}));
    }

    @Test
    public void addCapped_respetaTopeYSuelo() {
        assertEquals(100, AtmosphereSim.addCapped(60, 40));
        assertEquals(AtmosphereSim.CAP, AtmosphereSim.addCapped(9900, 500));
        assertEquals(0, AtmosphereSim.addCapped(10, -50));
    }

    @Test
    public void outflow_soloFluyeHaciaAbajo() {
        assertEquals(0, AtmosphereSim.outflow(100, 100));
        assertEquals(0, AtmosphereSim.outflow(50, 100));
        assertTrue(AtmosphereSim.outflow(1000, 0) > 0);
        // Gradiente pequeño mueve al menos 1 (no se estanca).
        assertEquals(1, AtmosphereSim.outflow(101, 100));
    }

    @Test
    public void decay_so2ResisteMasQueCo2() {
        int co2 = AtmosphereSim.decay(1000, AtmosphereSim.DECAY_CO2, false);
        int so2 = AtmosphereSim.decay(1000, AtmosphereSim.DECAY_SO2, false);
        assertTrue(co2 < so2);
        assertEquals(0, AtmosphereSim.decay(0, AtmosphereSim.DECAY_CO2, false));
    }

    @Test
    public void decay_lluviaLavaMas() {
        int seco = AtmosphereSim.decay(1000, AtmosphereSim.DECAY_CO2, false);
        int lluvia = AtmosphereSim.decay(1000, AtmosphereSim.DECAY_CO2, true);
        assertTrue(lluvia < seco);
    }

    @Test
    public void fogFactor_discretoPorTier() {
        assertEquals(0f, AtmosphereSim.fogFactor(0), 0f);
        assertEquals(0.25f, AtmosphereSim.fogFactor(1), 0f);
        assertEquals(1.0f, AtmosphereSim.fogFactor(4), 0f);
    }

    @Test
    public void dominant_desempataHaciaElIndiceMenor() {
        assertEquals(AtmosGas.CO2, AtmosphereSim.dominant(new int[AtmosGas.values().length]));
        int[] v = new int[AtmosGas.values().length];
        v[AtmosGas.CO2.index] = 100;
        v[AtmosGas.SO2.index] = 900;
        assertEquals(AtmosGas.SO2, AtmosphereSim.dominant(v));
        int[] v2 = new int[AtmosGas.values().length];
        v2[AtmosGas.CO2.index] = 100;
        v2[AtmosGas.CH4.index] = 900;
        assertEquals(AtmosGas.CH4, AtmosphereSim.dominant(v2));
        int[] v3 = new int[AtmosGas.values().length];
        v3[AtmosGas.CO2.index] = 100;
        v3[AtmosGas.STEAM.index] = 900;
        assertEquals(AtmosGas.STEAM, AtmosphereSim.dominant(v3));
        // Empate exacto: gana el de índice menor (CO2 sobre todos).
        int[] tie = new int[AtmosGas.values().length];
        tie[AtmosGas.CH4.index] = 5;
        tie[AtmosGas.SO2.index] = 5;
        assertEquals(AtmosGas.CH4, AtmosphereSim.dominant(tie));
    }

    @Test
    public void decayRate_vaporDecaeMasRapidoQueTodo() {
        for (AtmosGas gas : AtmosGas.values()) {
            if (gas != AtmosGas.STEAM) {
                assertTrue(AtmosphereSim.DECAY_STEAM > AtmosphereSim.decayRateFor(gas));
            }
        }
        // SF6 es el gas más estable de todos.
        for (AtmosGas gas : AtmosGas.values()) {
            if (gas != AtmosGas.SF6) {
                assertTrue(AtmosphereSim.DECAY_SF6 < AtmosphereSim.decayRateFor(gas));
            }
        }
    }

    @Test
    public void blendChannel_factorCero_devuelveBase() {
        assertEquals(0.5f, AtmosphereSim.blendChannel(0.5f, 0x3A3A3A, 16, 0f), 1e-6f);
    }

    @Test
    public void blendChannel_factorUno_devuelveObjetivo() {
        float r = ((0xC8B22E >> 16) & 0xFF) / 255f;
        assertEquals(r, AtmosphereSim.blendChannel(0.9f, 0xC8B22E, 16, 1f), 1e-6f);
    }

    @Test
    public void layersForTier_mapeaTierACapas() {
        assertEquals(0, AtmosphereSim.layersForTier(0));
        assertEquals(2, AtmosphereSim.layersForTier(1));
        assertEquals(4, AtmosphereSim.layersForTier(2));
        assertEquals(6, AtmosphereSim.layersForTier(3));
        assertEquals(8, AtmosphereSim.layersForTier(4));
        assertEquals(0, AtmosphereSim.layersForTier(99));
    }
}
