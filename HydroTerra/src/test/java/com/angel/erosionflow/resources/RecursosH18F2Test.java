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

/** H18-F2: recursos de molde de barra, piedra de afilar, barra y herramientas. */
public class RecursosH18F2Test extends BootstrapTest {
    private static final Path ASSETS = Paths.get("src", "main", "resources", "assets", "erosionflow");
    private static final Path DATA = Paths.get("src", "main", "resources", "data", "erosionflow");

    @Test
    public void bloquesF2ConModeloTextura32BotinYTraduccion() throws Exception {
        assertNotNull(EFBlocks.class.getField("MOLD_BAR"));
        assertNotNull(EFBlocks.class.getField("WHETSTONE"));
        for (String id : new String[]{"mold_bar", "whetstone"}) {
            assertTrue(Files.exists(ASSETS.resolve("blockstates/" + id + ".json")));
            assertTrue(Files.exists(ASSETS.resolve("models/block/" + id + ".json")));
            assertTrue(Files.exists(ASSETS.resolve("models/item/" + id + ".json")));
            assertTrue(Files.exists(DATA.resolve("loot_tables/blocks/" + id + ".json")));
            var img = ImageIO.read(ASSETS.resolve("textures/block/" + id + ".png").toFile());
            assertEquals(32, img.getWidth());
            assertEquals(32, img.getHeight());
            for (String lang : new String[]{"en_us", "es_es", "es_mx"}) {
                var obj = JsonParser.parseString(Files.readString(
                        ASSETS.resolve("lang/" + lang + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
                assertTrue("falta block.erosionflow." + id + " en " + lang, obj.has("block.erosionflow." + id));
            }
        }
    }

    @Test
    public void itemsF2ConModeloTextura32YTraduccion() throws Exception {
        String[] ids = {"copper_bar", "copper_pickaxe", "copper_axe", "copper_shovel", "copper_hoe",
                "copper_hammer", "bronze_pickaxe", "bronze_axe", "bronze_shovel", "bronze_hoe",
                "bronze_hammer"};
        for (String campo : new String[]{"COPPER_BAR", "COPPER_PICKAXE", "COPPER_AXE", "COPPER_SHOVEL",
                "COPPER_HOE", "COPPER_HAMMER", "BRONZE_PICKAXE", "BRONZE_AXE", "BRONZE_SHOVEL",
                "BRONZE_HOE", "BRONZE_HAMMER"}) {
            assertNotNull(EFItems.class.getField(campo));
        }
        for (String id : ids) {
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
    public void recetasYTodoManualDocumentado() throws Exception {
        for (String r : new String[]{"mold_bar", "whetstone", "copper_pickaxe", "copper_axe",
                "copper_shovel", "copper_hoe", "copper_hammer"}) {
            assertTrue("falta receta " + r, Files.exists(DATA.resolve("recipes/" + r + ".json")));
        }
        String docs = Files.readString(Paths.get("docs/EDAD_DEL_COBRE.md"), StandardCharsets.UTF_8);
        for (String clave : new String[]{"H18-F2", "mold_bar", "whetstone", "564–879", "solo fabricación manual",
                "bronce", "filo"}) {
            assertTrue("docs F2 debe mencionar " + clave, docs.toLowerCase().contains(clave.toLowerCase()));
        }
        String cadena = Files.readString(Paths.get("docs/chains/edad_cobre.md"), StandardCharsets.UTF_8);
        assertTrue(cadena.contains("mold_bar"));
        assertTrue(cadena.contains("whetstone"));
        assertTrue(cadena.contains("copper_pickaxe"));
        for (String lang : new String[]{"en_us", "es_es", "es_mx"}) {
            var obj = JsonParser.parseString(Files.readString(
                    ASSETS.resolve("lang/" + lang + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
            for (String clave : new String[]{"tooltip.erosionflow.herramienta",
                    "mensaje.erosionflow.afilado", "mensaje.erosionflow.afilar_ya"}) {
                assertTrue("falta " + clave + " en " + lang, obj.has(clave));
            }
        }
    }
}
