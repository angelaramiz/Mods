package com.angel.erosionflow.resources;

import com.angel.erosionflow.blocks.EFBlocks;
import com.angel.erosionflow.materiales.AsociacionMaterial;
import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.registry.EFItems;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.Assert.*;

/**
 * H1-F2: registro y recursos de las formas metálicas (lingote + bloque) de
 * estaño, plomo, zinc y plata (H1-F3 añade bronce, latón y acero). Cada ítem y
 * bloque nuevo debe tener modelo, textura propia 16x16, traducciones, tabla de
 * botín, etiquetas Forge y la conversión reversible 9 lingotes <-> 1 bloque.
 */
public class FormasMaterialTest {

    private static final Path ROOT = Paths.get("src", "main", "resources");
    private static final Path ASSETS = ROOT.resolve("assets/erosionflow");
    private static final Path DATA = ROOT.resolve("data");

    /** Metales con lingote y bloque propios (H1-F2 + aleaciones de H1-F3). */
    private static final List<String> METALES = List.of(
            "tin", "lead", "zinc", "silver", "bronze", "brass", "steel");

    private static final Set<String> INGOTS = Set.of(
            "tin_ingot", "lead_ingot", "zinc_ingot", "silver_ingot",
            "bronze_ingot", "brass_ingot", "steel_ingot");

