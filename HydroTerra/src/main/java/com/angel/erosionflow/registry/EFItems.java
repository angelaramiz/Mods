package com.angel.erosionflow.registry;

import com.angel.erosionflow.ErosionFlow;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Ítems sueltos del mod (polvos minerales estilo SlimeFun). Cada id lleva su
 * textura propia en {@code assets/erosionflow/textures/item/<id>.png},
 * generada proceduralmente (semilla fija). El contrato de arte lo
 * verifica {@code resources.ItemResourceTest}.
 */
public class EFItems {
    private EFItems() {}

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ErosionFlow.MODID);

    private static RegistryObject<Item> dust(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties()));
    }

    // Intermedios de la cadena grava→polvo→lavado.
    public static final RegistryObject<Item> STONE_DUST = dust("stone_dust");
    public static final RegistryObject<Item> MINERAL_DUST = dust("mineral_dust");
    public static final RegistryObject<Item> DEEP_MINERAL_DUST = dust("deep_mineral_dust");
    public static final RegistryObject<Item> DEEP_GRAVEL = dust("deep_gravel");
    public static final RegistryObject<Item> COAL_POWDER = dust("coal_powder");

    // Combustible del coke oven.
    public static final RegistryObject<Item> COKE = dust("coke");
    // Pila mediana de coque (del polvo de carbón + 300 creosota): arde como el coque.
    public static final RegistryObject<Item> MEDIUM_COKE_PILE = dust("medium_coke_pile");

    // Sal del agua evaporada (subproducto de la caldera; futura HCl).
    public static final RegistryObject<Item> SALT = dust("salt");

    // Polvos de la línea superficial (piedra labrada → polvo de piedra → lavado).
    public static final RegistryObject<Item> IRON_POWDER = dust("iron_powder");
    public static final RegistryObject<Item> COPPER_POWDER = dust("copper_powder");
    public static final RegistryObject<Item> TIN_POWDER = dust("tin_powder");
    public static final RegistryObject<Item> BAUXITE_POWDER = dust("bauxite_powder");
    public static final RegistryObject<Item> MAGNESIUM_POWDER = dust("magnesium_powder");
    public static final RegistryObject<Item> IMPURE_GOLD_POWDER = dust("impure_gold_powder");

    // Polvos de la línea profunda (pizarra → polvo mineral → lavado).
    public static final RegistryObject<Item> SILVER_POWDER = dust("silver_powder");
    public static final RegistryObject<Item> LEAD_POWDER = dust("lead_powder");
    public static final RegistryObject<Item> ZINC_POWDER = dust("zinc_powder");
    public static final RegistryObject<Item> NICKEL_POWDER = dust("nickel_powder");
    public static final RegistryObject<Item> COBALT_POWDER = dust("cobalt_powder");

    // Láminas prensadas en la compactadora (material de máquinas de tier 2):
    // 2 lingotes → 1 lámina, espejo del mecanizado GT/Create Metallurgy.
    public static final RegistryObject<Item> IRON_PLATE = dust("iron_plate");
    public static final RegistryObject<Item> COPPER_PLATE = dust("copper_plate");

    // Pila pequeña de óxido de uranio (lavado profundo al 4%): se almacena
    // sin uso, como los demás polvos sin lingote.
    public static final RegistryObject<Item> SMALL_URANIUM_OXIDE_PILE = dust("small_uranium_oxide_pile");

    // Lingotes de la línea metálica (H1-F2): estaño, plomo, zinc y plata.
    // Sus bloques viven en EFBlocks; la conversión 9 lingotes <-> 1 bloque es
    // la única vía de crafteo (sin atajos desde mena ni polvo).
    public static final RegistryObject<Item> TIN_INGOT = dust("tin_ingot");
    public static final RegistryObject<Item> LEAD_INGOT = dust("lead_ingot");
    public static final RegistryObject<Item> ZINC_INGOT = dust("zinc_ingot");
    public static final RegistryObject<Item> SILVER_INGOT = dust("silver_ingot");

    // Lingotes de las aleaciones de H1-F3: bronce, latón y acero.
    public static final RegistryObject<Item> BRONZE_INGOT = dust("bronze_ingot");
    public static final RegistryObject<Item> BRASS_INGOT = dust("brass_ingot");
    public static final RegistryObject<Item> STEEL_INGOT = dust("steel_ingot");

    // H6-F3: residuo de azufre de los filtros (azufre capturado del SO2).
    public static final RegistryObject<Item> SULFUR_RESIDUE = dust("sulfur_residue");

    // H18-F2: barra de cobre, herramientas de cobre y set mínimo de bronce (solo creativo).
    public static final RegistryObject<Item> COPPER_RIVET = dust("copper_rivet");
    public static final RegistryObject<Item> COPPER_BAR = dust("copper_bar");
    public static final RegistryObject<Item> COPPER_PICKAXE = ITEMS.register("copper_pickaxe",
            () -> new com.angel.erosionflow.items.HerramientasCobre.Pico(
                    com.angel.erosionflow.cobre.AtributosHerramientas.Metal.COBRE, new Item.Properties()));
    public static final RegistryObject<Item> COPPER_AXE = ITEMS.register("copper_axe",
            () -> new com.angel.erosionflow.items.HerramientasCobre.Hacha(
                    com.angel.erosionflow.cobre.AtributosHerramientas.Metal.COBRE, new Item.Properties()));
    public static final RegistryObject<Item> COPPER_SHOVEL = ITEMS.register("copper_shovel",
            () -> new com.angel.erosionflow.items.HerramientasCobre.Pala(
                    com.angel.erosionflow.cobre.AtributosHerramientas.Metal.COBRE, new Item.Properties()));
    public static final RegistryObject<Item> COPPER_HOE = ITEMS.register("copper_hoe",
            () -> new com.angel.erosionflow.items.HerramientasCobre.Azada(
                    com.angel.erosionflow.cobre.AtributosHerramientas.Metal.COBRE, new Item.Properties()));
    public static final RegistryObject<Item> COPPER_HAMMER = ITEMS.register("copper_hammer",
            () -> new com.angel.erosionflow.items.HerramientasCobre.Martillo(
                    com.angel.erosionflow.cobre.AtributosHerramientas.Metal.COBRE, new Item.Properties()));
    public static final RegistryObject<Item> BRONZE_PICKAXE = ITEMS.register("bronze_pickaxe",
            () -> new com.angel.erosionflow.items.HerramientasCobre.Pico(
                    com.angel.erosionflow.cobre.AtributosHerramientas.Metal.BRONCE, new Item.Properties()));
    public static final RegistryObject<Item> BRONZE_AXE = ITEMS.register("bronze_axe",
            () -> new com.angel.erosionflow.items.HerramientasCobre.Hacha(
                    com.angel.erosionflow.cobre.AtributosHerramientas.Metal.BRONCE, new Item.Properties()));
    public static final RegistryObject<Item> BRONZE_SHOVEL = ITEMS.register("bronze_shovel",
            () -> new com.angel.erosionflow.items.HerramientasCobre.Pala(
                    com.angel.erosionflow.cobre.AtributosHerramientas.Metal.BRONCE, new Item.Properties()));
    public static final RegistryObject<Item> BRONZE_HOE = ITEMS.register("bronze_hoe",
            () -> new com.angel.erosionflow.items.HerramientasCobre.Azada(
                    com.angel.erosionflow.cobre.AtributosHerramientas.Metal.BRONCE, new Item.Properties()));
    public static final RegistryObject<Item> BRONZE_HAMMER = ITEMS.register("bronze_hammer",
            () -> new com.angel.erosionflow.items.HerramientasCobre.Martillo(
                    com.angel.erosionflow.cobre.AtributosHerramientas.Metal.BRONCE, new Item.Properties()));

    // H3-F11: cucharón de colada (transporta metal fundido con temperatura).
    public static final RegistryObject<Item> CASTING_LADLE = ITEMS.register("casting_ladle",
            () -> new com.angel.erosionflow.items.CucharonColada(
                    new Item.Properties().stacksTo(1).fireResistant()));

    // H18-F4: cuaderno de rocas.
    public static final RegistryObject<Item> ROCK_NOTEBOOK = ITEMS.register("rock_notebook",
            () -> new com.angel.erosionflow.items.CuadernoRocasItem(new Item.Properties().stacksTo(1)));

    // H18-F1: minerales de cobre con grado (cobre nativo y malaquita).
    public static final RegistryObject<Item> NATIVE_COPPER_POBRE = dust("native_copper_pobre");
    public static final RegistryObject<Item> NATIVE_COPPER_NORMAL = dust("native_copper_normal");
    public static final RegistryObject<Item> NATIVE_COPPER_RICO = dust("native_copper_rico");
    public static final RegistryObject<Item> MALACHITE_POBRE = dust("malachite_pobre");
    public static final RegistryObject<Item> MALACHITE_NORMAL = dust("malachite_normal");
    public static final RegistryObject<Item> MALACHITE_RICO = dust("malachite_rico");

    // H1-F6: piezas de mineral con grado para el resto de menas (bloque -> pieza).
    public static final RegistryObject<Item> CASSITERITE_POBRE = dust("cassiterite_pobre");
    public static final RegistryObject<Item> CASSITERITE_NORMAL = dust("cassiterite_normal");
    public static final RegistryObject<Item> CASSITERITE_RICO = dust("cassiterite_rico");
    public static final RegistryObject<Item> HEMATITE_POBRE = dust("hematite_pobre");
    public static final RegistryObject<Item> HEMATITE_NORMAL = dust("hematite_normal");
    public static final RegistryObject<Item> HEMATITE_RICO = dust("hematite_rico");
    public static final RegistryObject<Item> COAL_POBRE = dust("coal_pobre");
    public static final RegistryObject<Item> COAL_NORMAL = dust("coal_normal");
    public static final RegistryObject<Item> COAL_RICO = dust("coal_rico");
    public static final RegistryObject<Item> GOLD_POBRE = dust("gold_pobre");
    public static final RegistryObject<Item> GOLD_NORMAL = dust("gold_normal");
    public static final RegistryObject<Item> GOLD_RICO = dust("gold_rico");
    public static final RegistryObject<Item> GALENA_POBRE = dust("galena_pobre");
    public static final RegistryObject<Item> GALENA_NORMAL = dust("galena_normal");
    public static final RegistryObject<Item> GALENA_RICO = dust("galena_rico");
    public static final RegistryObject<Item> SPHALERITE_POBRE = dust("sphalerite_pobre");
    public static final RegistryObject<Item> SPHALERITE_NORMAL = dust("sphalerite_normal");
    public static final RegistryObject<Item> SPHALERITE_RICO = dust("sphalerite_rico");
    public static final RegistryObject<Item> ARGENTITE_POBRE = dust("argentite_pobre");
    public static final RegistryObject<Item> ARGENTITE_NORMAL = dust("argentite_normal");
    public static final RegistryObject<Item> ARGENTITE_RICO = dust("argentite_rico");
    public static final RegistryObject<Item> BAUXITE_POBRE = dust("bauxite_pobre");
    public static final RegistryObject<Item> BAUXITE_NORMAL = dust("bauxite_normal");
    public static final RegistryObject<Item> BAUXITE_RICO = dust("bauxite_rico");

    // H6-F4: máscara antigás (protege del aire contaminado en la cabeza).
    public static final RegistryObject<Item> MASK = ITEMS.register("mask",
            () -> new com.angel.erosionflow.items.ItemMascara(new Item.Properties().stacksTo(1)));

    // H3-F6: escoria (sin valor metálico) y gota de metal fundido (conserva
    // material y mB cuando un lingote/lámina se funde en lava).
    public static final RegistryObject<Item> SLAG = ITEMS.register("slag",
            () -> new Item(new Item.Properties().fireResistant()));
    public static final RegistryObject<Item> MOLTEN_DROP = ITEMS.register("molten_drop",
            () -> new com.angel.erosionflow.items.ItemGotaFundida(
                    new Item.Properties().fireResistant()));
    // H3-F13 adenda: pepita de metal que suelta el flujo no-fuente al solidificar.
    public static final RegistryObject<Item> METAL_NUGGET = ITEMS.register("metal_nugget",
            () -> new com.angel.erosionflow.items.ItemPepitaMetal(
                    new Item.Properties().fireResistant()));

    // H3-F7: láminas para los metales fundibles y aluminio (sin ruta desde bauxita).
    public static final RegistryObject<Item> GOLD_PLATE = dust("gold_plate");
    public static final RegistryObject<Item> ALUMINUM_PLATE = dust("aluminum_plate");
    public static final RegistryObject<Item> BRONZE_PLATE = dust("bronze_plate");
    public static final RegistryObject<Item> BRASS_PLATE = dust("brass_plate");
    public static final RegistryObject<Item> STEEL_PLATE = dust("steel_plate");
    public static final RegistryObject<Item> TIN_PLATE = dust("tin_plate");
    public static final RegistryObject<Item> LEAD_PLATE = dust("lead_plate");
    public static final RegistryObject<Item> ZINC_PLATE = dust("zinc_plate");
    public static final RegistryObject<Item> SILVER_PLATE = dust("silver_plate");
    public static final RegistryObject<Item> ALUMINUM_INGOT = dust("aluminum_ingot");

    // H3-F20: cascarilla de óxido recuperable y lima simple para limpiarla.
    public static final RegistryObject<Item> CASCARILLA_HIERRO = ITEMS.register("cascarilla_hierro",
            () -> new com.angel.erosionflow.items.ItemCascarilla(new Item.Properties(),
                    "cascarilla de hierro"));
    public static final RegistryObject<Item> OXIDO_COBRE = ITEMS.register("oxido_cobre",
            () -> new com.angel.erosionflow.items.ItemCascarilla(new Item.Properties(),
                    "óxido de cobre"));
    public static final RegistryObject<Item> CASCARILLA_METAL = ITEMS.register("cascarilla_metal",
            () -> new com.angel.erosionflow.items.ItemCascarilla(new Item.Properties(),
                    "cascarilla metálica"));
    public static final RegistryObject<Item> LIMA = ITEMS.register("lima",
            () -> new Item(new Item.Properties().durability(128)));

    // H3-F8: martillo, tenazas, guantes y espada de acero.
    public static final RegistryObject<Item> HAMMER = ITEMS.register("hammer",
            () -> new com.angel.erosionflow.items.ItemTermico(
                    new Item.Properties().durability(128),
                    com.angel.erosionflow.items.ItemTermico.Tipo.MARTILLO));
    public static final RegistryObject<Item> TONGS = ITEMS.register("tongs",
            () -> new com.angel.erosionflow.items.ItemTermico(
                    new Item.Properties().durability(128),
                    com.angel.erosionflow.items.ItemTermico.Tipo.TENAZAS));
    public static final RegistryObject<Item> GLOVES = ITEMS.register("gloves",
            () -> new com.angel.erosionflow.items.ItemTermico(
                    new Item.Properties().durability(128),
                    com.angel.erosionflow.items.ItemTermico.Tipo.GUANTES));
    public static final RegistryObject<Item> STEEL_SWORD = ITEMS.register("steel_sword",
            () -> new com.angel.erosionflow.items.ItemEspadaAcero(
                    net.minecraft.world.item.Tiers.IRON, 3, -2.4F, new Item.Properties()));

    // H3-F9: prendas de protección radiante.
    public static final RegistryObject<Item> LEATHER_APRON = ITEMS.register("leather_apron",
            () -> new com.angel.erosionflow.items.ItemPrendaTermica(
                    new Item.Properties().stacksTo(1),
                    com.angel.erosionflow.temperatura.RadiacionTermica.Prenda.DELANTAL));
    public static final RegistryObject<Item> INSULATED_SUIT = ITEMS.register("insulated_suit",
            () -> new com.angel.erosionflow.items.ItemPrendaTermica(
                    new Item.Properties().stacksTo(1),
                    com.angel.erosionflow.temperatura.RadiacionTermica.Prenda.AISLADO));
    public static final RegistryObject<Item> THERMAL_SUIT = ITEMS.register("thermal_suit",
            () -> new com.angel.erosionflow.items.ItemPrendaTermica(
                    new Item.Properties().stacksTo(1),
                    com.angel.erosionflow.temperatura.RadiacionTermica.Prenda.TERMICO));

    /** Cubeta de ácido (recoge fuentes de agua ácida; dispensadores la sirven: es Dispensible). */
    public static final RegistryObject<Item> ACID_WATER_BUCKET = ITEMS.register("acid_water_bucket",
            () -> new net.minecraft.world.item.BucketItem(
                    com.angel.erosionflow.registry.EFFluids.ACID_WATER.get(),
                    new Item.Properties().craftRemainder(net.minecraft.world.item.Items.BUCKET)
                            .stacksTo(1)));
}
