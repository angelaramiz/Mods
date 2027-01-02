package com.angel.erosionflow.resources;

import com.angel.erosionflow.chem.Stoichiometry;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Cumplimiento de la teoría de la cadena mineral (AGENTS.md) por el
 * datapack: cada receta {@code erosionflow:scaffold} del jar debe dirigir
 * al módulo correcto, consumir/soltar fluidos como está documentado y
 * usar las chances de lavado razonadas.
 *
 * <p>Verificación pura de JSON + archivos: sin registros de Minecraft,
 * falla en build si el datapack se desvía del diseño.</p>
 */
public class RecipeChainTest {

    private static final Path RECETAS = Paths.get("src", "main", "resources",
            "data", "erosionflow", "recipes");
    private static final Path LANG_ES = Paths.get("src", "main", "resources",
            "assets", "erosionflow", "lang", "es_es.json");

    private static final String CRUSHER = "erosionflow:scaffold_crusher";
    private static final String SMELTER = "erosionflow:scaffold_smelter";
    private static final String WASHER = "erosionflow:scaffold_washer";
    private static final String CENTRIFUGE = "erosionflow:scaffold_centrifuge";
    private static final String COKE_OVEN = "erosionflow:scaffold_coke_oven";
    private static final String COMPACTOR = "erosionflow:scaffold_compactor";

    /** Línea superficial: washes sobre polvo mineral con sus chances. */
    private static final Map<String, Integer> SUPERFICIE = Map.of(
            "iron_powder", 3500, "copper_powder", 3000, "tin_powder", 2500,
            "bauxite_powder", 2000, "magnesium_powder", 2000, "impure_gold_powder", 800);

    /** Línea profunda: washes sobre polvo mineral profundo con sus chances. */
    private static final Map<String, Integer> PROFUNDA = Map.of(
            "silver_powder", 2200, "lead_powder", 2500, "zinc_powder", 2800,
            "nickel_powder", 1800, "cobalt_powder", 1500, "coal_powder", 3000);

