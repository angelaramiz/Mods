package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

/** H3-F7: fusión del crisol, aleaciones, conservación y moldeado. */
public class CrisolLogicaTest {

    private static Material mat(String id) { return Materiales.porId(id).orElseThrow(); }

    @Test
    public void fusionJustoPorDebajoYEnElPuntoDeFusionIncluidasAleacionesConRango() {
        Material hierro = mat("iron");
        assertEquals(1538.0, hierro.fusionMaxC(), 0.0);
        assertFalse(CrisolLogica.fusionCompleta(1537.9, hierro.fusionMaxC()));
        assertTrue(CrisolLogica.fusionCompleta(1538.0, hierro.fusionMaxC()));
        Material bronce = mat("bronze"); // 913-1040
        assertFalse(CrisolLogica.fusionCompleta(1039.9, bronce.fusionMaxC()));
        assertTrue(CrisolLogica.fusionCompleta(1040.0, bronce.fusionMaxC()));
        Material acero = mat("steel"); // 1370-1510
        assertFalse(CrisolLogica.fusionCompleta(1509.0, acero.fusionMaxC()));
        assertTrue(CrisolLogica.fusionCompleta(1510.0, acero.fusionMaxC()));
        // todos los metales de H1
        for (String id : FormasMetal.METALES) {
            Material m = mat(id);
            assertTrue(CrisolLogica.fusionCompleta(m.fusionMaxC(), m.fusionMaxC()));
            assertFalse(CrisolLogica.fusionCompleta(m.fusionMaxC() - 0.1, m.fusionMaxC()));
        }
    }

    @Test
    public void crisolDeTerracotaNoAlcanzaHierroNiAceroPeroSiMetalesBajos() {
        // techo de uso: arcilla cocida 1100 °C; refractario 2000 °C
        double t = 20;
        for (int i = 0; i < 4000; i++) {
            t = CrisolLogica.avanzarTemperatura(t, 1650, 1100, 1, 40, 1.0);
        }
        assertTrue("terracota no supera ~1100: " + t, t > 1090 && t <= 1100.001);
        double tRef = 20;
        for (int i = 0; i < 4000; i++) {
            tRef = CrisolLogica.avanzarTemperatura(tRef, 1650, 2000, 1, 40, 1.0);
        }
        assertTrue("refractario alcanza el coque con aire: " + tRef, tRef > 1538);
        assertFalse("hierro no funde en terracota", CrisolLogica.fusionCompleta(t, mat("iron").fusionC()));
        assertTrue("hierro sí funde en refractario", CrisolLogica.fusionCompleta(tRef, mat("iron").fusionC()));
        assertTrue("cobre sí funde en terracota", t >= mat("copper").fusionC());
        // el multiplicador acelera el calentamiento
        double t1 = CrisolLogica.avanzarTemperatura(20, 1200, 1100, 100, 200, 1.0);
        double t2 = CrisolLogica.avanzarTemperatura(20, 1200, 1100, 100, 200, 2.0);
        assertTrue(t2 > t1);
    }

    @Test
    public void aleacionesValidadasConservanCantidadYRechazanInvalidasSinDestruir() {
        // cobre 9 partes (1296 mB) + estaño 1 parte (144 mB) -> bronce 1440 mB
        CrisolLogica.Mezcla ok = CrisolLogica.agregarMetal("copper", 1296, "tin", 144);
        assertTrue(ok.aceptada());
        assertEquals("bronze", ok.material());
        assertEquals(1440.0, ok.mB(), 1e-9);
        // cobre 3 + zinc 1 -> latón 576 mB
        CrisolLogica.Mezcla laton = CrisolLogica.agregarMetal("copper", 432, "zinc", 144);
        assertTrue(laton.aceptada());
        assertEquals("brass", laton.material());
        assertEquals(576.0, laton.mB(), 1e-9);
        // proporción inválida: cobre 9 + estaño 2 -> rechazada y conserva el cobre
        CrisolLogica.Mezcla mal = CrisolLogica.agregarMetal("copper", 1296, "tin", 288);
        assertFalse(mal.aceptada());
        assertEquals("copper", mal.material());
        assertEquals(1296.0, mal.mB(), 1e-9);
        assertFalse(mal.detalle().isEmpty());
        // mismo metal suma
        CrisolLogica.Mezcla suma = CrisolLogica.agregarMetal("iron", 144, "iron", 288);
        assertTrue(suma.aceptada());
        assertEquals("iron", suma.material());
        assertEquals(432.0, suma.mB(), 1e-9);
        // metal inicial vacío
        CrisolLogica.Mezcla nueva = CrisolLogica.agregarMetal("", 0, "copper", 144);
        assertTrue(nueva.aceptada());
        assertEquals("copper", nueva.material());
    }

