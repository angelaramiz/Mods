package com.angel.erosionflow.materiales;

import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.Assert.*;

/**
 * H1-F1: prueba unitaria de la tabla común de materiales, sus propiedades
 * físicas, la distinción mena / metal ya elaborado y la consulta tolerante a
 * materiales desconocidos.
 */
public class TablaMaterialesTest {

    private static final List<String> MATERIALES_BASE = List.of(
            "stone", "clay", "copper", "tin", "lead", "zinc", "silver",
            "bronze", "iron", "gold", "steel", "aluminum");

    @After
    public void restaurarTabla() {
        Materiales.reiniciarActiva();
    }

    private static Material m(String id) {
        Optional<Material> opt = Materiales.porId(id);
        assertTrue("falta el material " + id, opt.isPresent());
        return opt.get();
    }

    @Test
    public void todosLosMaterialesExistenYEstanBienFormados() {
        TablaMateriales tabla = Materiales.tablaPorDefecto();
        for (String id : MATERIALES_BASE) {
            assertTrue("falta material base " + id, tabla.contiene(id));
        }
        // Extras de la tabla: refractarios y entradas de aleaciones.
        for (String id : List.of("fire_clay", "fire_brick", "brass", "carbon")) {
            assertTrue("falta material " + id, tabla.contiene(id));
        }
        assertEquals(16, tabla.tamano());
        for (Material material : tabla.todos()) {
            assertNull("material inválido: " + Materiales.motivoInvalido(material),
                    Materiales.motivoInvalido(material));
            assertTrue("fusión positiva", material.fusionC() > 0);
            assertTrue("rango de fusión coherente", material.fusionMaxC() >= material.fusionC());
            assertTrue("capacidad calorífica positiva", material.capacidadCalorifica() > 0);
            assertTrue("conducción positiva", material.conduccionTermica() > 0);
            assertTrue("dureza entre 0 y 10 Mohs", material.dureza() > 0 && material.dureza() <= 10);
            assertNotNull("tipo definido", material.tipo());
        }
    }

    @Test
    public void valoresDeReferenciaDePuntoDeFusion() {
        assertEquals(232.0, m("tin").fusionC(), 0.0);
        assertEquals(327.0, m("lead").fusionC(), 0.0);
        assertEquals(420.0, m("zinc").fusionC(), 0.0);
        assertEquals(660.0, m("aluminum").fusionC(), 0.0);
        assertEquals(962.0, m("silver").fusionC(), 0.0);
        assertEquals(1064.0, m("gold").fusionC(), 0.0);
        assertEquals(1085.0, m("copper").fusionC(), 0.0);
        assertEquals(1538.0, m("iron").fusionC(), 0.0);
        assertEquals(1370.0, m("steel").fusionC(), 0.0);
        assertEquals(1510.0, m("steel").fusionMaxC(), 0.0);
        assertTrue("el acero es un intervalo", m("steel").rangoFusion());
        assertFalse("el hierro es un valor único", m("iron").rangoFusion());
        assertTrue(m("tin").esMetalElaborado());
        assertEquals(TipoMaterial.NO_METAL, m("stone").tipo());
        assertEquals(TipoMaterial.NO_METAL, m("clay").tipo());
        assertTrue("arcilla refractaria marcada refractaria", m("fire_clay").refractario());
        assertTrue("arcilla refractaria marcada aislante", m("fire_clay").aislante());
        assertTrue("ladrillo refractario marcado refractario", m("fire_brick").refractario());
        assertTrue("ladrillo refractario marcado aislante", m("fire_brick").aislante());
    }

    @Test
    public void propiedadesFisicasDeReferencia() {
        // Unidades: cp J/(g·K), k W/(m·K), dureza Mohs.
        assertEquals(0.449, m("iron").capacidadCalorifica(), 1e-9);
        assertEquals(80.4, m("iron").conduccionTermica(), 1e-9);
        assertEquals(4.0, m("iron").dureza(), 1e-9);
        assertEquals(401.0, m("copper").conduccionTermica(), 1e-9);
        assertEquals(0.385, m("copper").capacidadCalorifica(), 1e-9);
        assertEquals(0.129, m("gold").capacidadCalorifica(), 1e-9);
    }

    @Test
    public void consultarMaterialDesconocidoNoRompeNada() {
        assertTrue(Materiales.porId("no_existe").isEmpty());
        assertTrue(Materiales.porId(null).isEmpty());
        assertTrue(Materiales.porId("").isEmpty());
        String msg = FormatoMaterial.describirDesconocido("no_existe",
                Materiales.tablaActiva());
        assertTrue(msg.contains("desconocido"));
        assertTrue(msg.contains("Hierro"));
        // La tabla sigue intacta tras la consulta fallida.
        assertEquals(16, Materiales.tablaActiva().tamano());
    }

    @Test
    public void consultaAceptaIdYAliasEspanol() {
        assertEquals("iron", m("hierro").id());
        assertEquals("iron", m("IRON").id());
        assertEquals("tin", m("estaño").id());
        assertEquals("bronze", m("bronce").id());
        assertEquals("fire_clay", m("arcilla refractaria").id());
        assertEquals("aluminum", m("aluminio").id());
        assertEquals("steel", m("acero").id());
    }

    @Test
    public void formatoMuestraHierroA1538Grados() {
        String texto = FormatoMaterial.describir(m("iron"));
        assertTrue(texto, texto.contains("Hierro [iron]"));
        assertTrue(texto, texto.contains("1,538 °C"));
        assertTrue(texto, texto.contains("0.449 J/(g·K)"));
        assertTrue(texto, texto.contains("80.4 W/(m·K)"));
        assertTrue(texto, texto.contains("4 Mohs"));
        assertTrue("acero en intervalo", FormatoMaterial.describir(m("steel")).contains("1,370–1,510 °C"));
        assertTrue(FormatoMaterial.listar(Materiales.tablaActiva()).contains("Materiales (16)"));
    }

