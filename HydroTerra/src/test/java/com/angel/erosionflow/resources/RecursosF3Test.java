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

/** H3-F3: recursos de los 3 ladrillos refractarios y el fuelle. */
public class RecursosF3Test extends BootstrapTest {

    private static final Path ASSETS = Paths.get("src", "main", "resources", "assets", "erosionflow");
    private static final Path DATA = Paths.get("src", "main", "resources", "data", "erosionflow");
    private static final String[] BLOQUES = {
            "fire_clay_bricks", "silica_bricks", "magnesia_bricks", "bellows"
    };

    @Test
    public void bloquesRegistradosConModeloTextura32LootYTraduccion() throws Exception {
        for (String campo : new String[]{"FIRE_CLAY_BRICKS", "SILICA_BRICKS",
                "MAGNESIA_BRICKS", "BELLOWS"}) {
            assertNotNull("EFBlocks debe declarar " + campo,
                    EFBlocks.class.getField(campo));
        }
        var en = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        for (String id : BLOQUES) {
            Path model = ASSETS.resolve("models/block/" + id + ".json");
            assertTrue("falta modelo " + id, Files.exists(model));
            Path state = ASSETS.resolve("blockstates/" + id + ".json");
            assertTrue("falta blockstate " + id, Files.exists(state));
            Path loot = DATA.resolve("loot_tables/blocks/" + id + ".json");
            assertTrue("falta loot " + id, Files.exists(loot));
            Path png = ASSETS.resolve("textures/block/" + id + ".png");
            var img = ImageIO.read(png.toFile());
            assertNotNull(png.toString(), img);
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
    public void fuelleTieneRecetaYLosLadrillosSonSoloCreativos() throws Exception {
        assertTrue(Files.exists(DATA.resolve("recipes/bellows.json")));
        for (String id : new String[]{"fire_clay_bricks", "silica_bricks", "magnesia_bricks"}) {
            assertFalse("los ladrillos refractarios no deben tener receta de supervivencia en H3: " + id,
                    Files.exists(DATA.resolve("recipes/" + id + ".json")));
        }
        String docs = Files.readString(Paths.get("docs/chains/temperatura.md"), StandardCharsets.UTF_8);
        assertTrue(docs.contains("bellows"));
        assertTrue(docs.contains("fire_clay_bricks"));
        assertTrue(docs.contains("silica_bricks"));
        assertTrue(docs.contains("magnesia_bricks"));
    }
}
