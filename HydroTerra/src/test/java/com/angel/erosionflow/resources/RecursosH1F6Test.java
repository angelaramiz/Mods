package com.angel.erosionflow.resources;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.blocks.EFBlocks;
import com.angel.erosionflow.cobre.Rocas;
import com.angel.erosionflow.registry.EFBlockEntities;
import com.angel.erosionflow.registry.EFItems;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.Assert.*;

/** H1-F6: recursos de nuevas menas, indicadores, piezas con grado, traducciones y docs. */
public class RecursosH1F6Test extends BootstrapTest {
    private static final Path RES = Paths.get("src", "main", "resources");
    private static final Path ASSETS = RES.resolve("assets/erosionflow");
    private static final Path DATA = RES.resolve("data/erosionflow");
    private static final List<String> NUEVOS = List.of(
            "cassiterite", "hematite", "coal", "gold", "galena", "sphalerite", "argentite", "bauxite");
    private static final List<String> GRADOS = List.of("pobre", "normal", "rico");

    private static String leer(Path p) throws Exception {
        return Files.readString(p, StandardCharsets.UTF_8);
    }

    private static JsonObject json(Path p) throws Exception {
        assertTrue("falta " + p, Files.exists(p));
        return JsonParser.parseString(leer(p)).getAsJsonObject();
    }

    private static BufferedImage png32(Path png) throws Exception {
        assertTrue("falta PNG " + png, Files.exists(png));
        var img = ImageIO.read(png.toFile());
        assertNotNull("PNG ilegible " + png, img);
        assertEquals(png + " debe medir 32 de ancho", 32, img.getWidth());
        assertEquals(png + " debe medir 32 de alto", 32, img.getHeight());
        return img;
    }

