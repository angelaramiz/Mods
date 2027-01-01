package com.angel.erosionflow.resources;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.blocks.EFBlocks;
import com.angel.erosionflow.registry.EFItems;
import com.google.gson.JsonParser;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.*;

/** H18-F1: recursos de pila de carbonización, horno de arcilla y minerales con grado. */
public class RecursosH18F1Test extends BootstrapTest {
    private static final Path ASSETS = Paths.get("src", "main", "resources", "assets", "erosionflow");
    private static final Path DATA = Paths.get("src", "main", "resources", "data", "erosionflow");

    @Test
    public void bloquesF1ConModeloTextura32BotinYTraduccion() throws Exception {
        assertNotNull("EFBlocks debe declarar CARBONIZATION_PILE", EFBlocks.class.getField("CARBONIZATION_PILE"));
        assertNotNull("EFBlocks debe declarar CLAY_KILN", EFBlocks.class.getField("CLAY_KILN"));
        var en = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        for (String id : new String[]{"carbonization_pile", "clay_kiln"}) {
            assertTrue("falta blockstate " + id, Files.exists(ASSETS.resolve("blockstates/" + id + ".json")));
            assertTrue("falta modelo item " + id, Files.exists(ASSETS.resolve("models/item/" + id + ".json")));
            assertTrue("falta loot " + id, Files.exists(DATA.resolve("loot_tables/blocks/" + id + ".json")));
            for (int i = 0; i < 3; i++) {
                Path png = ASSETS.resolve("textures/block/" + id + "_" + i + ".png");
                var img = ImageIO.read(png.toFile());
                assertNotNull(png.toString(), img);
                assertEquals(32, img.getWidth());
                assertEquals(32, img.getHeight());
                assertTrue("falta modelo bloque " + id + "_" + i,
                        Files.exists(ASSETS.resolve("models/block/" + id + "_" + i + ".json")));
            }
            for (String lang : new String[]{"en_us", "es_es", "es_mx"}) {
                var obj = JsonParser.parseString(Files.readString(
                        ASSETS.resolve("lang/" + lang + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
                assertTrue("falta block.erosionflow." + id + " en " + lang, obj.has("block.erosionflow." + id));
            }
        }
    }

    @Test
    public void mineralesF1TienenModeloTextura32YTraduccion() throws Exception {
        for (String campo : new String[]{"NATIVE_COPPER_POBRE", "NATIVE_COPPER_NORMAL", "NATIVE_COPPER_RICO",
                "MALACHITE_POBRE", "MALACHITE_NORMAL", "MALACHITE_RICO"}) {
            assertNotNull(EFItems.class.getField(campo));
        }
        for (String id : new String[]{"native_copper_pobre", "native_copper_normal", "native_copper_rico",
                "malachite_pobre", "malachite_normal", "malachite_rico"}) {
            assertTrue(Files.exists(ASSETS.resolve("models/item/" + id + ".json")));
            var img = ImageIO.read(ASSETS.resolve("textures/item/" + id + ".png").toFile());
            assertEquals(32, img.getWidth());
            assertEquals(32, img.getHeight());
            for (String lang : new String[]{"en_us", "es_es", "es_mx"}) {
                var obj = JsonParser.parseString(Files.readString(
                        ASSETS.resolve("lang/" + lang + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
                assertTrue("falta item.erosionflow." + id + " en " + lang, obj.has("item.erosionflow." + id));
            }
        }
    }

    @Test
    public void recetasYDocsF1() throws Exception {
        assertTrue(Files.exists(DATA.resolve("recipes/carbonization_pile.json")));
        assertTrue(Files.exists(DATA.resolve("recipes/clay_kiln.json")));
        String docs = Files.readString(Paths.get("docs/EDAD_DEL_COBRE.md"), StandardCharsets.UTF_8);
        for (String clave : new String[]{"H18-F1", "carbonization_pile", "clay_kiln", "H7", "H2", "1,085"}) {
            assertTrue("docs/EDAD_DEL_COBRE.md debe mencionar " + clave, docs.contains(clave));
        }
        String cadena = Files.readString(Paths.get("docs/chains/edad_cobre.md"), StandardCharsets.UTF_8);
        assertTrue(cadena.contains("carbonization_pile"));
        assertTrue(cadena.contains("clay_kiln"));
        // claves de comando/era traducibles en los tres idiomas
        for (String lang : new String[]{"en_us", "es_es", "es_mx"}) {
            var obj = JsonParser.parseString(Files.readString(
                    ASSETS.resolve("lang/" + lang + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
            for (String clave : new String[]{"comando.erosionflow.era", "comando.erosionflow.era_fijada",
                    "era.erosionflow.cobre", "mensaje.erosionflow.era_desbloqueada"}) {
                assertTrue("falta " + clave + " en " + lang, obj.has(clave));
            }
        }
    }
}
