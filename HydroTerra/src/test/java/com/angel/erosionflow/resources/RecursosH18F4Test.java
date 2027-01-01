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
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

/** H18-F4: recursos de caliza, menas con grados, mancha, roca fracturada y cuaderno. */
public class RecursosH18F4Test extends BootstrapTest {
    private static final Path ASSETS = Paths.get("src", "main", "resources", "assets", "erosionflow");
    private static final Path DATA = Paths.get("src", "main", "resources", "data", "erosionflow");

    private static void png32(Path png) throws Exception {
        var img = ImageIO.read(png.toFile());
        assertNotNull("PNG ilegible " + png, img);
        assertEquals(32, img.getWidth());
        assertEquals(32, img.getHeight());
    }

    @Test
    public void bloquesF4ConModelosTexturas32BotinYTraduccion() throws Exception {
        for (String campo : new String[]{"LIMESTONE", "MALACHITE_ORE", "NATIVE_COPPER_ORE",
                "MALACHITE_STAIN", "FRACTURED_ROCK"}) {
            assertNotNull("EFBlocks debe declarar " + campo, EFBlocks.class.getField(campo));
        }
        Set<String> huellas = new HashSet<>();
        for (String id : new String[]{"limestone", "malachite_stain", "fractured_rock"}) {
            assertTrue(Files.exists(ASSETS.resolve("blockstates/" + id + ".json")));
            assertTrue(Files.exists(ASSETS.resolve("models/block/" + id + ".json")));
            assertTrue(Files.exists(ASSETS.resolve("models/item/" + id + ".json")));
            assertTrue(Files.exists(DATA.resolve("loot_tables/blocks/" + id + ".json")));
            Path png = ASSETS.resolve("textures/block/" + id + ".png");
            png32(png);
            assertTrue("textura duplicada " + id,
                    huellas.add(java.util.Base64.getEncoder().encodeToString(Files.readAllBytes(png))));
            for (String lang : new String[]{"en_us", "es_es", "es_mx"}) {
                var obj = JsonParser.parseString(Files.readString(
                        ASSETS.resolve("lang/" + lang + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
                assertTrue("falta block.erosionflow." + id + " en " + lang, obj.has("block.erosionflow." + id));
            }
        }
        for (String base : new String[]{"malachite_ore", "native_copper_ore"}) {
            var state = JsonParser.parseString(Files.readString(
                    ASSETS.resolve("blockstates/" + base + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
            var variants = state.getAsJsonObject("variants");
            for (String g : new String[]{"pobre", "normal", "rico"}) {
                String clave = "grado=" + g;
                assertTrue("falta variante " + clave + " en " + base, variants.has(clave));
                Path png = ASSETS.resolve("textures/block/" + base + "_" + g + ".png");
                png32(png);
                assertTrue("textura de grado duplicada " + base + "_" + g,
                        huellas.add(java.util.Base64.getEncoder().encodeToString(Files.readAllBytes(png))));
            }
            assertTrue(Files.exists(ASSETS.resolve("models/item/" + base + ".json")));
            String loot = Files.readString(DATA.resolve("loot_tables/blocks/" + base + ".json"), StandardCharsets.UTF_8);
            for (String g : new String[]{"pobre", "normal", "rico"}) {
                assertTrue("loot de " + base + " debe nombrar grado " + g, loot.contains("_" + g));
            }
            for (String lang : new String[]{"en_us", "es_es", "es_mx"}) {
                var obj = JsonParser.parseString(Files.readString(
                        ASSETS.resolve("lang/" + lang + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
                assertTrue("falta block.erosionflow." + base + " en " + lang, obj.has("block.erosionflow." + base));
            }
        }
    }

    @Test
    public void cuadernoDeRocasConRecursoYRecetaYTraducciones() throws Exception {
        assertNotNull(EFItems.class.getField("ROCK_NOTEBOOK"));
        assertTrue(Files.exists(ASSETS.resolve("models/item/rock_notebook.json")));
        png32(ASSETS.resolve("textures/item/rock_notebook.png"));
        assertTrue(Files.exists(DATA.resolve("recipes/rock_notebook.json")));
        String receta = Files.readString(DATA.resolve("recipes/rock_notebook.json"), StandardCharsets.UTF_8);
        assertTrue(receta.contains("minecraft:book"));
        assertTrue(receta.contains("minecraft:copper_ingot"));
        assertTrue(receta.contains("erosionflow:rock_notebook"));
        assertTrue("el libro solo se fabrica en mesa (manual)",
                receta.contains("minecraft:crafting_shapeless"));
        for (String lang : new String[]{"en_us", "es_es", "es_mx"}) {
            var obj = JsonParser.parseString(Files.readString(
                    ASSETS.resolve("lang/" + lang + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
            for (String clave : new String[]{"item.erosionflow.rock_notebook", "roca.erosionflow.limestone",
                    "roca.erosionflow.basalt", "roca.erosionflow.granite", "roca.erosionflow.stone",
                    "mineral.erosionflow.malachite", "mineral.erosionflow.native_copper",
                    "mineral.erosionflow.cassiterite", "mensaje.erosionflow.cuaderno_roca",
                    "mensaje.erosionflow.cuaderno_esteril", "mensaje.erosionflow.cuaderno_desconocida"}) {
                assertTrue("falta " + clave + " en " + lang, obj.has(clave));
            }
        }
        String doc = Files.readString(Paths.get("docs/EDAD_DEL_COBRE.md"), StandardCharsets.UTF_8);
        for (String clave : new String[]{"H18-F4", "limestone", "basalt", "granite", "malachite_stain",
                "rock_notebook", "fractured_rock", "cobre vanilla"}) {
            assertTrue("docs F4 debe mencionar " + clave, doc.contains(clave));
        }
        String cadena = Files.readString(Paths.get("docs/chains/edad_cobre.md"), StandardCharsets.UTF_8);
        assertTrue(cadena.contains("rock_notebook"));
        assertTrue(cadena.contains("malachite_ore"));
        // etiquetas de herramienta
        String pick = Files.readString(Paths.get("src/main/resources/data/minecraft/tags/blocks/mineable/pickaxe.json"), StandardCharsets.UTF_8);
        for (String id : new String[]{"limestone", "malachite_ore", "native_copper_ore", "fractured_rock"}) {
            assertTrue("falta " + id + " en mineable/pickaxe", pick.contains("erosionflow:" + id));
        }
        Path needs = Paths.get("src/main/resources/data/minecraft/tags/blocks/needs_stone_tool.json");
        assertTrue(Files.exists(needs));
        String n = Files.readString(needs, StandardCharsets.UTF_8);
        assertTrue(n.contains("erosionflow:malachite_ore"));
        assertTrue(n.contains("erosionflow:native_copper_ore"));
    }
}