    private static JsonObject receta(String nombre) throws IOException {
        Path json = RECETAS.resolve(nombre + ".json");
        assertTrue("falta la receta " + nombre, Files.exists(json));
        return JsonParser.parseString(Files.readString(json, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static List<Path> todasLasRecetas() throws IOException {
        List<Path> out = new ArrayList<>();
        try (var archivos = Files.list(RECETAS)) {
            archivos.forEach(out::add);
        }
        return out;
    }

    /** item de un elemento {"item": "ns:id"} o string directo (fundición vainilla); null si no existe. */
    private static String item(JsonObject o, String clave) {
        if (o == null || !o.has(clave)) return null;
        if (o.get(clave).isJsonPrimitive()) return o.get(clave).getAsString();
        JsonObject sub = o.getAsJsonObject(clave);
        return sub != null && sub.has("item") ? sub.get("item").getAsString() : null;
    }

    // ------------------------------------------------------------------
    // Estructura general
    // ------------------------------------------------------------------

    /** Recetas de proceso (erosionflow:scaffold) que componen la cadena mineral. */
    private static final Set<String> PROCESO = Set.of(
            "stone_to_cobblestone", "cobblestone_to_gravel",
            "chiseled_to_gravel", "deepslate_to_gravel",
            "gravel_to_dust", "gravel_to_sand", "gravel_to_clay", "gravel_to_mineral",
            "gravel_to_flint", "centrifuge_gravel", "centrifuge_deep_gravel", "sand_to_glass",
            "deep_gravel_to_clay", "deep_gravel_to_mineral", "deep_gravel_to_flint",
            "deepslate_to_cobbled",
            "coal_to_coke", "coal_dust_to_coke", "log_to_charcoal",
            "wash_dirt_to_clay", "filter_charcoal",
            "compress_stone_dust", "compress_mineral_dust", "compress_sand", "compress_deepslate",
            "press_iron_plate", "press_copper_plate",
            "wash_bauxite", "wash_coal", "wash_cobalt", "wash_copper", "wash_impure_gold", "wash_iron",
            "wash_lead", "wash_magnesium", "wash_nickel", "wash_silver", "wash_tin",
            "wash_zinc", "wash_quartz", "wash_amethyst", "wash_redstone", "wash_uranium",
            "wash_deep_gold", "impure_gold_to_gold");

    /** Crafteos shaped de los bloques del multibloque. */
    private static final Set<String> CRAFTEOS = Set.of(
            "primitive_support", "scaffold_centrifuge", "scaffold_controller",
            "scaffold_crusher", "scaffold_compactor", "scaffold_boiler", "scaffold_air_pump",
            "scaffold_fluid_input", "scaffold_fluid_output",
            "scaffold_funnel", "scaffold_output_funnel", "scaffold_smelter",
            "scaffold_washer", "scaffold_coke_oven", "scaffold_frame", "basic_fluid_tank", "fluid_pump",
            // H1-F2: conversión reversible 9 lingotes <-> 1 bloque (estaño, plomo, zinc, plata).
            "tin_block_from_ingots", "tin_ingots_from_block",
            "lead_block_from_ingots", "lead_ingots_from_block",
            "zinc_block_from_ingots", "zinc_ingots_from_block",
            "silver_block_from_ingots", "silver_ingots_from_block",
            // H1-F3: formas de las aleaciones (bronce, latón y acero), 9 <-> 1.
            "bronze_block_from_ingots", "bronze_ingots_from_block",
            "brass_block_from_ingots", "brass_ingots_from_block",
            "steel_block_from_ingots", "steel_ingots_from_block",
            // H3-F3: fuelle manual.
            "bellows",
            // H3-F7: crisol, crisol refractario y moldes.
            "crucible", "refractory_crucible",
            "mold_ingot", "mold_plate", "mold_block",
            // H3-F8: martillo, tenazas, guantes y espada de acero.
            "hammer", "tongs", "gloves", "steel_sword",
            // H3-F9: prendas de protección radiante.
            "leather_apron", "insulated_suit", "thermal_suit",
            // H6-F3: chimeneas por era y filtros (posteriores a las chimeneas).
            "chimney_brick", "chimney_fire_clay", "chimney_silica", "chimney_magnesia",
            "filter_ash", "filter_sulfur",
            // H6-F4: máscara antigás.
            "mask",
            // H18-F1: pila de carbonización y horno de arcilla.
            "carbonization_pile", "clay_kiln",
            // H18-F2: molde de barra, piedra de afilar y herramientas de cobre.
            "mold_bar", "whetstone", "copper_pickaxe", "copper_axe", "copper_shovel",
            "copper_hoe", "copper_hammer",
            // H18-F4: cuaderno de rocas.
            "rock_notebook",
            // H18-F5: remaches, marco de cobre y controlador de marcos.
            "copper_rivet", "copper_frame", "frame_controller",
            // H3-F20: lima simple y limpieza de metal oxidado.
            "lima", "limpiar_metal_oxidado");

    /** Fundición vainilla de polvos a lingotes (hierro y cobre; el resto no tiene lingote). */
    private static final Set<String> FUNDICION = Set.of("smelt_iron", "smelt_copper",
            // H3-F20: cascarilla de hierro como carga de alta ley.
            "cascarilla_hierro_horno");

    @Test
    public void laCarpetaDeRecetas_parteEntreProcesoYCrafteo() throws IOException {
        Set<String> proceso = new java.util.HashSet<>();
        Set<String> crafteos = new java.util.HashSet<>();
        Set<String> fundicion = new java.util.HashSet<>();
        for (Path json : todasLasRecetas()) {
            String nombre = json.getFileName().toString().replace(".json", "");
            JsonObject r = JsonParser.parseString(Files.readString(json, StandardCharsets.UTF_8)).getAsJsonObject();
            if (!r.has("type")) {
                assertTrue(nombre + " sin type", false);
                continue;
            }
            String type = r.get("type").getAsString();
            if (type.equals("erosionflow:scaffold")) proceso.add(nombre);
            else if (type.equals("minecraft:smelting")) fundicion.add(nombre);
            else crafteos.add(nombre);
        }
        assertEquals("el set de recetas de proceso cambió: actualiza PROCESO (y su teoría)",
                PROCESO, proceso);
        assertEquals("el set de crafteos de bloques cambió: actualiza CRAFTEOS",
                CRAFTEOS, crafteos);
        assertEquals("el set de fundición vainilla cambió: actualiza FUNDICION",
                FUNDICION, fundicion);
    }

    @Test
    public void lasRecetasDeProceso_usanUnModuloValido() throws IOException {
        for (String nombre : PROCESO) {
            JsonObject r = receta(nombre);
            String modulo = r.has("module") ? r.get("module").getAsString() : CRUSHER;
            assertTrue(nombre + " declara módulo ajeno: " + modulo,
                    Set.of(CRUSHER, SMELTER, WASHER, CENTRIFUGE, COKE_OVEN, COMPACTOR).contains(modulo));
        }
    }

    @Test
    public void losItemsDelModReferenciadosExistenEnElRegistroDeItems() throws IOException {
        // Universo de ids del mod derivado del lang (ItemResourceTest ya ata
        // esas claves a EFItems y a sus modelos: aquí validamos coherencia).
        // Los bloques usan clave block.* aunque su ítem exista.
        Set<String> idsDelMod = new java.util.HashSet<>();
        JsonObject lang = JsonParser.parseString(Files.readString(LANG_ES, StandardCharsets.UTF_8)).getAsJsonObject();
        for (var e : lang.entrySet()) {
            String clave = e.getKey();
            if (clave.startsWith("item.erosionflow.")) {
                idsDelMod.add(clave.substring("item.erosionflow.".length()));
            } else if (clave.startsWith("block.erosionflow.")) {
                idsDelMod.add(clave.substring("block.erosionflow.".length()));
            }
        }
        for (Path json : todasLasRecetas()) {
            JsonObject r = JsonParser.parseString(Files.readString(json, StandardCharsets.UTF_8)).getAsJsonObject();
            for (String ref : new String[]{item(r, "ingredient"), item(r, "result"), item(r, "byproduct")}) {
                if (ref == null || !ref.startsWith("erosionflow:")) continue;
                String id = ref.substring("erosionflow:".length());
                assertTrue(json.getFileName() + " refiere al ítem inexistente " + ref
                        + " (¿typo? los ids del mod vienen de EFItems)", idsDelMod.contains(id));
            }
        }
    }

    // ------------------------------------------------------------------
    // Cadena de triturado y lavado (teoría documentada)
    // ------------------------------------------------------------------

    @Test
    public void lavadosSuperficie_lavanPolvoDePiedra_conSuChance() throws IOException {
        for (var e : SUPERFICIE.entrySet()) {
            JsonObject r = receta("wash_" + e.getKey().replace("_powder", ""));
            assertEquals("módulo del lavado " + e.getKey(), WASHER, r.get("module").getAsString());
            assertEquals("duración del lavado " + e.getKey(), 250, r.get("duration").getAsInt());
            assertEquals("ingrediente de la línea superficial " + e.getKey(),
                    "erosionflow:mineral_dust", item(r, "ingredient"));
            assertEquals("resultado del lavado " + e.getKey(),
                    "erosionflow:" + e.getKey(), item(r, "result"));
            assertEquals("resultChance del lavado " + e.getKey(),
                    (int) e.getValue(), r.get("resultChance").getAsInt());
            JsonObject fluidIn = r.getAsJsonObject("fluidInput");
            assertEquals("fluidInput del lavado " + e.getKey(), "minecraft:water", fluidIn.get("fluid").getAsString());
            assertEquals("consumo de agua del lavado " + e.getKey(), 250, fluidIn.get("amount").getAsInt());
            JsonObject fluidOut = r.getAsJsonObject("byproductFluid");
            assertEquals("byproductFluid del lavado " + e.getKey(),
                    "erosionflow:dirty_water", fluidOut.get("fluid").getAsString());
            assertEquals("agua sucia devuelta por lavado " + e.getKey(), 250, fluidOut.get("amount").getAsInt());
        }
    }

    @Test
    public void lavadosProfunda_lavanPolvoMineral_conSuChance() throws IOException {
        for (var e : PROFUNDA.entrySet()) {
            JsonObject r = receta("wash_" + e.getKey().replace("_powder", ""));
            assertEquals("módulo del lavado " + e.getKey(), WASHER, r.get("module").getAsString());
            assertEquals("ingrediente de la línea profunda " + e.getKey(),
                    "erosionflow:deep_mineral_dust", item(r, "ingredient"));
            assertEquals("resultado del lavado " + e.getKey(),
                    "erosionflow:" + e.getKey(), item(r, "result"));
            assertEquals("resultChance del lavado " + e.getKey(),
                    (int) e.getValue(), r.get("resultChance").getAsInt());
        }
    }

    @Test
    public void lavadosEspeciales_vainillaYOroProfundo_conSuChance() throws IOException {
        // Resultado vainilla o receta con nombre propio: fuera de los mapas
        // genéricos (que derivan receta y resultado del nombre del polvo).
        record Lavado(String receta, String ingrediente, String resultado, int chance) {}
        for (Lavado l : List.of(
                new Lavado("wash_quartz", "erosionflow:mineral_dust", "minecraft:quartz", 2500),
                new Lavado("wash_amethyst", "erosionflow:deep_mineral_dust", "minecraft:amethyst_shard", 2000),
                new Lavado("wash_redstone", "erosionflow:deep_mineral_dust", "minecraft:redstone", 2500),
                new Lavado("wash_uranium", "erosionflow:deep_mineral_dust",
                        "erosionflow:small_uranium_oxide_pile", 400),
                new Lavado("wash_deep_gold", "erosionflow:deep_mineral_dust",
                        "erosionflow:impure_gold_powder", 1600))) {
            JsonObject r = receta(l.receta);
            assertEquals("módulo del lavado " + l.receta, WASHER, r.get("module").getAsString());
            assertEquals("duración del lavado " + l.receta, 250, r.get("duration").getAsInt());
            assertEquals("ingrediente del lavado " + l.receta, l.ingrediente, item(r, "ingredient"));
            assertEquals("resultado del lavado " + l.receta, l.resultado, item(r, "result"));
            assertEquals("resultChance del lavado " + l.receta, l.chance, r.get("resultChance").getAsInt());
            assertEquals("agua del lavado " + l.receta, "minecraft:water",
                    r.getAsJsonObject("fluidInput").get("fluid").getAsString());
            assertEquals("sucia del lavado " + l.receta, "erosionflow:dirty_water",
                    r.getAsJsonObject("byproductFluid").get("fluid").getAsString());
        }
    }

    @Test
    public void elTrituradoProduceLosIntermediosYSuSubproducto4a1() throws IOException {
        // Grava → polvo de piedra (trituradora, sin module explícito).
        JsonObject grava = receta("gravel_to_dust");
        assertEquals("erosionflow:stone_dust", item(grava, "result"));

        // Piedra → roca → grava, cada paso con polvo de piedra 4:1.
        JsonObject piedra = receta("stone_to_cobblestone");
        assertEquals("minecraft:cobblestone", item(piedra, "result"));
        assertEquals("erosionflow:stone_dust", item(piedra, "byproduct"));
        JsonObject roca = receta("cobblestone_to_gravel");
        assertEquals("minecraft:gravel", item(roca, "result"));
        assertEquals("erosionflow:stone_dust", item(roca, "byproduct"));

        // Pizarra labrada/picada → grava con polvo de piedra 4:1.
        for (String nombre : List.of("chiseled_to_gravel", "deepslate_to_gravel")) {
            JsonObject r = receta(nombre);
            assertEquals(nombre + " debe soltar polvo de piedra como subproducto",
                    "erosionflow:stone_dust", item(r, "byproduct"));
            assertEquals("moles 4:1 en " + nombre, 4, r.get("mainMoles").getAsInt());
            assertEquals("moles 4:1 en " + nombre, 1, r.get("byproductMoles").getAsInt());
            assertEquals("la chance 4:1 debe ser 2500/10000", 2500,
                    Stoichiometry.chanceForByproduct(4, 1, Stoichiometry.MAX_CHANCE));
        }

        // Centrífuga: grava profunda → polvo mineral profundo, subproducto polvo de piedra.
        JsonObject centr = receta("centrifuge_deep_gravel");
        assertEquals("módulo de la centrífuga", CENTRIFUGE, centr.get("module").getAsString());
        assertEquals("erosionflow:deep_gravel", item(centr, "ingredient"));
        assertEquals("erosionflow:deep_mineral_dust", item(centr, "result"));
        assertEquals("base profunda espejo de la común", 4000, centr.get("resultChance").getAsInt());
        assertEquals("erosionflow:stone_dust", item(centr, "byproduct"));

        // Centrífuga de grava común: polvo mineral al 40% (línea vanilla).
        JsonObject centrComun = receta("centrifuge_gravel");
        assertEquals("módulo de la centrífuga común", CENTRIFUGE, centrComun.get("module").getAsString());
        assertEquals("minecraft:gravel", item(centrComun, "ingredient"));
        assertEquals("erosionflow:mineral_dust", item(centrComun, "result"));
        assertEquals(4000, centrComun.get("resultChance").getAsInt());

        // La grava también da arena con polvo de piedra de subproducto.
        JsonObject arena = receta("gravel_to_sand");
        assertEquals("minecraft:sand", item(arena, "result"));
        assertEquals("erosionflow:stone_dust", item(arena, "byproduct"));
    }

    @Test
    public void elVidrio_esProcesoDeLaFundidora_noDeLaTrituradora() throws IOException {
        JsonObject r = receta("sand_to_glass");
        assertEquals("sand→glass es fundición de arena: debe dirigir a la fundidora "
                + "(sin campo module cae a la trituradora y la fundidora jamás la procesa)",
                SMELTER, r.get("module").getAsString());
        assertEquals("duración del vidrio", 300, r.get("duration").getAsInt());
        assertEquals("minecraft:glass", item(r, "result"));
        assertEquals("subproducto capa de CO2", "erosionflow:co2_layer", item(r, "byproduct"));
    }

    @Test
    public void elOroImpuro_seAfinaEnFundidora() throws IOException {
        JsonObject r = receta("impure_gold_to_gold");
        assertEquals(SMELTER, r.get("module").getAsString());
        assertEquals("erosionflow:impure_gold_powder", item(r, "ingredient"));
        assertEquals("minecraft:gold_ingot", item(r, "result"));
        assertEquals(300, r.get("duration").getAsInt());
    }

    @Test
    public void elCoque_saleDelCokeOvenConCreosota() throws IOException {
        JsonObject carbon = receta("coal_to_coke");
        assertEquals("módulo del coque", "erosionflow:scaffold_coke_oven",
                carbon.get("module").getAsString());
        assertEquals("erosionflow:coke", item(carbon, "result"));
        assertEquals("creosota del carbón",
                "erosionflow:creosote_oil", carbon.getAsJsonObject("byproductFluid").get("fluid").getAsString());
        assertEquals(500, carbon.getAsJsonObject("byproductFluid").get("amount").getAsInt());
        // El polvo de carbón da pila mediana + 300 (no coque entero + 500).
        JsonObject polvo = receta("coal_dust_to_coke");
        assertEquals("módulo de la pila", "erosionflow:scaffold_coke_oven",
                polvo.get("module").getAsString());
        assertEquals("erosionflow:medium_coke_pile", item(polvo, "result"));
        assertEquals("creosota del polvo",
                "erosionflow:creosote_oil", polvo.getAsJsonObject("byproductFluid").get("fluid").getAsString());
        assertEquals(300, polvo.getAsJsonObject("byproductFluid").get("amount").getAsInt());
        JsonObject lenya = receta("log_to_charcoal");
        assertEquals("minecraft:charcoal", item(lenya, "result"));
        assertEquals("módulo de la leña", "erosionflow:scaffold_coke_oven",
                lenya.get("module").getAsString());
    }

    @Test
    public void fundicionVainilla_soloHierroYCobre() throws IOException {
        JsonObject hierro = receta("smelt_iron");
        assertEquals("minecraft:smelting", hierro.get("type").getAsString());
        assertEquals("minecraft:iron_ingot", hierro.get("result").getAsString());
        JsonObject cobre = receta("smelt_copper");
        assertEquals("minecraft:copper_ingot", cobre.get("result").getAsString());
    }

    @Test
    public void renovables_arcillaYAguaLimpia_sinCreosota() throws IOException {
        // Tierra + agua → arcilla renovable (ladrillos de la coquera).
        JsonObject arcilla = receta("wash_dirt_to_clay");
        assertEquals("módulo de la arcilla", WASHER, arcilla.get("module").getAsString());
        assertEquals("ingrediente renovable", "minecraft:dirt", item(arcilla, "ingredient"));
        assertEquals("dos bolas por tierra", 2, arcilla.getAsJsonObject("result").get("count").getAsInt());
        assertEquals("consume agua", "minecraft:water",
                arcilla.getAsJsonObject("fluidInput").get("fluid").getAsString());
        assertEquals("devuelve agua sucia", "erosionflow:dirty_water",
                arcilla.getAsJsonObject("byproductFluid").get("fluid").getAsString());
        // Filtro de carbón: agua sucia → limpia, el carbón se consume y deja lodo.
        JsonObject filtro = receta("filter_charcoal");
        assertEquals("módulo del filtro", WASHER, filtro.get("module").getAsString());
        assertEquals("filtro consumible", "minecraft:charcoal", item(filtro, "ingredient"));
        assertEquals("entra agua sucia", "erosionflow:dirty_water",
                filtro.getAsJsonObject("fluidInput").get("fluid").getAsString());
        assertEquals("sale agua limpia", "minecraft:water",
                filtro.getAsJsonObject("byproductFluid").get("fluid").getAsString());
        assertEquals("el filtro deja sedimento", "erosionflow:stone_dust", item(filtro, "result"));
    }

    @Test
    public void compactado_4a1_enLaCompactadora() throws IOException {
        assertEquals("módulo del polvo de piedra", COMPACTOR,
                receta("compress_stone_dust").get("module").getAsString());
        assertEquals("4 polvo → roca", 4, receta("compress_stone_dust").get("consume").getAsInt());
        assertEquals("minecraft:cobblestone", item(receta("compress_stone_dust"), "result"));
        assertEquals("módulo del polvo mineral", COMPACTOR,
                receta("compress_mineral_dust").get("module").getAsString());
        assertEquals("4 mineral → pizarra picada", 4,
                receta("compress_mineral_dust").get("consume").getAsInt());
        assertEquals("minecraft:cobbled_deepslate", item(receta("compress_mineral_dust"), "result"));
        assertEquals("módulo de la arena", COMPACTOR,
                receta("compress_sand").get("module").getAsString());
        assertEquals("4 arena → arenisca", 4, receta("compress_sand").get("consume").getAsInt());
        assertEquals("minecraft:sandstone", item(receta("compress_sand"), "result"));
        assertEquals("módulo de la pizarra", COMPACTOR,
                receta("compress_deepslate").get("module").getAsString());
        assertEquals("4 pizarra → labrada", 4, receta("compress_deepslate").get("consume").getAsInt());
        assertEquals("minecraft:chiseled_deepslate", item(receta("compress_deepslate"), "result"));
        assertEquals("minecraft:deepslate", item(receta("compress_deepslate"), "ingredient"));
    }

    @Test
    public void lineaProfunda_pizarraAGravaProfunda() throws IOException {
        // Pizarra --trituradora--> picada (como piedra-->roca en superficie).
        JsonObject picada = receta("deepslate_to_cobbled");
        assertEquals("minecraft:deepslate", item(picada, "ingredient"));
        assertEquals("minecraft:cobbled_deepslate", item(picada, "result"));
        assertEquals("erosionflow:stone_dust", item(picada, "byproduct"));
        assertEquals(200, picada.get("duration").getAsInt());
        // Picada --trituradora--> grava profunda (ya no la grabada).
        JsonObject r = receta("deepslate_to_gravel");
        assertEquals("erosionflow:deep_gravel", item(r, "result"));
        assertEquals("minecraft:cobbled_deepslate", item(r, "ingredient"));
    }

    @Test
    public void gravaProfunda_loteriaDeExtras() throws IOException {
        // Espejo de la común en la centrífuga: arcilla 25%, mineral 25%, pedernal 50%.
        JsonObject arcilla = receta("deep_gravel_to_clay");
        assertEquals("módulo de la arcilla profunda", CENTRIFUGE, arcilla.get("module").getAsString());
        assertEquals("erosionflow:deep_gravel", item(arcilla, "ingredient"));
        assertEquals("minecraft:clay_ball", item(arcilla, "result"));
        assertEquals(2500, arcilla.get("resultChance").getAsInt());
        JsonObject mineral = receta("deep_gravel_to_mineral");
        assertEquals("módulo del mineral profundo", CENTRIFUGE, mineral.get("module").getAsString());
        assertEquals("erosionflow:deep_gravel", item(mineral, "ingredient"));
        assertEquals("erosionflow:deep_mineral_dust", item(mineral, "result"));
        assertEquals(2500, mineral.get("resultChance").getAsInt());
        JsonObject pedernal = receta("deep_gravel_to_flint");
        assertEquals("módulo del pedernal profundo", CENTRIFUGE, pedernal.get("module").getAsString());
        assertEquals("erosionflow:deep_gravel", item(pedernal, "ingredient"));
        assertEquals("minecraft:flint", item(pedernal, "result"));
        assertEquals(5000, pedernal.get("resultChance").getAsInt());
    }

    @Test
    public void gravaComun_loteriaDeExtras() throws IOException {
        // En la centrífuga (ya no en la trituradora): arcilla 25%, mineral 25%, pedernal 50%.
        JsonObject arcilla = receta("gravel_to_clay");
        assertEquals("módulo de la arcilla", CENTRIFUGE, arcilla.get("module").getAsString());
        assertEquals("minecraft:clay_ball", item(arcilla, "result"));
        assertEquals(2500, arcilla.get("resultChance").getAsInt());
        JsonObject mineral = receta("gravel_to_mineral");
        assertEquals("módulo del mineral", CENTRIFUGE, mineral.get("module").getAsString());
        assertEquals("erosionflow:mineral_dust", item(mineral, "result"));
        assertEquals(2500, mineral.get("resultChance").getAsInt());
        JsonObject pedernal = receta("gravel_to_flint");
        assertEquals("módulo del pedernal", CENTRIFUGE, pedernal.get("module").getAsString());
        assertEquals("minecraft:flint", item(pedernal, "result"));
        assertEquals(5000, pedernal.get("resultChance").getAsInt());
    }
}
