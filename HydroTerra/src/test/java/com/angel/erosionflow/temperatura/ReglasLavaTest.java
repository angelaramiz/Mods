package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import org.junit.Test;

import static org.junit.Assert.*;

/** H3-F6: curva de lava, fundición por profundidad y mena/polvo -> escoria. */
public class ReglasLavaTest {

    private static Material mat(String id) {
        return Materiales.porId(id).orElseThrow();
    }

    @Test
    public void curvaDeLavaSuperficieIntermediosMenos40YBedrock() {
        assertTrue(Math.abs(TemperaturaLava.temperatura(63) - 1200.0) < 1e-6);
        assertTrue(TemperaturaLava.temperatura(0) > 1200.0 && TemperaturaLava.temperatura(0) < 1260.0);
        assertTrue(TemperaturaLava.temperatura(-40) >= 1538.0);
        assertTrue(TemperaturaLava.temperatura(-39) < 1538.0);
        assertTrue(Math.abs(TemperaturaLava.temperatura(-64) - 2000.0) < 1e-6);
    }

    @Test
    public void bloquesDeHierroYCobreEnLavaSegunProfundidad() {
        Material hierro = mat("iron");
        Material cobre = mat("copper");
        // hierro: se funde a y=-40 y por debajo; en superficie no
        assertTrue(ReglasLava.evaluarBloque("minecraft:iron_block", FormaMaterial.BLOQUE, hierro,
                TemperaturaLava.temperatura(-40)) == ReglasLava.Resultado.FUNDIDO);
        assertTrue(ReglasLava.evaluarBloque("minecraft:iron_block", FormaMaterial.BLOQUE, hierro,
                TemperaturaLava.temperatura(-39)) == ReglasLava.Resultado.CALIENTA);
        assertTrue(ReglasLava.evaluarBloque("minecraft:iron_block", FormaMaterial.BLOQUE, hierro,
                TemperaturaLava.temperatura(63)) == ReglasLava.Resultado.CALIENTA);
        // cobre: funde en lava de superficie (1,085 °C <= 1,200 °C)
        assertEquals(ReglasLava.Resultado.FUNDIDO,
                ReglasLava.evaluarBloque("minecraft:copper_block", FormaMaterial.BLOQUE, cobre,
                        TemperaturaLava.temperatura(63)));
        // acero con rango: completo solo al alcanzar el máximo (1,510)
        Material acero = mat("steel");
        assertEquals(ReglasLava.Resultado.CALIENTA,
                ReglasLava.evaluarItem("erosionflow:steel_ingot", FormaMaterial.LINGOTE, acero, 1500));
        assertEquals(ReglasLava.Resultado.FUNDIDO,
                ReglasLava.evaluarItem("erosionflow:steel_ingot", FormaMaterial.LINGOTE, acero, 1510));
    }

    @Test
    public void menaCrudaYPolvosVanAEscoriaNuncaMetalATodaProfundidad() {
        for (double lava : new double[]{TemperaturaLava.temperatura(63), TemperaturaLava.temperatura(-40),
                TemperaturaLava.temperatura(-64)}) {
            for (String id : new String[]{"minecraft:iron_ore", "minecraft:deepslate_iron_ore",
                    "minecraft:raw_iron", "minecraft:copper_ore", "minecraft:raw_copper",
                    "minecraft:gold_ore", "minecraft:raw_gold"}) {
                var asoc = Materiales.asociacionDe(id).orElseThrow();
                assertEquals(id + " debe dar escoria",
                        ReglasLava.Resultado.ESCORIA,
                        ReglasLava.evaluarItem(id, asoc.forma(), mat(asoc.materialId()), lava));
                assertFalse(ReglasLava.produceMetal(ReglasLava.Resultado.ESCORIA));
            }
            for (String polvo : new String[]{"erosionflow:iron_powder", "erosionflow:copper_powder",
                    "erosionflow:tin_powder", "erosionflow:bauxite_powder", "erosionflow:silver_powder",
                    "erosionflow:lead_powder", "erosionflow:zinc_powder", "erosionflow:impure_gold_powder"}) {
                var asoc = Materiales.asociacionDe(polvo).orElseThrow();
                assertEquals(polvo + " -> escoria", ReglasLava.Resultado.ESCORIA,
                        ReglasLava.evaluarItem(polvo, asoc.forma(), mat(asoc.materialId()), lava));
            }
        }
        assertEquals(ReglasLava.Resultado.ESCORIA,
                ReglasLava.evaluarBloque("minecraft:iron_ore", FormaMaterial.MENA, mat("iron"), 2000));
        assertEquals(ReglasLava.Resultado.NADA,
                ReglasLava.evaluarItem("erosionflow:slag", FormaMaterial.NO_METAL, null, 2000));
        assertEquals(ReglasLava.Resultado.NADA,
                ReglasLava.evaluarBloque("erosionflow:slag_block", FormaMaterial.NO_METAL, null, 2000));
    }

    @Test
    public void tablaDePolvosYOtrosMateriales() {
        assertEquals(ReglasLava.Resultado.SE_QUEMA, ReglasLava.evaluarItem(
                "erosionflow:coal_powder", FormaMaterial.POLVO, null, 1300));
        assertEquals(ReglasLava.Resultado.SE_QUEMA, ReglasLava.evaluarItem(
                "erosionflow:coke", FormaMaterial.POLVO, null, 1300));
        assertEquals(ReglasLava.Resultado.SE_DISUELVE, ReglasLava.evaluarItem(
                "erosionflow:salt", FormaMaterial.POLVO, null, 1300));
        assertEquals(ReglasLava.Resultado.NADA, ReglasLava.evaluarItem(
                "minecraft:stone", FormaMaterial.NO_METAL, mat("stone"), 1300));
        // el metal ya elaborado se funde, la mena no
        assertEquals(ReglasLava.Resultado.FUNDIDO, ReglasLava.evaluarItem(
                "minecraft:iron_block", FormaMaterial.BLOQUE, mat("iron"), 1600));
        assertEquals(ReglasLava.Resultado.ESCORIA, ReglasLava.evaluarItem(
                "minecraft:raw_iron", FormaMaterial.MENA, mat("iron"), 1600));
        // masas estándar
        assertEquals(144.0, ReglasLava.masaMb(FormaMaterial.LINGOTE), 1e-9);
        assertEquals(1296.0, ReglasLava.masaMb(FormaMaterial.BLOQUE), 1e-9);
    }
}
