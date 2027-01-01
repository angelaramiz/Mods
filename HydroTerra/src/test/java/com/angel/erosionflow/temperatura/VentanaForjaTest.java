package com.angel.erosionflow.temperatura;

import org.junit.Test;

import static org.junit.Assert.*;

/** H3-F8: ventanas de forja por material. */
public class VentanaForjaTest {

    @Test
    public void hierroYAceroEnSuVentanaExacta() {
        assertTrue(VentanaForja.enVentana("iron", 800));
        assertTrue(VentanaForja.enVentana("iron", 1000));
        assertTrue(VentanaForja.enVentana("iron", 1250));
        assertFalse(VentanaForja.enVentana("iron", 799.9));
        assertFalse(VentanaForja.enVentana("iron", 1250.1));
        assertTrue(VentanaForja.enVentana("steel", 800));
        assertTrue(VentanaForja.enVentana("steel", 1200));
        assertFalse(VentanaForja.enVentana("steel", 1200.1));
        assertEquals("800–1,250 °C", VentanaForja.descripcion("iron"));
        assertEquals("800–1,200 °C", VentanaForja.descripcion("steel"));
    }

    @Test
    public void demasMetalesProporcionalesASuFusion() {
        for (String m : new String[]{"copper", "tin", "lead", "zinc", "silver", "gold",
                "aluminum", "bronze", "brass"}) {
            var v = VentanaForja.paraMaterial(m);
            assertTrue(v.minC() > 0 && v.maxC() > v.minC());
            assertTrue(VentanaForja.enVentana(m, v.minC()));
            assertTrue(VentanaForja.enVentana(m, v.maxC()));
            assertFalse(VentanaForja.enVentana(m, v.minC() - 1));
            assertFalse(VentanaForja.enVentana(m, v.maxC() + 1));
            var mat = com.angel.erosionflow.materiales.Materiales.porId(m).orElseThrow();
            assertTrue("ventana bajo la fusión", v.maxC() < mat.fusionMaxC());
        }
        assertTrue(VentanaForja.enVentana("copper", 700));
        assertFalse(VentanaForja.enVentana("stone", 700));
        assertFalse(VentanaForja.enVentana("iron", Double.NaN));
    }
}
