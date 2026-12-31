package com.angel.erosionflow.blocks;

import com.angel.erosionflow.atmos.AtmosGas;
import org.junit.Test;

import static org.junit.Assert.*;

public class ConcentrationRuleTest {

    @Test
    public void shouldMerge_mismoGasMismoNivel_true() {
        assertTrue(ConcentrationRule.shouldMerge(AtmosGas.CO2, 1, AtmosGas.CO2, 1));
        assertTrue(ConcentrationRule.shouldMerge(AtmosGas.SO2, 3, AtmosGas.SO2, 3));
    }

    @Test
    public void shouldMerge_distintoGas_false() {
        assertFalse(ConcentrationRule.shouldMerge(AtmosGas.CO2, 1, AtmosGas.CH4, 1));
    }

    @Test
    public void shouldMerge_distintoNivel_false() {
        assertFalse(ConcentrationRule.shouldMerge(AtmosGas.CO2, 1, AtmosGas.CO2, 2));
    }

    @Test
    public void shouldMerge_tope_noFusiona() {
        assertFalse(ConcentrationRule.shouldMerge(AtmosGas.CO2, 4, AtmosGas.CO2, 4));
    }

    @Test
    public void mergedLevel_subeUnoConTope() {
        assertEquals(2, ConcentrationRule.mergedLevel(1));
        assertEquals(4, ConcentrationRule.mergedLevel(3));
        assertEquals(4, ConcentrationRule.mergedLevel(4));
    }

    @Test
    public void shouldCompact_ochoCapasConPresion() {
        assertTrue(ConcentrationRule.shouldCompact(8, 2));
        assertTrue(ConcentrationRule.shouldCompact(8, 4));
        assertFalse(ConcentrationRule.shouldCompact(8, 1));
        assertFalse(ConcentrationRule.shouldCompact(7, 4));
    }
}
