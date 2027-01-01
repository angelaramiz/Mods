package com.angel.erosionflow.resources;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.blocks.EFBlocks;
import com.angel.erosionflow.registry.EFBlockEntities;
import com.google.gson.JsonParser;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.*;

/** H12-F2: recursos del convertidor Bessemer, soplador a vapor, arrabio y textos. */
public class RecursosH12F2Test extends BootstrapTest {
    private static final Path A = Paths.get("src", "main", "resources", "assets", "erosionflow");
    private static final Path D = Paths.get("src", "main", "resources", "data", "erosionflow");

    @Test
    public void bloquesDelBessemerConModeloTextura32BotinYTraduccion() throws Exception {
        String[] ids = {"riveted_steel_plate", "bessemer_controller", "bessemer_air_box",
                "bessemer_tuyere", "bessemer_mouth", "bessemer_valve", "bessemer_slag_outlet", "steam_blower"};
        for (String campo : new String[]{"RIVETED_STEEL_PLATE", "BESSEMER_CONTROLLER", "BESSEMER_AIR_BOX",
                "BESSEMER_TUYERE", "BESSEMER_MOUTH", "BESSEMER_VALVE", "BESSEMER_SLAG_OUTLET", "STEAM_BLOWER"}) {
            assertNotNull("falta bloque " + campo, EFBlocks.class.getField(campo));
        }
        for (String campo : new String[]{"BESSEMER_CONTROLLER", "BESSEMER_MOUTH", "BESSEMER_VALVE", "STEAM_BLOWER"}) {
            assertNotNull("falta BE " + campo, EFBlockEntities.class.getField(campo));
        }
        for (String id : ids) {
            assertTrue(Files.exists(A.resolve("blockstates/" + id + ".json")));
            assertTrue(Files.exists(A.resolve("models/block/" + id + ".json")));
            assertTrue(Files.exists(A.resolve("models/item/" + id + ".json")));
            assertTrue(Files.exists(D.resolve("loot_tables/blocks/" + id + ".json")));
            assertTrue(Files.exists(A.resolve("textures/block/" + id + ".png")));
            for (String lang : new String[]{"en_us", "es_es", "es_mx"}) {
                var obj = JsonParser.parseString(Files.readString(
                        A.resolve("lang/" + lang + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
                assertTrue("falta block.erosionflow." + id + " en " + lang, obj.has("block.erosionflow." + id));
                assertFalse(obj.get("block.erosionflow." + id).getAsString().isBlank());
            }
        }
        for (String tex : new String[]{"bessemer_controller_valido.png", "bessemer_controller_agrietado.png",
                "bessemer_controller_muy_agrietado.png", "bessemer_valve_abierta.png",
                "steam_blower_activo.png", "bessemer_flame.png",
                "molten_pig_iron_still.png", "molten_pig_iron_flow.png"}) {
            var img = ImageIO.read(A.resolve("textures/block/" + tex).toFile());
            assertNotNull("PNG ilegible " + tex, img);
            assertEquals(32, img.getWidth());
            assertEquals(32, img.getHeight());
        }
        String ctrl = Files.readString(A.resolve("blockstates/bessemer_controller.json"), StandardCharsets.UTF_8);
        for (String k : new String[]{"facing=north", "facing=east", "llama=1", "llama=3", "grietas=2",
                "valido=true", "bessemer_controller_agrietado", "bessemer_controller_muy_agrietado"}) {
            assertTrue("blockstate controlador debe incluir " + k, ctrl.contains(k));
        }
        String valve = Files.readString(A.resolve("blockstates/bessemer_valve.json"), StandardCharsets.UTF_8);
        assertTrue(valve.contains("abierta=true") && valve.contains("senal=true"));
        String pick = Files.readString(Paths.get("src/main/resources/data/minecraft/tags/blocks/mineable/pickaxe.json"),
                StandardCharsets.UTF_8);
        for (String id : ids) assertTrue("pickaxe debe incluir " + id, pick.contains("erosionflow:" + id));
    }

    @Test
    public void traduccionesDeBessemerYArrabioEnLosTresIdiomas() throws Exception {
        for (String lang : new String[]{"en_us", "es_es", "es_mx"}) {
            var obj = JsonParser.parseString(Files.readString(
                    A.resolve("lang/" + lang + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
            for (String k : new String[]{"fluid.erosionflow.molten_pig_iron",
                    "mensaje.erosionflow.bessemer_valido", "mensaje.erosionflow.bessemer_invalido_silice",
                    "mensaje.erosionflow.bessemer_invalido_patron", "mensaje.erosionflow.bessemer_cargado",
                    "mensaje.erosionflow.bessemer_arrabio_frio", "mensaje.erosionflow.bessemer_revestido",
                    "mensaje.erosionflow.era_requerida", "mensaje.erosionflow.valvula_abierta",
                    "comando.erosionflow.arrabio_llenado", "comando.erosionflow.vapor_llenado",
                    "comando.erosionflow.rendimiento_bessemer", "jade.erosionflow.bessemer_valido",
                    "jade.erosionflow.bessemer_invalido_silice", "jade.erosionflow.bessemer_listo",
                    "jade.erosionflow.bessemer_revestimiento", "motivo.erosionflow.silice",
                    "motivo.erosionflow.patron"}) {
                assertTrue("falta " + k + " en " + lang, obj.has(k));
                assertFalse("vacío " + k + " en " + lang, obj.get(k).getAsString().isBlank());
            }
        }
    }

    @Test
    public void documentacionDelBessemerConSustitutosYDiseno() throws Exception {
        String docs = Files.readString(Paths.get("docs/BESSEMER.md"), StandardCharsets.UTF_8);
        for (String k : new String[]{"H12-F2", "H11-F2", "H12-F1", "H2-F3", "H9", "H19",
                "silica_bricks", "riveted_steel_plate", "bessemer_controller", "bessemer_mouth",
                "bessemer_valve", "bessemer_slag_outlet", "bessemer_air_box", "bessemer_tuyere",
                "steam_blower", "casting_channel", "1,600", "1,500", "1,150", "vida de campaña",
                "sustituto", "vapor", "sin combustible", "válvula", "escoria", "animación",
                "multiplicadorTiempo", "TPS", "MSPT", "No implementa"}) {
            assertTrue("docs/BESSEMER.md debe mencionar " + k, docs.toLowerCase().contains(k.toLowerCase()));
        }
        String cadena = Files.readString(Paths.get("docs/chains/bessemer.md"), StandardCharsets.UTF_8);
        assertTrue(cadena.contains("bessemer_controller"));
        assertTrue(cadena.contains("casting_channel"));
    }
}
