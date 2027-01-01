package com.angel.erosionflow.materiales;

import com.google.gson.JsonObject;
import org.junit.After;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.Assert.*;

/**
 * H1-F4: carga de la tabla desde datapack. Cubre valores predeterminados,
 * sobrescritura de un material, alta de un material nuevo, datos inválidos
 * (con error claro y conservación de un valor válido) y recarga.
 */
public class CargadorMaterialesTest {

    private static final Path DIR = Paths.get("src", "main", "resources",
            "data", "erosionflow", "materiales");

    @After
    public void restaurarTabla() {
        Materiales.reiniciarActiva();
    }

    private static Map<String, String> porDefectoDesdeDisco() throws IOException {
        Map<String, String> recursos = new TreeMap<>();
        try (Stream<Path> archivos = Files.list(DIR)) {
            for (Path p : archivos.toList()) {
                if (!p.toString().endsWith(".json")) continue;
                recursos.put("erosionflow:materiales/" + p.getFileName(),
                        Files.readString(p, StandardCharsets.UTF_8));
            }
        }
        return recursos;
    }

    private static String ironCon(String campo, Object valor) {
        JsonObject o = CargadorMateriales.aJson(Materiales.porDefecto().get("iron"));
        if (valor == null) {
            o.remove(campo);
        } else if (valor instanceof Number n) {
            o.addProperty(campo, n);
        } else if (valor instanceof Boolean b) {
            o.addProperty(campo, b);
        } else {
            o.addProperty(campo, String.valueOf(valor));
        }
        return o.toString();
    }

    private static String materialNuevo(String id, String nombre, double fusion, double max,
                                        double cp, double k, double dureza, String tipo) {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("nombre", nombre);
        o.addProperty("puntoFusionC", fusion);
        o.addProperty("puntoFusionMaxC", max);
        o.addProperty("capacidadCalorifica", cp);
        o.addProperty("conduccionTermica", k);
        o.addProperty("dureza", dureza);
        o.addProperty("tipo", tipo);
        o.addProperty("refractario", false);
        o.addProperty("aislante", false);
        o.addProperty("notas", "material de prueba");
        return o.toString();
    }

    @Test
    public void derivacionDeIdDesdeElRecurso() {
        assertEquals("iron", CargadorMateriales.idDesdeRecurso("erosionflow:materiales/iron.json"));
        assertEquals("iron", CargadorMateriales.idDesdeRecurso("erosionflow:iron"));
        assertEquals("iron", CargadorMateriales.idDesdeRecurso("iron.json"));
        assertEquals("iron", CargadorMateriales.idDesdeRecurso("iron"));
        assertEquals("", CargadorMateriales.idDesdeRecurso(null));
    }

    @Test
    public void cargaDeValoresPredeterminadosDesdeElDatapack() throws IOException {
        Map<String, String> recursos = porDefectoDesdeDisco();
        assertEquals("el jar trae un JSON por cada material por defecto", 16, recursos.size());
        CargadorMateriales.Resultado r =
                CargadorMateriales.cargar(Materiales.tablaPorDefecto(), recursos);
        assertTrue("sin errores: " + r.errores(), r.sinErrores());
        assertEquals(16, r.totalRecursos());
        assertEquals(16, r.aplicados());
        assertEquals(0, r.rechazados());
        assertEquals("los JSON por defecto reproducen la tabla base",
                Materiales.tablaPorDefecto(), r.tabla());
        assertEquals(1538.0, r.tabla().porId("iron").orElseThrow().fusionC(), 0.0);
        assertEquals(232.0, r.tabla().porId("tin").orElseThrow().fusionC(), 0.0);
        assertEquals(1370.0, r.tabla().porId("steel").orElseThrow().fusionC(), 0.0);
        assertEquals(1510.0, r.tabla().porId("steel").orElseThrow().fusionMaxC(), 0.0);
    }

