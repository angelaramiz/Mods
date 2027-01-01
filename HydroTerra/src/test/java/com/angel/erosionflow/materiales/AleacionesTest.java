package com.angel.erosionflow.materiales;

import org.junit.After;
import org.junit.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.*;

/**
 * H1-F3: aleaciones definidas por composición. Verifica proporciones y
 * resultado de bronce, latón y acero, múltiplos exactos, proporciones
 * incorrectas, componentes faltantes o extraños y conservación de cantidades.
 */
public class AleacionesTest {

    @After
    public void restaurarTabla() {
        Materiales.reiniciarActiva();
    }

    private static Map<String, Integer> mezcla(Object... pares) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) {
            m.put((String) pares[i], (Integer) pares[i + 1]);
        }
        return m;
    }

    private static ResultadoMezcla validar(Object... pares) {
        ResultadoMezcla r = Aleaciones.evaluar(mezcla(pares));
        assertTrue("debía ser válida: " + FormatoAleacion.describir(r), r.valida());
        assertNull(r.motivo());
        assertNotNull(r.aleacion());
        assertTrue("debe conservar la cantidad", r.conservaCantidad());
        return r;
    }

    private static ResultadoMezcla rechazar(MotivoRechazo motivo, Object... pares) {
        ResultadoMezcla r = Aleaciones.evaluar(mezcla(pares));
        assertFalse("debía rechazarse: " + FormatoAleacion.describir(r), r.valida());
        assertNull(r.aleacion());
        assertEquals(0, r.cantidad());
        assertEquals(motivo, r.motivo());
        assertFalse("detalle vacío", r.detalle().isBlank());
        return r;
    }

    @Test
    public void definicionesDeAleaciones() {
        assertEquals(3, Aleaciones.todas().size());
        Aleacion bronce = Aleaciones.porId("bronze").orElseThrow();
        assertEquals("bronze", bronce.id());
        assertEquals(Map.of("copper", 9, "tin", 1), bronce.composicion());
        assertEquals("bronze", bronce.materialSalida());
        assertEquals(1000.0, bronce.temperaturaC(), 0.0);
        assertEquals(10, bronce.partesMinimas());

        Aleacion laton = Aleaciones.porId("brass").orElseThrow();
        assertEquals(Map.of("copper", 3, "zinc", 1), laton.composicion());
        assertEquals("brass", laton.materialSalida());
        assertEquals(950.0, laton.temperaturaC(), 0.0);
        assertEquals(4, laton.partesMinimas());

        Aleacion acero = Aleaciones.porId("steel").orElseThrow();
        assertEquals(Map.of("iron", 99, "carbon", 1), acero.composicion());
        assertEquals("steel", acero.materialSalida());
        assertEquals(1500.0, acero.temperaturaC(), 0.0);
        assertEquals(100, acero.partesMinimas());

        // Alias en español de la aleación y del material de salida.
        assertEquals("bronze", Aleaciones.porId("bronce").orElseThrow().id());
        assertEquals("brass", Aleaciones.porId("latón").orElseThrow().id());
        assertEquals("steel", Aleaciones.porId("acero").orElseThrow().id());
        assertTrue(Aleaciones.porId("noexiste").isEmpty());
        for (Aleacion a : Aleaciones.todas()) {
            Material salida = Materiales.porId(a.materialSalida()).orElseThrow();
            assertTrue("la salida es metal ya elaborado", salida.esMetalElaborado());
            assertEquals(a.materialSalida(), salida.id());
        }
    }

    @Test
    public void mezclasValidasDeCadaAleacion() {
        ResultadoMezcla bronce = validar("copper", 9, "tin", 1);
        assertEquals("bronze", bronce.aleacion().id());
        assertEquals(10, bronce.cantidad());
        assertEquals("bronze", bronce.aleacion().materialSalida());

        ResultadoMezcla laton = validar("copper", 3, "zinc", 1);
        assertEquals("brass", laton.aleacion().id());
        assertEquals(4, laton.cantidad());

        ResultadoMezcla acero = validar("iron", 99, "carbon", 1);
        assertEquals("steel", acero.aleacion().id());
        assertEquals(100, acero.cantidad());

        // El orden de los componentes no importa; los alias en español sí valen.
        assertEquals("bronze", validar("estaño", 1, "cobre", 9).aleacion().id());
        assertEquals("steel", validar("carbono", 1, "hierro", 99).aleacion().id());
        assertEquals(10, validar("cobre", 9, "estaño", 1).cantidad());
    }

    @Test
    public void multiplosExactosConservanLaCantidad() {
        for (int k = 1; k <= 5; k++) {
            ResultadoMezcla b = validar("copper", 9 * k, "tin", k);
            assertEquals("bronze", b.aleacion().id());
            assertEquals(10 * k, b.cantidad());
            assertEquals(10 * k, b.partesEntrada());

            ResultadoMezcla l = validar("copper", 3 * k, "zinc", k);
            assertEquals("brass", l.aleacion().id());
            assertEquals(4 * k, l.cantidad());

            ResultadoMezcla a = validar("iron", 99 * k, "carbon", k);
            assertEquals("steel", a.aleacion().id());
            assertEquals(100 * k, a.cantidad());
        }
        assertEquals(20, validar("copper", 18, "tin", 2).cantidad());
        assertEquals(100, validar("copper", 90, "tin", 10).cantidad());
        assertEquals(200, validar("iron", 198, "carbon", 2).cantidad());
    }

    @Test
    public void proporcionesIncorrectasSeRechazan() {
        ResultadoMezcla r = rechazar(MotivoRechazo.PROPORCION_INVALIDA, "copper", 8, "tin", 1);
        assertTrue(r.detalle().contains("Bronce"));
        assertTrue(r.detalle().toLowerCase().contains("proporción inválida"));
        rechazar(MotivoRechazo.PROPORCION_INVALIDA, "copper", 9, "tin", 2);
        rechazar(MotivoRechazo.PROPORCION_INVALIDA, "copper", 1, "tin", 1);
        rechazar(MotivoRechazo.PROPORCION_INVALIDA, "copper", 2, "zinc", 1);
        rechazar(MotivoRechazo.PROPORCION_INVALIDA, "copper", 4, "zinc", 1);
        rechazar(MotivoRechazo.PROPORCION_INVALIDA, "iron", 98, "carbon", 1);
        rechazar(MotivoRechazo.PROPORCION_INVALIDA, "iron", 99, "carbon", 2);
    }

    @Test
    public void componentesFaltantesSeRechazan() {
        assertTrue(rechazar(MotivoRechazo.COMPONENTE_FALTANTE, "copper", 9)
                .detalle().contains("Faltan"));
        rechazar(MotivoRechazo.COMPONENTE_FALTANTE, "tin", 1);
        rechazar(MotivoRechazo.COMPONENTE_FALTANTE, "zinc", 1);
        rechazar(MotivoRechazo.COMPONENTE_FALTANTE, "carbon", 1);
        rechazar(MotivoRechazo.COMPONENTE_FALTANTE, "iron", 99);
        // Una sola parte de cada componente tampoco basta si falta el otro.
        rechazar(MotivoRechazo.COMPONENTE_FALTANTE, "copper", 1);
    }

    @Test
    public void componentesExtranosSeRechazan() {
        ResultadoMezcla sobran = rechazar(MotivoRechazo.COMPONENTE_AJENO,
                "copper", 9, "tin", 1, "zinc", 1);
        assertTrue(sobran.detalle().contains("Sobran"));
        rechazar(MotivoRechazo.COMPONENTE_AJENO, "copper", 9, "tin", 1, "gold", 1);
        rechazar(MotivoRechazo.COMPONENTE_AJENO, "gold", 5);
        rechazar(MotivoRechazo.COMPONENTE_AJENO, "copper", 3, "zinc", 1, "tin", 1);
        rechazar(MotivoRechazo.COMPONENTE_AJENO, "iron", 99, "carbon", 1, "copper", 1);
    }

    @Test
    public void mezclasVaciasCantidadesInvalidasYMaterialesDesconocidos() {
        assertEquals(MotivoRechazo.MEZCLA_VACIA, Aleaciones.evaluar(Map.of()).motivo());
        assertEquals(MotivoRechazo.MEZCLA_VACIA, Aleaciones.evaluar(null).motivo());
        rechazar(MotivoRechazo.CANTIDAD_INVALIDA, "copper", 0, "tin", 1);
        rechazar(MotivoRechazo.CANTIDAD_INVALIDA, "copper", -9, "tin", 1);
        rechazar(MotivoRechazo.CANTIDAD_INVALIDA, "iron", 99, "carbon", 0);
        ResultadoMezcla desconocido = rechazar(MotivoRechazo.MATERIAL_DESCONOCIDO,
                "unobtainium", 1, "copper", 9);
        assertTrue(desconocido.detalle().contains("unobtainium"));

        Map<String, Integer> duplicado = new LinkedHashMap<>();
        duplicado.put("copper", 9);
        duplicado.put("cobre", 1);
        duplicado.put("tin", 1);
        ResultadoMezcla dup = Aleaciones.evaluar(duplicado);
        assertFalse(dup.valida());
        assertEquals(MotivoRechazo.COMPONENTE_DUPLICADO, dup.motivo());

        Map<String, Integer> nulo = new LinkedHashMap<>();
        nulo.put("copper", null);
        nulo.put("tin", 1);
        assertEquals(MotivoRechazo.CANTIDAD_INVALIDA, Aleaciones.evaluar(nulo).motivo());
    }

    @Test
    public void parseoDeLaMezclaEscrita() {
        Map<String, Integer> m = Aleaciones.parsear("cobre:9 estaño:1");
        assertEquals(2, m.size());
        assertEquals(9, m.get("cobre").intValue());
        assertEquals(1, m.get("estaño").intValue());
        ResultadoMezcla r = Aleaciones.evaluar(m);
        assertTrue(r.valida());
        assertEquals("bronze", r.aleacion().id());
        assertEquals(10, r.cantidad());

        Map<String, Integer> m2 = Aleaciones.parsear("  copper=9   tin=1 ");
        assertEquals("bronze", Aleaciones.evaluar(m2).aleacion().id());

        for (String mala : new String[]{"", "   ", "cobre", "cobre:abc", "cobre:0", "cobre:-1",
                "cobre:9 cobre:1", "cobre:9:1", ":9", "cobre:"}) {
            try {
                Aleaciones.parsear(mala);
                fail("debía rechazar sintaxis: \"" + mala + "\"");
            } catch (IllegalArgumentException esperado) {
                assertFalse(esperado.getMessage().isBlank());
            }
        }
    }

    @Test
    public void formatoLegibleDeResultados() {
        String valido = FormatoAleacion.describir(validar("copper", 9, "tin", 1));
        assertTrue(valido, valido.contains("Mezcla válida"));
        assertTrue(valido, valido.contains("10× Bronce"));
        assertTrue(valido, valido.contains("1,000 °C"));
        assertTrue(valido, valido.contains("se conserva la cantidad: 10 → 10"));
        assertTrue(valido, valido.contains("9× Cobre + 1× Estaño"));

        ResultadoMezcla invalido = rechazar(MotivoRechazo.PROPORCION_INVALIDA, "copper", 9, "tin", 2);
        String texto = FormatoAleacion.describir(invalido);
        assertTrue(texto, texto.contains("Mezcla rechazada (PROPORCION_INVALIDA)"));
        assertTrue(texto, texto.contains("9× Cobre + 2× Estaño"));
        assertTrue(texto, texto.contains("9× Cobre + 1× Estaño"));

        String lista = FormatoAleacion.listarTodas();
        assertTrue(lista.contains("Bronce [bronze]"));
        assertTrue(lista.contains("Latón [brass]"));
        assertTrue(lista.contains("Acero [steel]"));
        assertTrue(lista.contains("950 °C"));
        assertTrue(lista.contains("1,500 °C"));
        assertTrue(lista.contains("1,000 °C"));
    }
}
