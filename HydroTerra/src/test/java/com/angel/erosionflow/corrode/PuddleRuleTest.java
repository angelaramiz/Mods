package com.angel.erosionflow.corrode;

import org.junit.Test;

import static org.junit.Assert.*;

public class PuddleRuleTest {

    @Test
    public void corroer_subeConCapas() {
        assertEquals(8, PuddleRule.corrodePercent(1));
        assertEquals(32, PuddleRule.corrodePercent(4));
        assertEquals(64, PuddleRule.corrodePercent(8));
        assertEquals(64, PuddleRule.corrodePercent(99));
        assertEquals(0, PuddleRule.corrodePercent(0));
    }

    @Test
    public void evaporar_lluviaLoConserva() {
        assertEquals(0, PuddleRule.evaporatePercent(0, true));
        assertEquals(4, PuddleRule.evaporatePercent(8, true));
        assertEquals(60, PuddleRule.evaporatePercent(8, false));
    }

    @Test
    public void concentracion_desdeNivelDeFluido() {
        assertEquals(8, PuddleRule.concForLevel(0));
        assertEquals(7, PuddleRule.concForLevel(1));
        assertEquals(1, PuddleRule.concForLevel(7));
        assertEquals(8, PuddleRule.concForLevel(8));
        assertEquals(8, PuddleRule.concForLevel(15));
    }
}