    private static double luminancia(BufferedImage img) {
        double suma = 0;
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int argb = img.getRGB(x, y);
                int a = (argb >>> 24) & 0xff;
                if (a == 0) continue;
                int r = (argb >> 16) & 0xff, g = (argb >> 8) & 0xff, b = argb & 0xff;
                suma += 0.299 * r + 0.587 * g + 0.114 * b;
                n++;
            }
        }
        return n == 0 ? 0 : suma / n;
    }

    private static Set<String> camposRegistro(Class<?> clazz) {
        Set<String> out = new HashSet<>();
        for (var f : clazz.getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers())
                    && net.minecraftforge.registries.RegistryObject.class.isAssignableFrom(f.getType())) {
                out.add(f.getName().toUpperCase(Locale.ROOT));
            }
        }
        return out;
    }

    private static String campo(String id) {
        String p = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        return p.toUpperCase(Locale.ROOT);
    }

    @Test
    public void menasConGradoEIndicadoresConModelosLootYTexturas32() throws Exception {
        Set<String> bloques = camposRegistro(EFBlocks.class);
        Set<String> hashesBloque = new HashSet<>();
        try (var s = Files.list(ASSETS.resolve("textures/block"))) {
            for (Path p : s.filter(x -> x.toString().endsWith(".png")).toList()) {
                String b = Base64.getEncoder().encodeToString(Files.readAllBytes(p));
                assertTrue("textura de bloque duplicada: " + p.getFileName(), hashesBloque.add(b));
            }
        }

        // Menas nuevas: blockstates con los tres grados, modelos, item, loot y texturas propias.
        for (String mid : NUEVOS) {
            String ore = mid + "_ore";
            assertTrue("EFBlocks debe declarar " + campo(ore), bloques.contains(campo(ore)));
            var state = json(ASSETS.resolve("blockstates/" + ore + ".json"));
            var variants = state.getAsJsonObject("variants");
            for (String g : GRADOS) {
                assertTrue("falta grado " + g + " en " + ore, variants.has("grado=" + g));
                String model = "erosionflow:block/" + ore + "_" + g;
                assertEquals(model, variants.getAsJsonObject("grado=" + g).get("model").getAsString());
                var bm = json(ASSETS.resolve("models/block/" + ore + "_" + g + ".json"));
                assertEquals("minecraft:block/cube_all", bm.get("parent").getAsString());
                assertEquals("erosionflow:block/" + ore + "_" + g,
                        bm.getAsJsonObject("textures").get("all").getAsString());
                png32(ASSETS.resolve("textures/block/" + ore + "_" + g + ".png"));
                assertTrue("loot de " + ore + " debe soltar " + mid + "_" + g,
                        leer(DATA.resolve("loot_tables/blocks/" + ore + ".json"))
                                .contains("erosionflow:" + mid + "_" + g));
            }
            var im = json(ASSETS.resolve("models/item/" + ore + ".json"));
            assertEquals("erosionflow:block/" + ore + "_normal", im.get("parent").getAsString());
        }

        // Indicadores (manchas y fragmentos) de todos los minerales: bloques normales y claros.
        Set<String> hashesIndicador = new HashSet<>();
        for (Rocas.Mineral m : Rocas.Mineral.values()) {
            for (String sufijo : new String[]{"_stain", "_fragment"}) {
                String id = m.id() + sufijo;
                assertTrue("EFBlocks debe declarar " + campo(id), bloques.contains(campo(id)));
                assertEquals(id + ".json", "erosionflow:block/" + id,
                        json(ASSETS.resolve("blockstates/" + id + ".json"))
                                .getAsJsonObject("variants").getAsJsonObject("")
                                .get("model").getAsString());
                var bm = json(ASSETS.resolve("models/block/" + id + ".json"));
                assertEquals("minecraft:block/cube_all", bm.get("parent").getAsString());
                assertEquals("erosionflow:block/" + id,
                        bm.getAsJsonObject("textures").get("all").getAsString());
                assertEquals("erosionflow:block/" + id,
                        json(ASSETS.resolve("models/item/" + id + ".json")).get("parent").getAsString());
                assertTrue("falta blockstate " + id, Files.exists(ASSETS.resolve("blockstates/" + id + ".json")));
                assertTrue("falta loot " + id, Files.exists(DATA.resolve("loot_tables/blocks/" + id + ".json")));
                assertTrue("loot de indicador debe soltar el bloque",
                        leer(DATA.resolve("loot_tables/blocks/" + id + ".json"))
                                .contains("erosionflow:" + id));
                BufferedImage img = png32(ASSETS.resolve("textures/block/" + id + ".png"));
                assertTrue("indicador " + id + " debe ser de color claro (lum="
                        + luminancia(img) + ")", luminancia(img) >= 120.0);
                assertTrue("textura de indicador duplicada: " + id,
                        hashesIndicador.add(Base64.getEncoder().encodeToString(
                                Files.readAllBytes(ASSETS.resolve("textures/block/" + id + ".png")))));
            }
        }
        assertEquals("20 texturas de indicador únicas", 20, hashesIndicador.size());
    }

    @Test
    public void piezasConGradoTienenModeloTextura32FormatoYTraduccion() throws Exception {
        Set<String> items = camposRegistro(EFItems.class);
        Set<String> hashes = new HashSet<>();
        JsonObject en = json(ASSETS.resolve("lang/en_us.json"));
        JsonObject es = json(ASSETS.resolve("lang/es_es.json"));
        JsonObject mx = json(ASSETS.resolve("lang/es_mx.json"));
        for (String mid : NUEVOS) {
            for (String g : GRADOS) {
                String id = mid + "_" + g;
                assertTrue("EFItems debe declarar " + campo(id), items.contains(campo(id)));
                var model = json(ASSETS.resolve("models/item/" + id + ".json"));
                assertEquals("minecraft:item/generated", model.get("parent").getAsString());
                assertEquals("erosionflow:item/" + id,
                        model.getAsJsonObject("textures").get("layer0").getAsString());
                png32(ASSETS.resolve("textures/item/" + id + ".png"));
                assertTrue("textura de pieza duplicada: " + id,
                        hashes.add(Base64.getEncoder().encodeToString(
                                Files.readAllBytes(ASSETS.resolve("textures/item/" + id + ".png")))));
                for (var lang : List.of(en, es, mx)) {
                    String key = "item.erosionflow." + id;
                    assertTrue("falta " + key, lang.has(key) && !lang.get(key).getAsString().isBlank());
                }
            }
        }
        assertEquals("24 texturas de pieza únicas", 24, hashes.size());
        assertArrayEquals("es_mx debe ser copia exacta de es_es",
                Files.readAllBytes(ASSETS.resolve("lang/es_es.json")),
                Files.readAllBytes(ASSETS.resolve("lang/es_mx.json")));
    }

    @Test
    public void traduccionesDelCuadernoYDeLosNuevosBloques() throws Exception {
        for (String lang : List.of("en_us", "es_es", "es_mx")) {
            JsonObject l = json(ASSETS.resolve("lang/" + lang + ".json"));
            for (var def : Rocas.todas().values()) {
                assertTrue(lang + " falta roca " + def.nombreKey(),
                        l.has(def.nombreKey()) && !l.get(def.nombreKey()).getAsString().isBlank());
                assertTrue(lang + " falta nota " + def.notaKey(),
                        l.has(def.notaKey()) && !l.get(def.notaKey()).getAsString().isBlank());
                for (Rocas.Mineral m : def.minerales()) {
                    assertTrue(lang + " falta mineral " + m.nombreKey(),
                            l.has(m.nombreKey()) && !l.get(m.nombreKey()).getAsString().isBlank());
                }
            }
            for (String mid : NUEVOS) {
                String key = "block.erosionflow." + mid + "_ore";
                assertTrue(lang + " falta " + key, l.has(key));
            }
            for (Rocas.Mineral m : Rocas.Mineral.values()) {
                for (String sufijo : new String[]{"_stain", "_fragment"}) {
                    String key = "block.erosionflow." + m.id() + sufijo;
                    assertTrue(lang + " falta " + key, l.has(key) && !l.get(key).getAsString().isBlank());
                }
            }
            for (String host : new String[]{"deepslate", "andesite", "diorite", "calcite", "tuff"}) {
                assertTrue(lang + " falta roca.erosionflow." + host,
                        l.has("roca.erosionflow." + host));
            }
        }
    }

    @Test
    public void etiquetasHerramientasSinBlockEntitiesYDocs() throws Exception {
        String pick = leer(RES.resolve("data/minecraft/tags/blocks/mineable/pickaxe.json"));
        String needs = leer(RES.resolve("data/minecraft/tags/blocks/needs_stone_tool.json"));
        for (String mid : NUEVOS) {
            assertTrue("falta en mineable/pickaxe: " + mid + "_ore",
                    pick.contains("erosionflow:" + mid + "_ore"));
            assertTrue("falta en needs_stone_tool: " + mid + "_ore",
                    needs.contains("erosionflow:" + mid + "_ore"));
        }
        String be = leer(Paths.get("src/main/java/com/angel/erosionflow/registry/EFBlockEntities.java"));
        for (String mid : NUEVOS) {
            assertFalse("sin BlockEntity para " + mid + "_ore", be.contains(mid + "_ore"));
        }
        for (String id : new String[]{"malachite_fragment", "native_copper_stain",
                "native_copper_fragment"}) {
            assertFalse("sin BlockEntity para " + id, be.contains(id));
        }

        // Modificador de biomas presente y con el tipo correcto.
        JsonObject mod = json(RES.resolve("data/erosionflow/forge/biome_modifier/remove_vanilla_ores.json"));
        assertEquals("erosionflow:remove_vanilla_ores", mod.get("type").getAsString());

        String doc = leer(Paths.get("docs/VETAS_H1F6.md"));
        for (String clave : new String[]{"H1-F6", "reutiliza", "malachite", "limestone", "basalt",
                "granite", "deepslate", "andesite", "diorite", "calcite", "tuff", "cassiterite",
                "hematite", "galena", "sphalerite", "argentite", "bauxite", "FILON", "LENTE",
                "BOLSADA", "distrito", "fragmento", "mancha", "PerfilTerreno",
                "ProveedorRocaAnfitriona", "ColocadorVetas", "ModificadorMenasVanilla",
                "generarVetas", "eliminarMenasVanilla", "indicadoresSuperficie", "spawn",
                "rendimiento", "cobre"}) {
            assertTrue("docs/VETAS_H1F6.md debe mencionar " + clave, doc.contains(clave));
        }
        String edad = leer(Paths.get("docs/EDAD_DEL_COBRE.md"));
        assertTrue(edad.contains("cobre vanilla"));
        assertTrue(edad.contains("VETAS_H1F6.md"));
        assertTrue(edad.contains("casiterita"));
        assertFalse("sin referencias a LinePipes", doc.toLowerCase(Locale.ROOT).contains("linepipe"));
    }
}
