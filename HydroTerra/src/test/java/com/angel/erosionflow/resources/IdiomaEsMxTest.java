package com.angel.erosionflow.resources;

import com.google.gson.JsonParser;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.*;

/**
 * H3-F1: el cliente en español de México (es_mx) debe mostrar los mismos
 * textos que es_es. es_mx.json es una copia exacta de es_es.json y ambos se
 * empaquetan en el jar.
 */
public class IdiomaEsMxTest {

    private static final Path LANG = Paths.get("src", "main", "resources", "assets", "erosionflow", "lang");

    @Test
    public void esMxExisteYEsIdenticoAEsEs() throws Exception {
        Path esEs = LANG.resolve("es_es.json");
        Path esMx = LANG.resolve("es_mx.json");
        assertTrue("falta es_es.json", Files.exists(esEs));
        assertTrue("falta es_mx.json", Files.exists(esMx));
        byte[] a = Files.readAllBytes(esEs);
        byte[] b = Files.readAllBytes(esMx);
        assertArrayEquals("es_mx.json debe ser copia exacta de es_es.json", a, b);
        assertTrue("es_mx.json no puede estar vacío", b.length > 100);
    }

    @Test
    public void esMxYEsEsSonJsonValidoConLasMismasClaves() throws Exception {
        var es = JsonParser.parseString(Files.readString(LANG.resolve("es_es.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        var mx = JsonParser.parseString(Files.readString(LANG.resolve("es_mx.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals(es.keySet(), mx.keySet());
        assertTrue("debe traer las traducciones de H1", es.has("item.erosionflow.tin_ingot"));
        assertTrue(es.has("estado.erosionflow.al_rojo"));
    }

    @Test
    public void enUsTieneLasClavesDeEstadoYTooltip() throws Exception {
        var en = JsonParser.parseString(Files.readString(LANG.resolve("en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        for (String estado : new String[]{"frio", "tibio", "caliente", "al_rojo", "fundido"}) {
            assertTrue("falta estado.erosionflow." + estado, en.has("estado.erosionflow." + estado));
        }
        for (String idioma : new String[]{"en_us", "es_es", "es_mx"}) {
            var lang = JsonParser.parseString(Files.readString(LANG.resolve(idioma + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
            for (String clave : new String[]{"tooltip.erosionflow.temperatura",
                    "jade.erosionflow.maquina", "jade.erosionflow.fluido",
                    "estado.erosionflow.frio", "estado.erosionflow.tibio",
                    "estado.erosionflow.caliente", "estado.erosionflow.al_rojo",
                    "estado.erosionflow.fundido"}) {
                assertTrue("falta " + clave + " en " + idioma, lang.has(clave));
                assertFalse("vacío " + clave + " en " + idioma, lang.get(clave).getAsString().isBlank());
            }
        }
        assertEquals("Temperatura: %s °C · %s",
                JsonParser.parseString(Files.readString(LANG.resolve("es_mx.json"), StandardCharsets.UTF_8))
                        .getAsJsonObject().get("tooltip.erosionflow.temperatura").getAsString());
    }
}
