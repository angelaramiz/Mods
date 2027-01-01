package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import org.junit.Test;

import static org.junit.Assert.*;

/** H3-F8: quemaduras al sostener ítems calientes y protección. */
public class ProteccionCalorTest {

    @Test
    public void sinProteccionQuemaYPeroNoAAmbienteOSeguro() {
        Material hierro = Materiales.porId("iron").orElseThrow();
        assertEquals(0.0, ProteccionCalor.danioManoPorSegundo(20, hierro, false, false, false), 1e-9);
        assertEquals(0.0, ProteccionCalor.danioManoPorSegundo(50, hierro, false, false, false), 1e-9);
        double tibio = ProteccionCalor.danioManoPorSegundo(100, hierro, false, false, false);
        double caliente = ProteccionCalor.danioManoPorSegundo(300, hierro, false, false, false);
        double rojo = ProteccionCalor.danioManoPorSegundo(1100, hierro, false, false, false);
        double fundido = ProteccionCalor.danioManoPorSegundo(1600, hierro, false, false, false);
        assertTrue(tibio > 0);
        assertTrue(caliente > tibio && rojo > caliente && fundido > rojo);
    }

    @Test
    public void tenazasOGuantesProtegenYCreativoNoSeDana() {
        Material hierro = Materiales.porId("iron").orElseThrow();
        assertEquals(0.0, ProteccionCalor.danioManoPorSegundo(1100, hierro, true, false, false), 1e-9);
        assertEquals(0.0, ProteccionCalor.danioManoPorSegundo(1100, hierro, false, true, false), 1e-9);
        assertEquals(0.0, ProteccionCalor.danioManoPorSegundo(1600, hierro, false, false, true), 1e-9);
        assertTrue(ProteccionCalor.protegido(true, false));
        assertTrue(ProteccionCalor.protegido(false, true));
        assertFalse(ProteccionCalor.protegido(false, false));
    }
}
