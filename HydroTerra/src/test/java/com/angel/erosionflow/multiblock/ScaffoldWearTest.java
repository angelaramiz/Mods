package com.angel.erosionflow.multiblock;

import org.junit.Test;

import static org.junit.Assert.*;

/** Tope de desgaste puro (el contador vive en la BlockEntity). */
public class ScaffoldWearTest {

    @Test
    public void tope_64() {
        assertEquals(64, ScaffoldModuleBlockEntity.WEAR_MAX);
        assertFalse(ScaffoldModuleBlockEntity.needsMaintenance(0));
        assertFalse(ScaffoldModuleBlockEntity.needsMaintenance(63));
        assertTrue(ScaffoldModuleBlockEntity.needsMaintenance(64));
        assertTrue(ScaffoldModuleBlockEntity.needsMaintenance(1000));
    }
}
