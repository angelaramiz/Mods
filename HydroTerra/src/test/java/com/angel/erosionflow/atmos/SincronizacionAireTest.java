package com.angel.erosionflow.atmos;

import org.junit.Test;

import static org.junit.Assert.*;

/** H6-F2: solo se sincronizan chunks contaminados y con cambios relevantes. */
public class SincronizacionAireTest {

    @Test
    public void sinCambios_noSeReenvia() {
        int[] v = new int[AtmosGas.values().length];
        v[AtmosGas.CO2.index] = 500;
        assertFalse(SincronizacionAire.cambioRelevante(v, v.clone()));
        assertFalse(SincronizacionAire.cambioRelevante(null, new int[AtmosGas.values().length]));
    }

    @Test
    public void cambioDeGas_esRelevante() {
        int[] a = new int[AtmosGas.values().length];
        int[] b = new int[AtmosGas.values().length];
        a[AtmosGas.CO2.index] = 500;
        b[AtmosGas.CO2.index] = 501;
        assertTrue(SincronizacionAire.cambioRelevante(a, b));
        int[] c = new int[AtmosGas.values().length];
        assertTrue("pasar a limpio también se notifica", SincronizacionAire.cambioRelevante(a, c));
    }

    @Test
    public void contaminado_ignoraCeros() {
        int[] v = new int[AtmosGas.values().length];
        assertFalse(SincronizacionAire.contaminado(v));
        v[AtmosGas.DUST.index] = 1;
        assertTrue(SincronizacionAire.contaminado(v));
        assertFalse(SincronizacionAire.contaminado(null));
    }

    @Test
    public void paqueteLegadoMasCorto_seComparaSinFallar() {
        int[] viejo = {100, 0, 0, 0, 0, 0, 0};
        int[] nuevo = new int[AtmosGas.values().length];
        nuevo[AtmosGas.CO2.index] = 100;
        assertFalse(SincronizacionAire.cambioRelevante(viejo, nuevo));
        nuevo[AtmosGas.DUST.index] = 5;
        assertTrue(SincronizacionAire.cambioRelevante(viejo, nuevo));
    }
}
