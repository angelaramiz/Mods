package com.angel.erosionflow.atmos;

import org.junit.Test;

import static org.junit.Assert.*;

/** H6-F2: viento determinista, gradual y fijable. */
public class VientoTest {

    @Test
    public void vientoAutomatico_esDeterministaYGradual() {
        Viento.Datos a = Viento.para(12345L, 100000L);
        Viento.Datos b = Viento.para(12345L, 100000L);
        Viento.Datos c = Viento.para(12345L, 100100L);
        assertEquals(a.anguloRad(), b.anguloRad(), 0f);
        assertEquals(a.fuerza(), b.fuerza(), 0f);
        assertFalse(a.fijo());
        double diffAngulo = Math.abs(a.anguloRad() - c.anguloRad());
        assertTrue("el ángulo cambia poco en 100 ticks: " + diffAngulo, diffAngulo < 0.15);
        assertTrue("la fuerza cambia poco en 100 ticks",
                Math.abs(a.fuerza() - c.fuerza()) < 0.05);
        assertTrue(a.fuerza() >= 0.05f && a.fuerza() <= 1f);
    }

    @Test
    public void vientoFijo_respetaGradosYFuerza() {
        Viento.Datos v = Viento.fijo(90f, 0.8f);
        assertTrue(v.fijo());
        assertEquals(90.0, v.grados(), 1e-3);
        assertEquals(0.8f, v.fuerza(), 1e-6f);
        assertEquals(0.0, v.dx(), 1e-5);
        assertEquals(1.0, v.dz(), 1e-5);
        assertEquals(180.0, Viento.fijo(-180f, 1.2f).grados(), 1e-3);
        assertEquals(1.0f, Viento.fijo(-180f, 1.2f).fuerza(), 1e-6f);
    }

    @Test
    public void cardinal_sigueLaConvencionMinecraft() {
        assertEquals("E", Viento.cardinal(0));
        assertEquals("S", Viento.cardinal(90));
        assertEquals("O", Viento.cardinal(180));
        assertEquals("N", Viento.cardinal(270));
    }
}
