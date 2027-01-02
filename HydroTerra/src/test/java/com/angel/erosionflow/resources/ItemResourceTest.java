package com.angel.erosionflow.resources;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.registry.EFItems;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Contrato de recursos de los ítems (polvos de {@link EFItems}): cada ítem
 * registrado debe llevar su modelo {@code item/generated} con textura
 * DENTRO del propio mod (namespace {@code erosionflow}), el PNG debe existir
 * y ser 32x32, y el nombre debe existir en ambos idiomas.
 *
 * <p>Sustituye el atajo histórico de reutilizar pólvora/piedra luminosa
 * vanilla: el mod debe ser independiente también en arte. La verificación
 * es pura E/S de archivos + reflexión (sin mundo), así que no depende del
 * cliente y falla en build si falta un PNG o un modelo.</p>
 */
public class ItemResourceTest extends BootstrapTest {

    private static final Path ASSETS = Paths.get("src", "main", "resources", "assets", "erosionflow");
    private static final Path MODELS_ITEM = ASSETS.resolve("models").resolve("item");
    private static final Path TEXTURES = ASSETS.resolve("textures");
    private static final Path LANG = ASSETS.resolve("lang");

    /** Todos los ítems propios: cadena mineral + sal de caldera + pilas nuevas. */
    private static final List<String> CADENA_MINERAL = List.of(
            "stone_dust", "mineral_dust", "deep_mineral_dust", "deep_gravel", "coal_powder",
            "iron_powder", "copper_powder", "tin_powder", "bauxite_powder",
            "magnesium_powder", "impure_gold_powder",
            "silver_powder", "lead_powder", "zinc_powder", "nickel_powder",
            "cobalt_powder", "coke", "medium_coke_pile", "salt",
            "small_uranium_oxide_pile", "acid_water_bucket", "iron_plate", "copper_plate",
            "tin_ingot", "lead_ingot", "zinc_ingot", "silver_ingot",
            "bronze_ingot", "brass_ingot", "steel_ingot",
            "slag", "molten_drop", "metal_nugget",
            "gold_plate", "aluminum_plate", "bronze_plate", "brass_plate", "steel_plate",
            "tin_plate", "lead_plate", "zinc_plate", "silver_plate", "aluminum_ingot",
            "hammer", "tongs", "gloves", "steel_sword",
            "leather_apron", "insulated_suit", "thermal_suit",
            // H6-F3: residuo de azufre de los filtros.
            "sulfur_residue",
            // H6-F4: máscara antigás.
            "mask",
            // H18-F1: minerales de cobre con grado.
            "native_copper_pobre", "native_copper_normal", "native_copper_rico",
            "malachite_pobre", "malachite_normal", "malachite_rico",
            // H1-F6: piezas con grado de las demás menas.
            "cassiterite_pobre", "cassiterite_normal", "cassiterite_rico",
            "hematite_pobre", "hematite_normal", "hematite_rico",
            "coal_pobre", "coal_normal", "coal_rico",
            "gold_pobre", "gold_normal", "gold_rico",
            "galena_pobre", "galena_normal", "galena_rico",
            "sphalerite_pobre", "sphalerite_normal", "sphalerite_rico",
            "argentite_pobre", "argentite_normal", "argentite_rico",
            "bauxite_pobre", "bauxite_normal", "bauxite_rico",
            // H18-F2: barra y herramientas de cobre; set de bronce solo creativo.
            "copper_bar", "copper_pickaxe", "copper_axe", "copper_shovel", "copper_hoe",
            "copper_hammer", "bronze_pickaxe", "bronze_axe", "bronze_shovel", "bronze_hoe",
            "bronze_hammer",
            // H18-F4: cuaderno de rocas.
            "rock_notebook",
            // H18-F5: remache de cobre.
            "copper_rivet",
            // H3-F11: cucharón de colada.
            "casting_ladle",
            // H3-F20: cascarillas, óxido de cobre y lima simple.
            "cascarilla_hierro", "oxido_cobre", "cascarilla_metal", "lima");

