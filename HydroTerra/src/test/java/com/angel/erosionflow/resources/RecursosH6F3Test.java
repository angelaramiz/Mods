package com.angel.erosionflow.resources;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.blocks.EFBlocks;
import com.google.gson.JsonParser;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.*;

/** H6-F3: recursos de chimeneas/filtros, recetas con steel y documentación. */
public class RecursosH6F3Test extends BootstrapTest {
    private static final Path ASSETS = Paths.get("src", "main", "resources", "assets", "erosionflow");
    private static final Path DATA = Paths.get("src", "main", "resources", "data", "erosionflow");
    private static final String[] BLOQUES = {
            "chimney_brick", "chimney_fire_clay", "chimney_silica", "chimney_magnesia",
            "filter_ash", "filter_sulfur"};

    @Test
    public void bloquesConModeloTextura32LootYTraduccion() throws Exception {
        for (String campo : new String[]{"CHIMNEY_BRICK", "CHIMNEY_FIRE_CLAY", "CHIMNEY_SILICA",
                "CHIMNEY_MAGNESIA", "FILTER_ASH", "FILTER_SULFUR"}) {
            assertNotNull("EFBlocks debe declarar " + campo, EFBlocks.class.getField(campo));
        }
        for (String id : BLOQUES) {
            assertTrue(ASSETS.resolve("models/block/" + id + ".json").toFile().exists());
            assertTrue(ASSETS.resolve("blockstates/" + id + ".json").toFile().exists());
            assertTrue(DATA.resolve("loot_tables/blocks/" + id + ".json").toFile().exists());
            var img = ImageIO.read(ASSETS.resolve("textures/block/" + id + ".png").toFile());
            assertEquals(32, img.getWidth());
            assertEquals(32, img.getHeight());
            for (String lang : new String[]{"en_us", "es_es", "es_mx"}) {
                var obj = JsonParser.parseString(Files.readString(
                        ASSETS.resolve("lang/" + lang + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
                assertTrue("falta block.erosionflow." + id + " en " + lang,
                        obj.has("block.erosionflow." + id));
            }
        }
    }

    @Test
    public void recetas_segunEra() throws Exception {
        var ladrillo = JsonParser.parseString(Files.readString(DATA.resolve("recipes/chimney_brick.json"),
                StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals("minecraft:brick", ladrillo.getAsJsonObject("key").getAsJsonObject("B")
                .get("item").getAsString());
        for (String[] par : new String[][]{{"chimney_fire_clay", "fire_clay_bricks"},
                {"chimney_silica", "silica_bricks"}, {"chimney_magnesia", "magnesia_bricks"}}) {
            var r = JsonParser.parseString(Files.readString(DATA.resolve("recipes/" + par[0] + ".json"),
                    StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("erosionflow:" + par[1], r.getAsJsonObject("key").getAsJsonObject("B")
                    .get("item").getAsString());
        }
        for (String f : new String[]{"filter_ash", "filter_sulfur"}) {
            String txt = Files.readString(DATA.resolve("recipes/" + f + ".json"), StandardCharsets.UTF_8);
            assertTrue("el filtro " + f + " debe exigir acero", txt.contains("erosionflow:steel_"));
        }
        String docs = Files.readString(Paths.get("docs/chains/contaminacion.md"), StandardCharsets.UTF_8);
        for (String n : new String[]{"chimney_brick", "chimney_fire_clay", "chimney_silica",
                "chimney_magnesia", "filter_ash", "filter_sulfur"}) {
            assertTrue("receta sin documentar en docs/chains/contaminacion.md: " + n, docs.contains(n));
        }
    }
}