    @Test
    public void sobrescrituraDeUnMaterialExistente() {
        String iron = ironCon("puntoFusionC", 1666.0)
                .replace("\"puntoFusionMaxC\":1538.0", "\"puntoFusionMaxC\":1666.0")
                .replace("\"nombre\":\"Hierro\"", "\"nombre\":\"Hierro ajustado\"");
        CargadorMateriales.Resultado r = CargadorMateriales.cargar(
                Materiales.tablaPorDefecto(),
                Map.of("erosionflow:materiales/iron.json", iron));
        assertTrue(r.sinErrores());
        assertEquals(1, r.aplicados());
        assertEquals(16, r.tabla().tamano());
        Material nuevo = r.tabla().porId("iron").orElseThrow();
        assertEquals(1666.0, nuevo.fusionC(), 0.0);
        assertEquals(1666.0, nuevo.fusionMaxC(), 0.0);
        assertEquals("Hierro ajustado", nuevo.nombre());
        // Resto de propiedades y materiales intactos; ni la base ni la tabla activa mutan.
        assertEquals(0.449, nuevo.capacidadCalorifica(), 0.0);
        assertEquals(232.0, r.tabla().porId("tin").orElseThrow().fusionC(), 0.0);
        assertEquals(1538.0, Materiales.porDefecto().get("iron").fusionC(), 0.0);
        assertEquals(1538.0, Materiales.tablaActiva().porId("iron").orElseThrow().fusionC(), 0.0);
    }

    @Test
    public void altaDeUnMaterialNuevo() {
        String titanio = materialNuevo("titanium", "Titanio", 1668, 1668,
                0.523, 21.9, 6.0, "METAL_ELABORADO");
        CargadorMateriales.Resultado r = CargadorMateriales.cargar(
                Materiales.tablaPorDefecto(),
                Map.of("erosionflow:materiales/titanium.json", titanio));
        assertTrue("sin errores: " + r.errores(), r.sinErrores());
        assertEquals(1, r.aplicados());
        assertEquals(17, r.tabla().tamano());
        Material t = r.tabla().porId("titanium").orElseThrow();
        assertEquals("Titanio", t.nombre());
        assertEquals(1668.0, t.fusionC(), 0.0);
        assertEquals(21.9, t.conduccionTermica(), 0.0);
        assertEquals(TipoMaterial.METAL_ELABORADO, t.tipo());
        // La tabla base no se modifica (inmutabilidad).
        assertEquals(16, Materiales.porDefecto().size());
        assertFalse(Materiales.porDefecto().containsKey("titanium"));
        // Tras aplicar la carga, la consulta del juego lo encuentra por id.
        Materiales.reemplazarActiva(r.tabla());
        assertEquals("Titanio", Materiales.porId("titanium").orElseThrow().nombre());
        assertTrue(FormatoMaterial.describir(Materiales.porId("titanium").orElseThrow())
                .contains("1,668 °C"));
    }

    @Test
    public void datosInvalidosMuestranErrorYConservanUnValorValido() {
        // 1) Sobrescritura inválida de hierro: se conserva el 1,538 °C por defecto.
        Map<String, String> casos = new LinkedHashMap<>();
        casos.put("punto de fusión negativo", ironCon("puntoFusionC", -5.0));
        casos.put("punto de fusión no numérico", ironCon("puntoFusionC", "mucho"));
        casos.put("máximo menor que mínimo", ironCon("puntoFusionMaxC", 100.0));
        casos.put("capacidad calorífica cero", ironCon("capacidadCalorifica", 0.0));
        casos.put("conducción negativa", ironCon("conduccionTermica", -1.0));
        casos.put("dureza fuera de Mohs", ironCon("dureza", 11.0));
        casos.put("tipo desconocido", ironCon("tipo", "MAGICO"));
        casos.put("campo obligatorio ausente", ironCon("dureza", null));
        casos.put("booleano con texto", ironCon("refractario", "si"));
        casos.put("id que no coincide con el fichero", ironCon("id", "oro"));

        for (Map.Entry<String, String> caso : casos.entrySet()) {
            CargadorMateriales.Resultado r = CargadorMateriales.cargar(
                    Materiales.tablaPorDefecto(),
                    Map.of("erosionflow:materiales/iron.json", caso.getValue()));
            assertEquals(caso.getKey() + ": debe haber un error", 1, r.errores().size());
            assertFalse(caso.getKey() + ": error vacío", r.errores().get(0).isBlank());
            assertTrue(caso.getKey() + ": el error debe nombrar el fichero: " + r.errores().get(0),
                    r.errores().get(0).contains("iron.json"));
            assertEquals(caso.getKey(), 0, r.aplicados());
            assertEquals(caso.getKey(), 1, r.rechazados());
            assertEquals(caso.getKey() + ": la tabla conserva el tamaño", 16, r.tabla().tamano());
            Material iron = r.tabla().porId("iron").orElseThrow();
            assertEquals(caso.getKey() + ": se conserva el valor válido",
                    1538.0, iron.fusionC(), 0.0);
            assertEquals(caso.getKey() + ": el nombre válido se conserva", "Hierro", iron.nombre());
            assertNull(caso.getKey(), Materiales.motivoInvalido(iron));
        }
    }