    @Test
    public void laMenaYElPolvoNoSeAceptanComoMetalEnElCrisol() {
        assertFalse(CrisolLogica.aceptaMetal(FormaMaterial.MENA, mat("iron")));
        assertFalse(CrisolLogica.aceptaMetal(FormaMaterial.POLVO, mat("iron")));
        assertFalse(CrisolLogica.aceptaMetal(FormaMaterial.NO_METAL, mat("stone")));
        assertTrue(CrisolLogica.aceptaMetal(FormaMaterial.LINGOTE, mat("iron")));
        assertTrue(CrisolLogica.aceptaMetal(FormaMaterial.BLOQUE, mat("copper")));
        assertTrue(CrisolLogica.aceptaMetal(FormaMaterial.LAMINA, mat("steel")));
        var asocMena = Materiales.asociacionDe("minecraft:iron_ore").orElseThrow();
        assertEquals(FormaMaterial.MENA, asocMena.forma());
        assertFalse(CrisolLogica.aceptaMetal(asocMena.forma(), mat(asocMena.materialId())));
    }

    @Test
    public void tresMoldesConservanCantidadesYMasa() {
        // lingote: 144 mB -> 1 lingote; lámina: 144 -> 1 lámina; bloque: 1296 -> 1 bloque
        for (String metal : FormasMetal.METALES) {
            List<CrisolLogica.Pieza> lingote = CrisolLogica.descomponer(metal, 144);
            assertEquals(1, lingote.size());
            assertEquals(FormasMetal.idLingote(metal), lingote.get(0).itemId());
            assertEquals(1, lingote.get(0).cantidad());
            assertEquals(144.0, CrisolLogica.masaTotal(lingote), 1e-6);

            List<CrisolLogica.Pieza> bloque = CrisolLogica.descomponer(metal, 1296);
            assertEquals(1, bloque.size());
            assertEquals(FormasMetal.idBloque(metal), bloque.get(0).itemId());
            assertEquals(1296.0, CrisolLogica.masaTotal(bloque), 1e-6);

            assertEquals("erosionflow:" + metal + "_plate", FormasMetal.idLamina(metal));
            assertEquals(metal + " debe tener lámina", true, FormasMetal.tieneLamina(metal));
        }
        // mezcla de lingote+bloque se conserva
        List<CrisolLogica.Pieza> mixto = CrisolLogica.descomponer("iron", 1440);
        assertEquals(1440.0, CrisolLogica.masaTotal(mixto), 1e-6);
        assertEquals(2, mixto.size());
        // fracción residual se guarda como gota sin perder masa
        List<CrisolLogica.Pieza> resto = CrisolLogica.descomponer("copper", 100);
        assertEquals(1, resto.size());
        assertTrue(resto.get(0).gota());
        assertEquals(100.0, resto.get(0).masaGotaMb(), 1e-9);
        assertEquals(100.0, CrisolLogica.masaTotal(resto), 1e-9);
        // ids de bloque sólido para metales vanilla y propios
        assertEquals("minecraft:iron_block", FormasMetal.idBloque("iron"));
        assertEquals("minecraft:copper_block", FormasMetal.idBloque("copper"));
        assertEquals("minecraft:gold_block", FormasMetal.idBloque("gold"));
        assertEquals("erosionflow:aluminum_block", FormasMetal.idBloque("aluminum"));
        assertEquals("erosionflow:steel_block", FormasMetal.idBloque("steel"));
    }
}