    private static JsonObject leer(Path p) throws IOException {
        assertTrue("falta " + p, Files.exists(p));
        return JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static Set<String> camposEstaticos(Class<?> clazz) {
        Set<String> out = new LinkedHashSet<>();
        for (Field f : clazz.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())
                    && net.minecraftforge.registries.RegistryObject.class.isAssignableFrom(f.getType())) {
                out.add(f.getName().toLowerCase(Locale.ROOT));
            }
        }
        return out;
    }

    private static BufferedImage png16(Path p) throws IOException {
        assertTrue("falta textura " + p, Files.exists(p));
        BufferedImage img = ImageIO.read(p.toFile());
        assertNotNull("PNG ilegible: " + p, img);
        assertEquals(p + " debe ser 16x16 (ancho)", 16, img.getWidth());
        assertEquals(p + " debe ser 16x16 (alto)", 16, img.getHeight());
        return img;
    }

    @Test
    public void losItemsYBloquesNuevosEstanDeclaradosEnElRegistro() {
        Set<String> items = camposEstaticos(EFItems.class);
        Set<String> blocks = camposEstaticos(EFBlocks.class);
        for (String metal : METALES) {
            assertTrue("EFItems debe declarar " + metal + "_ingot", items.contains(metal + "_ingot"));
            assertTrue("EFBlocks debe declarar " + metal + "_block", blocks.contains(metal + "_block"));
        }
    }

    @Test
    public void cadaLingoteTieneModeloTexturaPropiaYTraducciones() throws IOException {
        JsonObject en = leer(ASSETS.resolve("lang/en_us.json"));
        JsonObject es = leer(ASSETS.resolve("lang/es_es.json"));
        Set<String> huellas = new HashSet<>();
        for (String metal : METALES) {
            String id = metal + "_ingot";
            JsonObject modelo = leer(ASSETS.resolve("models/item/" + id + ".json"));
            assertEquals("item/generated para " + id, "minecraft:item/generated",
                    modelo.get("parent").getAsString());
            String layer0 = modelo.getAsJsonObject("textures").get("layer0").getAsString();
            assertEquals("textura propia para " + id, "erosionflow:item/" + id, layer0);
            Path png = ASSETS.resolve("textures/item/" + id + ".png");
            png16(png);
            String bytes = Base64.getEncoder().encodeToString(Files.readAllBytes(png));
            assertTrue("textura de lingote duplicada: " + id, huellas.add(bytes));
            for (String idioma : List.of("en_us", "es_es")) {
                JsonObject lang = idioma.equals("en_us") ? en : es;
                String clave = "item.erosionflow." + id;
                assertTrue("falta " + clave + " en " + idioma, lang.has(clave));
                assertFalse("traducción vacía " + clave + " en " + idioma,
                        lang.get(clave).getAsString().isBlank());
            }
        }
    }

    @Test
    public void cadaBloqueTieneBlockstateModeloTexturaBotinYTraducciones() throws IOException {
        JsonObject en = leer(ASSETS.resolve("lang/en_us.json"));
        JsonObject es = leer(ASSETS.resolve("lang/es_es.json"));
        Set<String> huellas = new HashSet<>();
        for (String metal : METALES) {
            String id = metal + "_block";
            // blockstate -> modelo de bloque
            JsonObject state = leer(ASSETS.resolve("blockstates/" + id + ".json"));
            String modelRef = state.getAsJsonObject("variants").getAsJsonObject("")
                    .get("model").getAsString();
            assertEquals("erosionflow:block/" + id, modelRef);
            JsonObject blockModel = leer(ASSETS.resolve("models/block/" + id + ".json"));
            assertEquals("minecraft:block/cube_all", blockModel.get("parent").getAsString());
            String all = blockModel.getAsJsonObject("textures").get("all").getAsString();
            assertEquals("erosionflow:block/" + id, all);
            Path png = ASSETS.resolve("textures/block/" + id + ".png");
            png16(png);
            String bytes = Base64.getEncoder().encodeToString(Files.readAllBytes(png));
            assertTrue("textura de bloque duplicada: " + id, huellas.add(bytes));
            // modelo de ítem del bloque
            JsonObject itemModel = leer(ASSETS.resolve("models/item/" + id + ".json"));
            assertEquals("erosionflow:block/" + id, itemModel.get("parent").getAsString());
            // tabla de botín: suelta el propio bloque
            JsonObject loot = leer(DATA.resolve("erosionflow/loot_tables/blocks/" + id + ".json"));
            assertEquals("minecraft:block", loot.get("type").getAsString());
            JsonObject entry = loot.getAsJsonArray("pools").get(0).getAsJsonObject()
                    .getAsJsonArray("entries").get(0).getAsJsonObject();
            assertEquals("erosionflow:" + id, entry.get("name").getAsString());
            // traducciones de bloque e ítem de bloque
            for (String idioma : List.of("en_us", "es_es")) {
                JsonObject lang = idioma.equals("en_us") ? en : es;
                String clave = "block.erosionflow." + id;
                assertTrue("falta " + clave + " en " + idioma, lang.has(clave));
                assertFalse("traducción vacía " + clave + " en " + idioma,
                        lang.get(clave).getAsString().isBlank());
            }
        }
    }

    private static Set<String> valoresTag(String rel) throws IOException {
        JsonObject tag = leer(DATA.resolve(rel));
        Set<String> out = new HashSet<>();
        for (var e : tag.getAsJsonArray("values")) out.add(e.getAsString());
        return out;
    }

    @Test
    public void etiquetasForgeDeLingoteYBloque() throws IOException {
        Set<String> ingotsPadre = valoresTag("forge/tags/items/ingots.json");
        Set<String> blocksItemsPadre = valoresTag("forge/tags/items/storage_blocks.json");
        Set<String> blocksPadre = valoresTag("forge/tags/blocks/storage_blocks.json");
        for (String metal : METALES) {
            assertTrue("forge:ingots/" + metal + " debe incluir el lingote",
                    valoresTag("forge/tags/items/ingots/" + metal + ".json")
                            .contains("erosionflow:" + metal + "_ingot"));
            assertTrue("forge:storage_blocks/" + metal + " (items) debe incluir el bloque",
                    valoresTag("forge/tags/items/storage_blocks/" + metal + ".json")
                            .contains("erosionflow:" + metal + "_block"));
            assertTrue("forge:storage_blocks/" + metal + " (blocks) debe incluir el bloque",
                    valoresTag("forge/tags/blocks/storage_blocks/" + metal + ".json")
                            .contains("erosionflow:" + metal + "_block"));
            assertTrue("etiqueta padre forge:ingots",
                    ingotsPadre.contains("#forge:ingots/" + metal));
            assertTrue("etiqueta padre forge:storage_blocks (items)",
                    blocksItemsPadre.contains("#forge:storage_blocks/" + metal));
            assertTrue("etiqueta padre forge:storage_blocks (blocks)",
                    blocksPadre.contains("#forge:storage_blocks/" + metal));
        }
    }

    @Test
    public void conversionReversibleNueveLingotesUnBloque() throws IOException {
        for (String metal : METALES) {
            JsonObject aBloque = leer(DATA.resolve(
                    "erosionflow/recipes/" + metal + "_block_from_ingots.json"));
            assertEquals("minecraft:crafting_shaped", aBloque.get("type").getAsString());
            JsonArray pattern = aBloque.getAsJsonArray("pattern");
            assertEquals(3, pattern.size());
            for (var fila : pattern) assertEquals("###", fila.getAsString());
            assertEquals("erosionflow:" + metal + "_ingot",
                    aBloque.getAsJsonObject("key").getAsJsonObject("#").get("item").getAsString());
            assertEquals("erosionflow:" + metal + "_block",
                    aBloque.getAsJsonObject("result").get("item").getAsString());
            assertEquals(1, aBloque.getAsJsonObject("result").get("count").getAsInt());

            JsonObject aLingotes = leer(DATA.resolve(
                    "erosionflow/recipes/" + metal + "_ingots_from_block.json"));
            assertEquals("minecraft:crafting_shapeless", aLingotes.get("type").getAsString());
            assertEquals("erosionflow:" + metal + "_block",
                    aLingotes.getAsJsonArray("ingredients").get(0).getAsJsonObject()
                            .get("item").getAsString());
            assertEquals("erosionflow:" + metal + "_ingot",
                    aLingotes.getAsJsonObject("result").get("item").getAsString());
            assertEquals(9, aLingotes.getAsJsonObject("result").get("count").getAsInt());
        }
    }

    @Test
    public void noHayAtajosDeMenaAPolvoALingote() throws IOException {
        // Las únicas recetas cuyo resultado es un lingote propio son las de
        // bloque -> 9 lingotes (nada de fundir mena o polvo directamente).
        Path recetas = DATA.resolve("erosionflow/recipes");
        Set<String> esperadas = new HashSet<>();
        for (String metal : METALES) esperadas.add(metal + "_ingots_from_block");
        Set<String> encontradas = new HashSet<>();
        try (var archivos = Files.list(recetas)) {
            for (Path p : archivos.toList()) {
                if (!p.toString().endsWith(".json")) continue;
                JsonObject r = JsonParser.parseString(
                        Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                if (!r.has("result")) continue;
                var res = r.get("result");
                String item = res.isJsonPrimitive() ? res.getAsString()
                        : res.getAsJsonObject().has("item")
                        ? res.getAsJsonObject().get("item").getAsString() : "";
                String id = item.startsWith("erosionflow:") ? item.substring("erosionflow:".length()) : "";
                if (INGOTS.contains(id)) {
                    encontradas.add(p.getFileName().toString().replace(".json", ""));
                }
            }
        }
        assertEquals("solo la conversión desde bloque produce lingotes", esperadas, encontradas);
    }

    @Test
    public void asociacionesDeFormasElaboradasEnLaTablaDeMateriales() {
        for (String metal : METALES) {
            AsociacionMaterial ingot = Materiales.asociacionDe("erosionflow:" + metal + "_ingot")
                    .orElseThrow();
            assertEquals(metal, ingot.materialId());
            assertEquals(FormaMaterial.LINGOTE, ingot.forma());
            assertTrue(ingot.esMetalElaborado());
            assertFalse(ingot.esMena());
            AsociacionMaterial block = Materiales.asociacionDe("erosionflow:" + metal + "_block")
                    .orElseThrow();
            assertEquals(metal, block.materialId());
            assertEquals(FormaMaterial.BLOQUE, block.forma());
            assertTrue(block.esMetalElaborado());
            // Los metales base conservan su polvo existente como POLVO; las
            // aleaciones (H1-F3) no tienen polvo.
            if (List.of("tin", "lead", "zinc", "silver").contains(metal)) {
                AsociacionMaterial polvo = Materiales.asociacionDe("erosionflow:" + metal + "_powder")
                        .orElseThrow();
                assertEquals(FormaMaterial.POLVO, polvo.forma());
            } else {
                assertTrue(Materiales.asociacionDe("erosionflow:" + metal + "_powder").isEmpty());
            }
        }
    }

    @Test
    public void texturasNuevasSonDistintasDeLasExistentes() throws IOException {
        // Todas las texturas de ítem del mod (incluidas las nuevas) son únicas.
        Path dir = ASSETS.resolve("textures/item");
        List<String> nombres = new ArrayList<>();
        Set<String> huellas = new HashSet<>();
        try (var archivos = Files.list(dir)) {
            for (Path p : archivos.toList()) {
                if (!p.toString().endsWith(".png")) continue;
                String id = p.getFileName().toString();
                assertTrue("textura de ítem duplicada: " + id,
                        huellas.add(Base64.getEncoder().encodeToString(Files.readAllBytes(p))));
                nombres.add(id);
            }
        }
        for (String metal : METALES) {
            assertTrue("falta textura item " + metal + "_ingot.png",
                    nombres.contains(metal + "_ingot.png"));
        }
    }
}