    /** Ids de los ítems registrados en EFItems (nombre de campo en minúsculas). */
    private static List<String> itemIdsDeEFItems() {
        List<String> ids = new ArrayList<>();
        for (Field f : EFItems.class.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())
                    && net.minecraftforge.registries.RegistryObject.class.isAssignableFrom(f.getType())) {
                ids.add(f.getName().toLowerCase(Locale.ROOT));
            }
        }
        return ids;
    }

    private static JsonObject modeloDe(String id) throws Exception {
        Path json = MODELS_ITEM.resolve(id + ".json");
        assertTrue("falta el modelo de item para " + id + " (" + json + ")", Files.exists(json));
        return JsonParser.parseString(Files.readString(json, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    /** "erosionflow:item/x" -> "textures/item/x.png" dentro del mod; otro namespace -> null. */
    private static Path texturaPropia(String ref) {
        int sep = ref.indexOf(':');
        if (sep < 0 || !ref.substring(0, sep).equals("erosionflow")) return null;
        return TEXTURES.resolve(ref.substring(sep + 1) + ".png");
    }

    // ------------------------------------------------------------------
    // Modelo por ítem registrado
    // ------------------------------------------------------------------

    @Test
    public void cadaItemRegistrado_tieneModeloItemGenerated() throws Exception {
        for (String id : itemIdsDeEFItems()) {
            JsonObject modelo = modeloDe(id);
            assertEquals("parent del modelo " + id, "minecraft:item/generated",
                    modelo.get("parent").getAsString());
            JsonObject texturas = modelo.getAsJsonObject("textures");
            assertNotNull("sin bloque textures en el modelo " + id, texturas);
            assertTrue("sin layer0 en el modelo " + id,
                    texturas.has("layer0") && !texturas.get("layer0").getAsString().isEmpty());
        }
    }

    @Test
    public void cadaPolvoUsaTexturaPropiaDelMod_queExiste() throws Exception {
        for (String id : itemIdsDeEFItems()) {
            JsonObject modelo = modeloDe(id);
            String layer0 = modelo.getAsJsonObject("textures").get("layer0").getAsString();
            assertEquals("el polvo " + id + " no debe apuntar a un namespace ajeno ("
                            + layer0 + "): el arte va dentro del mod",
                    "erosionflow", layer0.substring(0, layer0.indexOf(':')));
            Path png = texturaPropia(layer0);
            assertNotNull("textura con namespace ajeno: " + layer0, png);
            assertTrue("falta el PNG " + png + " que referencia el modelo " + id, Files.exists(png));
        }
    }

    // ------------------------------------------------------------------
    // Calidad del arte copiado
    // ------------------------------------------------------------------

    @Test
    public void texturasDeLosPolvos_sonPng32x32() throws Exception {
        for (String id : itemIdsDeEFItems()) {
            JsonObject modelo = modeloDe(id);
            Path png = texturaPropia(modelo.getAsJsonObject("textures").get("layer0").getAsString());
            assertNotNull(png);
            assertTrue("el modelo " + id + " no apunta a textura propia", Files.exists(png));
            BufferedImage img = ImageIO.read(png.toFile());
            assertNotNull("no es un PNG legible: " + png, img);
            assertEquals("el PNG de " + id + " no es 32x32", 32, img.getWidth());
            assertEquals("el PNG de " + id + " no es 32x32", 32, img.getHeight());
        }
    }

    @Test
    public void texturasDeLosPolvos_sonDistintasEntreSi() throws Exception {
        Set<String> huellas = new HashSet<>();
        for (String id : itemIdsDeEFItems()) {
            JsonObject modelo = modeloDe(id);
            Path png = texturaPropia(modelo.getAsJsonObject("textures").get("layer0").getAsString());
            assertNotNull(png);
            byte[] bytes = Files.readAllBytes(png);
            huellas.add(Base64.getEncoder().encodeToString(bytes));
        }
        assertEquals("hay ítems compartiendo la misma textura (no se distinguen en el inventario)",
                itemIdsDeEFItems().size(), huellas.size());
    }

    // ------------------------------------------------------------------
    // Cobertura de la cadena mineral
    // ------------------------------------------------------------------

    @Test
    public void EFItems_registraExactamenteLaCadenaMineral() {
        List<String> ids = itemIdsDeEFItems();
        Set<String> registrados = new LinkedHashSet<>(ids);
        assertEquals("EFItems debe registrar exactamente los ítems propios",
                new HashSet<>(CADENA_MINERAL), registrados);
        assertEquals("ids duplicados en EFItems", ids.size(), registrados.size());
    }

    @Test
    public void cadaPolvoTieneNombreEnAmbosIdiomas() throws Exception {
        for (String lang : List.of("es_es", "en_us")) {
            JsonObject entradas = JsonParser.parseString(
                    Files.readString(LANG.resolve(lang + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
            for (String id : itemIdsDeEFItems()) {
                String clave = "item.erosionflow." + id;
                assertTrue("falta " + clave + " en " + lang + ".json",
                        entradas.has(clave) && !entradas.get(clave).getAsString().isEmpty());
            }
        }
    }

    // ------------------------------------------------------------------
    // Resto de modelos de item del mod (bloques, capas, puertos)
    // ------------------------------------------------------------------

    @Test
    public void todosLosModelosDeItem_referencianTexturasExistentes() throws Exception {
        assertTrue("no hay modelos de item que auditar", Files.isDirectory(MODELS_ITEM));
        try (var archivos = Files.list(MODELS_ITEM)) {
            for (Path json : (Iterable<Path>) archivos::iterator) {
                JsonObject modelo = JsonParser.parseString(
                        Files.readString(json, StandardCharsets.UTF_8)).getAsJsonObject();
                if (modelo.has("textures") && modelo.get("textures").isJsonObject()) {
                    for (var e : modelo.getAsJsonObject("textures").entrySet()) {
                        String ref = e.getValue().getAsString();
                        int sep = ref.indexOf(':');
                        String ns = sep < 0 ? "minecraft" : ref.substring(0, sep);
                        if (ns.equals("minecraft")) continue; // espejos vanilla deliberados
                        Path png = TEXTURES.resolve(ref.substring(sep + 1) + ".png");
                        assertTrue(json.getFileName() + " refiere textura inexistente: " + ref,
                                Files.exists(png));
                    }
                }
                if (modelo.has("parent") && modelo.get("parent").isJsonPrimitive()
                        && modelo.get("parent").getAsString().startsWith("erosionflow:")) {
                    String parent = modelo.get("parent").getAsString();
                    Path padre = ASSETS.resolve("models").resolve(
                            parent.substring("erosionflow:".length()) + ".json");
                    assertTrue(json.getFileName() + " tiene parent inexistente: " + parent,
                            Files.exists(padre));
                }
            }
        }
    }
}
