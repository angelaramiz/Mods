package com.angel.erosionflow.resources;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.blocks.EFBlocks;
import com.angel.erosionflow.registry.EFBlockEntities;
import com.angel.erosionflow.registry.EFItems;
import com.google.gson.JsonParser;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.*;

/** H18-F5: recursos del marco de cobre, controlador y remaches. */
public class RecursosH18F5Test extends BootstrapTest {
    private static final Path ASSETS = Paths.get("src", "main", "resources", "assets", "erosionflow");
    private static final Path DATA = Paths.get("src", "main", "resources", "data", "erosionflow");

    private static void png32(String rel) throws Exception {
        Path png = ASSETS.resolve(rel);
        var img = ImageIO.read(png.toFile());
        assertNotNull("PNG ilegible " + png, img);
        assertEquals(32, img.getWidth());
        assertEquals(32, img.getHeight());
    }

    @Test
    public void marcoYControladorConModelosTexturas32BotinYTraduccion() throws Exception {
        assertNotNull(EFBlocks.class.getField("COPPER_FRAME"));
        assertNotNull(EFBlocks.class.getField("FRAME_CONTROLLER"));
        assertNotNull(EFBlockEntities.class.getField("FRAME_CONTROLLER"));
        png32("textures/block/copper_frame.png");
        png32("textures/block/frame_controller.png");
        png32("textures/block/frame_controller_valido.png");
        for (String id : new String[]{"copper_frame", "frame_controller"}) {
            assertTrue(Files.exists(ASSETS.resolve("blockstates/" + id + ".json")));
            assertTrue(Files.exists(ASSETS.resolve("models/item/" + id + ".json")));
            assertTrue(Files.exists(DATA.resolve("loot_tables/blocks/" + id + ".json")));
        }
        String state = Files.readString(ASSETS.resolve("blockstates/frame_controller.json"), StandardCharsets.UTF_8);
        assertTrue(state.contains("valido=false"));
        assertTrue(state.contains("valido=true"));
        for (String lang : new String[]{"en_us", "es_es", "es_mx"}) {
            var obj = JsonParser.parseString(Files.readString(
                    ASSETS.resolve("lang/" + lang + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
            for (String clave : new String[]{"block.erosionflow.copper_frame", "block.erosionflow.frame_controller",
                    "item.erosionflow.copper_rivet", "tooltip.erosionflow.marco_limites",
                    "tooltip.erosionflow.marco_funde", "mensaje.erosionflow.marco_valido",
                    "mensaje.erosionflow.marco_invalido", "mensaje.erosionflow.marco_bloqueado",
                    "motivo.erosionflow.altura", "motivo.erosionflow.carga",
                    "motivo.erosionflow.temperatura", "motivo.erosionflow.sin_marcos",
                    "jade.erosionflow.marco_valido", "jade.erosionflow.marco_invalido",
                    "jade.erosionflow.marco_limites", "tier.erosionflow.cobre"}) {
                assertTrue("falta " + clave + " en " + lang, obj.has(clave));
                assertFalse(obj.get(clave).getAsString().isBlank());
            }
        }
    }

    @Test
    public void remacheYRecetasDocumentadas() throws Exception {
        assertNotNull(EFItems.class.getField("COPPER_RIVET"));
        assertTrue(Files.exists(ASSETS.resolve("models/item/copper_rivet.json")));
        png32("textures/item/copper_rivet.png");
        for (String r : new String[]{"copper_rivet", "copper_frame", "frame_controller"}) {
            assertTrue("falta receta " + r, Files.exists(DATA.resolve("recipes/" + r + ".json")));
        }
        String frame = Files.readString(DATA.resolve("recipes/copper_frame.json"), StandardCharsets.UTF_8);
        assertTrue(frame.contains("copper_bar"));
        assertTrue(frame.contains("copper_rivet"));
        assertTrue(frame.contains("copper_frame"));
        assertFalse(frame.contains("malachite") || frame.contains("native_copper"));
        String docs = Files.readString(Paths.get("docs/EDAD_DEL_COBRE.md"), StandardCharsets.UTF_8);
        for (String clave : new String[]{"H18-F5", "copper_frame", "copper_rivet", "frame_controller",
                "10", "64", "300", "576", "1,085", "Jade", "tier más bajo"}) {
            assertTrue("docs F5 debe mencionar " + clave, docs.contains(clave));
        }
        String cadena = Files.readString(Paths.get("docs/chains/edad_cobre.md"), StandardCharsets.UTF_8);
        assertTrue(cadena.contains("copper_frame"));
        assertTrue(cadena.contains("copper_rivet"));
        assertTrue(cadena.contains("frame_controller"));
        String pick = Files.readString(Paths.get("src/main/resources/data/minecraft/tags/blocks/mineable/pickaxe.json"), StandardCharsets.UTF_8);
        assertTrue(pick.contains("erosionflow:copper_frame"));
        assertTrue(pick.contains("erosionflow:frame_controller"));
    }
}