    @Test
    public void asociacionesDistinguenMenaDeMetalYaElaborado() {
        // Mena: no fundible directamente; en lava dará escoria (H3).
        AsociacionMaterial ironOre = Materiales.asociacionDe("minecraft:iron_ore").orElseThrow();
        assertEquals("iron", ironOre.materialId());
        assertTrue(ironOre.esMena());
        assertFalse(ironOre.esMetalElaborado());
        assertFalse(ironOre.forma().fundible());

        AsociacionMaterial copperOre = Materiales.asociacionDe("minecraft:deepslate_copper_ore").orElseThrow();
        assertTrue(copperOre.esMena());
        assertEquals("copper", copperOre.materialId());

        AsociacionMaterial bauxita = Materiales.asociacionDe("erosionflow:bauxite_powder").orElseThrow();
        assertTrue("la bauxita es mena de aluminio", bauxita.esMena());
        assertEquals("aluminum", bauxita.materialId());

        // Metal ya elaborado: lingote, bloque y lámina sí son fundibles.
        AsociacionMaterial lingote = Materiales.asociacionDe("minecraft:iron_ingot").orElseThrow();
        assertEquals(FormaMaterial.LINGOTE, lingote.forma());
        assertFalse(lingote.esMena());
        assertTrue(lingote.esMetalElaborado());
        assertTrue(lingote.forma().fundible());

        AsociacionMaterial bloque = Materiales.asociacionDe("minecraft:gold_block").orElseThrow();
        assertEquals(FormaMaterial.BLOQUE, bloque.forma());
        assertTrue(bloque.esMetalElaborado());

        AsociacionMaterial lamina = Materiales.asociacionDe("erosionflow:copper_plate").orElseThrow();
        assertEquals("copper", lamina.materialId());
        assertEquals(FormaMaterial.LAMINA, lamina.forma());
        assertTrue(lamina.esMetalElaborado());

        // Polvos: ni mena ni metal ya elaborado (requieren su proceso).
        AsociacionMaterial polvo = Materiales.asociacionDe("erosionflow:tin_powder").orElseThrow();
        assertEquals("tin", polvo.materialId());
        assertEquals(FormaMaterial.POLVO, polvo.forma());
        assertFalse(polvo.esMena());
        assertFalse(polvo.esMetalElaborado());

        // Mezclas sin material único: sin asociación, sin romper la consulta.
        assertTrue(Materiales.asociacionDe("erosionflow:mineral_dust").isEmpty());
        assertTrue(Materiales.asociacionDe("minecraft:dirt").isEmpty());
        assertTrue(Materiales.asociacionDe("erosionflow:nada").isEmpty());
    }

    @Test
    public void todasLasAsociacionesApuntanAMaterialesYObjetosValidos() {
        assertFalse(Materiales.asociaciones().isEmpty());
        for (Map.Entry<String, AsociacionMaterial> e : Materiales.asociaciones().entrySet()) {
            assertEquals("clave e id deben coincidir", e.getKey(), e.getValue().objetoId());
            assertTrue("id con namespace: " + e.getKey(), e.getKey().contains(":"));
            assertTrue("asociación a material existente: " + e.getValue().materialId(),
                    Materiales.tablaPorDefecto().contiene(e.getValue().materialId()));
        }
        // Ítems y bloques existentes del mod ligados a su material.
        assertEquals("stone", Materiales.asociacionDe("erosionflow:stone_dust").orElseThrow().materialId());
        assertEquals("copper", Materiales.asociacionDe("erosionflow:copper_powder").orElseThrow().materialId());
        assertEquals("iron", Materiales.asociacionDe("erosionflow:iron_plate").orElseThrow().materialId());
        assertEquals("silver", Materiales.asociacionDe("erosionflow:silver_powder").orElseThrow().materialId());
        assertEquals("lead", Materiales.asociacionDe("erosionflow:lead_powder").orElseThrow().materialId());
        assertEquals("zinc", Materiales.asociacionDe("erosionflow:zinc_powder").orElseThrow().materialId());
        assertEquals("gold", Materiales.asociacionDe("erosionflow:impure_gold_powder").orElseThrow().materialId());
        assertEquals("stone", Materiales.asociacionDe("erosionflow:coarse_gravel").orElseThrow().materialId());
    }

    @Test
    public void tablaActivaSePuedeSustituirYRestaurar() {
        Material iron = m("iron");
        Material movido = new Material(iron.id(), iron.nombre(), 1600, 1600,
                iron.capacidadCalorifica(), iron.conduccionTermica(), iron.dureza(),
                iron.tipo(), iron.refractario(), iron.aislante(), "prueba");
        Map<String, Material> mapa = new java.util.LinkedHashMap<>(Materiales.porDefecto());
        mapa.put("iron", movido);
        Materiales.reemplazarActiva(TablaMateriales.de(mapa));
        assertEquals(1600.0, Materiales.porId("hierro").orElseThrow().fusionC(), 1e-9);
        Materiales.reiniciarActiva();
        assertEquals(1538.0, Materiales.porId("hierro").orElseThrow().fusionC(), 1e-9);
        try {
            Materiales.reemplazarActiva(null);
            fail("tabla nula debe rechazarse");
        } catch (IllegalArgumentException esperado) {
            // ok
        }
    }
}