    @Test
    public void jsonRotoYAltaInvalidaNoTumbanLaCarga() {
        Map<String, String> recursos = new LinkedHashMap<>();
        recursos.put("erosionflow:materiales/iron.json", "{ esto no es json ");
        recursos.put("erosionflow:materiales/nuevo_malo.json",
                materialNuevo("nuevo_malo", "Malo", -1, -1, 0.5, 10, 2, "METAL_ELABORADO"));
        recursos.put("erosionflow:materiales/otro_malo.json",
                materialNuevo("otro_malo", "Otro", 500, 500, 0.5, 10, 2, "NO_EXISTE"));
        recursos.put("erosionflow:materiales/raiz.json", "[1,2,3]");
        // Una sobrescritura válida en la misma carga sí se aplica.
        recursos.put("erosionflow:materiales/tin.json", ironCon("nombre", "x")
                .replace("\"id\":\"iron\"", "\"id\":\"tin\""));

        CargadorMateriales.Resultado r =
                CargadorMateriales.cargar(Materiales.tablaPorDefecto(), recursos);
        assertEquals(4, r.errores().size());
        assertEquals(4, r.rechazados());
        assertEquals(1, r.aplicados());
        assertEquals(16, r.tabla().tamano());
        assertEquals(1538.0, r.tabla().porId("iron").orElseThrow().fusionC(), 0.0);
        assertTrue(r.tabla().porId("nuevo_malo").isEmpty());
        assertTrue(r.tabla().porId("otro_malo").isEmpty());
        assertEquals("x", r.tabla().porId("tin").orElseThrow().nombre());
        for (Material m : r.tabla().todos()) {
            assertNull("ningún material inválido entra en la tabla: " + m.id(),
                    Materiales.motivoInvalido(m));
        }
        boolean mencionaJsonRoto = r.errores().stream().anyMatch(e -> e.contains("iron.json")
                && e.toLowerCase().contains("json"));
        assertTrue("el error de JSON roto debe ser claro: " + r.errores(), mencionaJsonRoto);
        boolean mencionaTipo = r.errores().stream().anyMatch(e -> e.contains("tipo inválido"));
        assertTrue("el error de tipo debe ser claro: " + r.errores(), mencionaTipo);
    }

