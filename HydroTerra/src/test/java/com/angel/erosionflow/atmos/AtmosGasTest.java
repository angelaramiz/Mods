package com.angel.erosionflow.atmos;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/**
 * Teoría de los 7 gases reales (AGENTS.md): el SO2 es el ácido (corroe),
 * el resto neutro; los índices son estables para NBT y paquetes, y
 * {@link AtmosGas#byIndex} degrada a CO2 ante índices inválidos en vez de
 * reventar (el disco siempre manda el fallback).
 */
public class AtmosGasTest {

    @Test
    public void losSieteGases_tienenAfinidadSegunSuRol() {
        assertEquals(AtmosGas.Affinity.NEUTRAL, AtmosGas.CO2.affinity);
        assertEquals(AtmosGas.Affinity.NEUTRAL, AtmosGas.CH4.affinity);
        assertEquals(AtmosGas.Affinity.NEUTRAL, AtmosGas.N2O.affinity);
        assertEquals(AtmosGas.Affinity.ACIDIC, AtmosGas.SO2.affinity);
        assertEquals(AtmosGas.Affinity.NEUTRAL, AtmosGas.HFC.affinity);
        assertEquals(AtmosGas.Affinity.NEUTRAL, AtmosGas.SF6.affinity);
        assertEquals(AtmosGas.Affinity.NEUTRAL, AtmosGas.STEAM.affinity);
    }

    @Test
    public void losIndices_sonEstablesParaNBTyPaquetes() {
        // El índice va a disco y al cable: si un gas cambia de índice,
        // los mundos guardados corrompen su aire.
        assertEquals(0, AtmosGas.CO2.index);
        assertEquals(1, AtmosGas.CH4.index);
        assertEquals(2, AtmosGas.N2O.index);
        assertEquals(3, AtmosGas.SO2.index);
        assertEquals(4, AtmosGas.HFC.index);
        assertEquals(5, AtmosGas.SF6.index);
        assertEquals(6, AtmosGas.STEAM.index);
    }

    @Test
    public void byIndex_recuperaCadaGas() {
        for (AtmosGas gas : AtmosGas.values()) {
            assertEquals(gas, AtmosGas.byIndex(gas.index));
        }
    }

    @Test
    public void byIndex_indiceInvalido_degradaACO2SinReventar() {
        assertEquals(AtmosGas.CO2, AtmosGas.byIndex(-1));
        assertEquals(AtmosGas.CO2, AtmosGas.byIndex(AtmosGas.values().length));
        assertEquals(AtmosGas.CO2, AtmosGas.byIndex(Integer.MIN_VALUE));
        assertEquals(AtmosGas.CO2, AtmosGas.byIndex(Integer.MAX_VALUE));
    }

    @Test
    public void gasesDeH6_seAnadenAlFinalSinMoverLosIndices() {
        assertEquals(7, AtmosGas.CO.index);
        assertEquals(8, AtmosGas.DUST.index);
        assertEquals(9, AtmosGas.values().length);
        assertEquals(AtmosGas.Affinity.NEUTRAL, AtmosGas.CO.affinity);
        assertEquals(AtmosGas.Affinity.NEUTRAL, AtmosGas.DUST.affinity);
    }

    @Test
    public void losColores_sonDistintosYDeTinteCorrecto() {
        for (AtmosGas a : AtmosGas.values()) {
            for (AtmosGas b : AtmosGas.values()) {
                if (a != b) assertNotEquals(a.color, b.color);
            }
        }
        // SO2 amarillento (R y G por encima de B); CO2 gris cálido; SF6 púrpura.
        assertTrue("SO2 debe tender a amarillo",
                amarillo(AtmosGas.SO2.color));
        assertTrue("CO2 debe ser neutro-cálido (R>=G>=B)",
                (AtmosGas.CO2.color >> 16 & 0xFF) >= (AtmosGas.CO2.color >> 8 & 0xFF)
                        && (AtmosGas.CO2.color >> 8 & 0xFF) >= (AtmosGas.CO2.color & 0xFF));
        assertTrue("SF6 debe tener B dominante",
                (AtmosGas.SF6.color & 0xFF) > (AtmosGas.SF6.color >> 8 & 0xFF));
    }

    private static boolean amarillo(int rgb) {
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        return r > b && g > b && r > 0x80;
    }
}
