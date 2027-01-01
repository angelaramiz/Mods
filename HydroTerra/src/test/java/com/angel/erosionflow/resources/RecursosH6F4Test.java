package com.angel.erosionflow.resources;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.registry.EFItems;
import com.google.gson.JsonParser;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.*;

/** H6-F4: recursos de la máscara y claves de tooltip. */
public class RecursosH6F4Test extends BootstrapTest {
    private static final Path ASSETS = Paths.get("src", "main", "resources", "assets", "erosionflow");
    private static final Path DATA = Paths.get("src", "main", "resources", "data", "erosionflow");

    @Test
    public void mascaraConModeloTextura32TraduccionYTooltip() throws Exception {
        assertNotNull("EFItems debe declarar MASK", EFItems.class.getField("MASK"));
        assertTrue(ASSETS.resolve("models/item/mask.json").toFile().exists());
        var img = ImageIO.read(ASSETS.resolve("textures/item/mask.png").toFile());
        assertEquals(32, img.getWidth());
        assertEquals(32, img.getHeight());
        for (String lang : new String[]{"en_us", "es_es", "es_mx"}) {
            var obj = JsonParser.parseString(Files.readString(
                    ASSETS.resolve("lang/" + lang + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
            for (String key : new String[]{"item.erosionflow.mask", "tooltip.erosionflow.mask",
                    "tooltip.erosionflow.mask_hint"}) {
                assertTrue("falta " + key + " en " + lang, obj.has(key));
                assertFalse(obj.get(key).getAsString().isBlank());
            }
        }
        var es = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/es_es.json"),
                StandardCharsets.UTF_8)).getAsJsonObject();
        assertTrue(es.get("tooltip.erosionflow.mask").getAsString().toLowerCase().contains("contaminado"));
    }

    @Test
    public void recetaMascaraConCarbonYCueroDocumentada() throws Exception {
        String receta = Files.readString(DATA.resolve("recipes/mask.json"), StandardCharsets.UTF_8);
        assertTrue(receta.contains("minecraft:leather"));
        assertTrue(receta.contains("minecraft:charcoal"));
        assertTrue(receta.contains("erosionflow:mask"));
        String docs = Files.readString(Paths.get("docs/chains/contaminacion.md"), StandardCharsets.UTF_8);
        assertTrue(docs.contains("`mask`"));
        String motor = Files.readString(Paths.get("docs/CONTAMINACION.md"), StandardCharsets.UTF_8);
        assertTrue(motor.contains("H6-F4"));
    }
}