    @Test
    public void recargaDevuelveLosDatosNuevosSinRecompilar() {
        // Estado inicial: tabla por defecto activa.
        Materiales.reiniciarActiva();
        assertEquals(1538.0, Materiales.porId("hierro").orElseThrow().fusionC(), 0.0);

        // 1) Carga de un datapack que sobrescribe hierro y añade un material nuevo.
        String iron = ironCon("puntoFusionC", 1666.0)
                .replace("\"puntoFusionMaxC\":1538.0", "\"puntoFusionMaxC\":1666.0");
        String titanio = materialNuevo("titanium", "Titanio", 1668, 1668,
                0.523, 21.9, 6.0, "METAL_ELABORADO");
        Map<String, String> conDatapack = new LinkedHashMap<>(Map.of(
                "erosionflow:materiales/iron.json", iron,
                "erosionflow:materiales/titanium.json", titanio));
        CargadorMateriales.Resultado r1 =
                CargadorMateriales.cargar(Materiales.tablaPorDefecto(), conDatapack);
        assertTrue(r1.sinErrores());
        Materiales.reemplazarActiva(r1.tabla());

        // Las consultas del juego devuelven los datos nuevos sin recompilar.
        assertEquals(1666.0, Materiales.porId("hierro").orElseThrow().fusionC(), 0.0);
        assertTrue(FormatoMaterial.describir(Materiales.porId("iron").orElseThrow())
                .contains("1,666 °C"));
        assertEquals(17, Materiales.tablaActiva().tamano());
        assertTrue(Materiales.porId("titanium").isPresent());

        // 2) /reload con el datapack retirado: vuelven los valores por defecto.
        CargadorMateriales.Resultado r2 =
                CargadorMateriales.cargar(Materiales.tablaPorDefecto(), Map.of());
        assertTrue(r2.sinErrores());
        Materiales.reemplazarActiva(r2.tabla());
        assertEquals(1538.0, Materiales.porId("hierro").orElseThrow().fusionC(), 0.0);
        assertEquals(16, Materiales.tablaActiva().tamano());
        assertTrue(Materiales.porId("titanium").isEmpty());

        // 3) /reload con el datapack de nuevo: otra vez los datos nuevos.
        CargadorMateriales.Resultado r3 =
                CargadorMateriales.cargar(Materiales.tablaPorDefecto(), conDatapack);
        Materiales.reemplazarActiva(r3.tabla());
        assertEquals(1666.0, Materiales.porId("hierro").orElseThrow().fusionC(), 0.0);
        assertTrue(Materiales.porId("titanium").isPresent());

        // 4) Un fichero inválido en la recarga no rompe ni pierde el valor válido.
        CargadorMateriales.Resultado r4 = CargadorMateriales.cargar(
                Materiales.tablaPorDefecto(),
                Map.of("erosionflow:materiales/iron.json", ironCon("puntoFusionC", -99.0)));
        Materiales.reemplazarActiva(r4.tabla());
        assertEquals(1, r4.errores().size());
        assertEquals(1538.0, Materiales.porId("hierro").orElseThrow().fusionC(), 0.0);
    }

    @Test
    public void serializacionRoundtripParaSincronizarConElCliente() {
        String json = CargadorMateriales.serializar(Materiales.tablaPorDefecto());
        Optional<TablaMateriales> vuelta = CargadorMateriales.deserializar(json);
        assertTrue(vuelta.isPresent());
        assertEquals(Materiales.tablaPorDefecto(), vuelta.get());
        assertEquals(1538.0, vuelta.get().porId("iron").orElseThrow().fusionC(), 0.0);
        assertEquals("Hierro", vuelta.get().porId("iron").orElseThrow().nombre());
        assertTrue(CargadorMateriales.deserializar("{roto").isEmpty());
        assertTrue(CargadorMateriales.deserializar("{\"iron\":{\"nombre\":\"sin campos\"}}").isEmpty());
        assertTrue(CargadorMateriales.deserializar("[]").isEmpty());
        assertTrue(CargadorMateriales.deserializar(null).isEmpty());
    }

    @Test
    public void cargarSinRecursosConservaLaBase() {
        CargadorMateriales.Resultado r =
                CargadorMateriales.cargar(Materiales.tablaPorDefecto(), Map.of());
        assertTrue(r.sinErrores());
        assertEquals(0, r.totalRecursos());
        assertEquals(Materiales.tablaPorDefecto(), r.tabla());
        CargadorMateriales.Resultado rNull =
                CargadorMateriales.cargar(Materiales.tablaPorDefecto(), null);
        assertTrue(rNull.sinErrores());
        assertEquals(Materiales.tablaPorDefecto(), rNull.tabla());
    }
}
