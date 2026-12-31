package com.angel.erosionflow.compat.jei;

import org.junit.Test;

import static org.junit.Assert.*;

public class StructureDiagramsTest {

    @Test
    public void basic_marcoEnEsquinasYHatches() {
        var rows = StructureDiagrams.basic();
        assertTrue(rows.contains("y2"));
        assertTrue(rows.contains("FSF"));
        assertTrue(rows.contains("SHS"));
        assertTrue(rows.contains("FCF"));
        assertTrue(rows.contains("HMH"));
        assertTrue(rows.contains("SvS"));
    }

    @Test
    public void mid_cruzConMarcoYSegundaSalida() {
        var rows = StructureDiagrams.mid();
        assertTrue(rows.contains("HS^SH"));
        assertTrue(rows.contains("FSCHF"));
        assertTrue(rows.contains("HSMSH"));
        assertTrue(rows.contains("HSvvH"));
        assertTrue(rows.stream().anyMatch(r -> r.equals("FSHSF")));
    }
}
