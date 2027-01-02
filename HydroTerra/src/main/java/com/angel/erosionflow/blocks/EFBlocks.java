package com.angel.erosionflow.blocks;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.atmos.AtmosGas;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Bloques del mod. De momento solo las capas de smog (una por gas).
 */
public class EFBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ErosionFlow.MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ErosionFlow.MODID);

    public static final RegistryObject<Block> CO2_LAYER = registerLayer("co2_layer", MapColor.COLOR_GRAY, AtmosGas.CO2);
    public static final RegistryObject<Block> CH4_LAYER = registerLayer("ch4_layer", MapColor.COLOR_GREEN, AtmosGas.CH4);
    public static final RegistryObject<Block> N2O_LAYER = registerLayer("n2o_layer", MapColor.COLOR_LIGHT_BLUE, AtmosGas.N2O);
    public static final RegistryObject<Block> SO2_LAYER = registerLayer("so2_layer", MapColor.COLOR_YELLOW, AtmosGas.SO2);
    public static final RegistryObject<Block> HFC_LAYER = registerLayer("hfc_layer", MapColor.COLOR_CYAN, AtmosGas.HFC);
    public static final RegistryObject<Block> SF6_LAYER = registerLayer("sf6_layer", MapColor.COLOR_PURPLE, AtmosGas.SF6);
    public static final RegistryObject<Block> STEAM_LAYER = registerLayer("steam_layer", MapColor.COLOR_LIGHT_BLUE, AtmosGas.STEAM);

    public static final RegistryObject<Block> ACID_PUDDLE = registerSimple("acid_puddle",
            () -> new AcidPuddleBlock());

    public static final RegistryObject<Block> ACID_MUD = BLOCKS.register("acid_mud",
            () -> new AcidMudFluidBlock(com.angel.erosionflow.registry.EFFluids.ACID_MUD));
    static {
        ITEMS.register("acid_mud",
                () -> new BlockItem(ACID_MUD.get(), new Item.Properties()));
    }

    /** Agua ácida (sin item de bloque: los fluidos no se apilan; la cubeta va aparte). */
    public static final RegistryObject<Block> ACID_WATER = BLOCKS.register("acid_water",
            () -> new AcidWaterBlock(com.angel.erosionflow.registry.EFFluids.ACID_WATER));

    public static final RegistryObject<Block> COARSE_GRAVEL = registerSimple("coarse_gravel",
            () -> new Block(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE).strength(0.7F)
                    .sound(net.minecraft.world.level.block.SoundType.GRAVEL)));

    public static final RegistryObject<Block> CO2_CONC = registerConc("co2_concentration", MapColor.COLOR_GRAY, AtmosGas.CO2);
    public static final RegistryObject<Block> CH4_CONC = registerConc("ch4_concentration", MapColor.COLOR_GREEN, AtmosGas.CH4);
    public static final RegistryObject<Block> N2O_CONC = registerConc("n2o_concentration", MapColor.COLOR_LIGHT_BLUE, AtmosGas.N2O);
    public static final RegistryObject<Block> SO2_CONC = registerConc("so2_concentration", MapColor.COLOR_YELLOW, AtmosGas.SO2);
    public static final RegistryObject<Block> HFC_CONC = registerConc("hfc_concentration", MapColor.COLOR_CYAN, AtmosGas.HFC);
    public static final RegistryObject<Block> SF6_CONC = registerConc("sf6_concentration", MapColor.COLOR_PURPLE, AtmosGas.SF6);
    public static final RegistryObject<Block> STEAM_CONC = registerConc("steam_concentration", MapColor.COLOR_LIGHT_BLUE, AtmosGas.STEAM);

    public static final RegistryObject<Block> SCAFFOLD_CONTROLLER = registerSimple("scaffold_controller",
            () -> new ScaffoldControllerBlock());

    public static final RegistryObject<Block> SCAFFOLD_CRUSHER = registerSimple("scaffold_crusher",
            () -> new ScaffoldCrusherBlock());

    public static final RegistryObject<Block> SCAFFOLD_SMELTER = registerSimple("scaffold_smelter",
            () -> new ScaffoldSmelterBlock());

    public static final RegistryObject<Block> SCAFFOLD_WASHER = registerSimple("scaffold_washer",
            () -> new ScaffoldWasherBlock());

    public static final RegistryObject<Block> SCAFFOLD_CENTRIFUGE = registerSimple("scaffold_centrifuge",
            () -> new ScaffoldCentrifugeBlock());

    public static final RegistryObject<Block> SCAFFOLD_COKE_OVEN = registerSimple("scaffold_coke_oven",
            () -> new ScaffoldCokeOvenBlock());

    public static final RegistryObject<Block> SCAFFOLD_COMPACTOR = registerSimple("scaffold_compactor",
            () -> new ScaffoldCompactorBlock());

    public static final RegistryObject<Block> SCAFFOLD_BOILER = registerSimple("scaffold_boiler",
            () -> new ScaffoldBoilerBlock());

    public static final RegistryObject<Block> SCAFFOLD_AIR_PUMP = registerSimple("scaffold_air_pump",
            () -> new ScaffoldAirPumpBlock());

    public static final RegistryObject<Block> SCAFFOLD_FUNNEL = registerSimple("scaffold_funnel",
            () -> new ScaffoldFunnelBlock());

    public static final RegistryObject<Block> SCAFFOLD_OUTPUT_FUNNEL = registerSimple("scaffold_output_funnel",
            () -> new ScaffoldOutputFunnelBlock());

    public static final RegistryObject<Block> PRIMITIVE_SUPPORT = registerSimple("primitive_support",
            () -> new PrimitiveSupportBlock());

    public static final RegistryObject<Block> SCAFFOLD_FRAME = registerSimple("scaffold_frame",
            () -> new ScaffoldFrameBlock());

    public static final RegistryObject<Block> SCAFFOLD_FLUID_INPUT = registerSimple("scaffold_fluid_input",
            () -> new ScaffoldFluidPortBlock());

    public static final RegistryObject<Block> SCAFFOLD_FLUID_OUTPUT = registerSimple("scaffold_fluid_output",
            () -> new ScaffoldFluidPortBlock());

    public static final RegistryObject<Block> BASIC_FLUID_TANK = registerSimple("basic_fluid_tank",
            () -> new BasicFluidTankBlock());

    public static final RegistryObject<Block> FLUID_PUMP = registerSimple("fluid_pump",
            () -> new FluidPumpBlock());

    // Bloques de metal (H1-F2): forma BLOQUE de estaño, plomo, zinc y plata.
    public static final RegistryObject<Block> TIN_BLOCK = registerMetalBlock("tin_block");
    public static final RegistryObject<Block> LEAD_BLOCK = registerMetalBlock("lead_block");
    public static final RegistryObject<Block> ZINC_BLOCK = registerMetalBlock("zinc_block");
    public static final RegistryObject<Block> SILVER_BLOCK = registerMetalBlock("silver_block");
    // Bloques de las aleaciones de H1-F3: bronce, latón y acero.
    public static final RegistryObject<Block> BRONZE_BLOCK = registerMetalBlock("bronze_block");
    public static final RegistryObject<Block> BRASS_BLOCK = registerMetalBlock("brass_block");
    public static final RegistryObject<Block> STEEL_BLOCK = registerMetalBlock("steel_block");

    // H3-F3: tres niveles de ladrillo refractario (aislamiento) y fuelle manual.
    public static final RegistryObject<Block> FIRE_CLAY_BRICKS = registerSimple("fire_clay_bricks",
            () -> new Block(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.CLAY).strength(2.0F, 6.0F)
                    .sound(net.minecraft.world.level.block.SoundType.STONE)
                    .requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> SILICA_BRICKS = registerSimple("silica_bricks",
            () -> new Block(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.QUARTZ).strength(2.5F, 7.0F)
                    .sound(net.minecraft.world.level.block.SoundType.STONE)
                    .requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> MAGNESIA_BRICKS = registerSimple("magnesia_bricks",
            () -> new Block(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY).strength(3.0F, 8.0F)
                    .sound(net.minecraft.world.level.block.SoundType.STONE)
                    .requiresCorrectToolForDrops()));
    // H3-F6: escoria (bloque e ítem sin valor metálico).
    // H3-F7: crisol de terracota/refractario, moldes y bloque de aluminio.
    public static final RegistryObject<Block> CRUCIBLE = registerSimple("crucible",
            () -> new CrucibleBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE).strength(2.0F, 4.0F)
                    .sound(net.minecraft.world.level.block.SoundType.STONE).noOcclusion(), false));
    public static final RegistryObject<Block> REFRACTORY_CRUCIBLE = registerSimple("refractory_crucible",
            () -> new CrucibleBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY).strength(3.0F, 8.0F)
                    .sound(net.minecraft.world.level.block.SoundType.STONE).noOcclusion(), true));
    public static final RegistryObject<Block> MOLD_INGOT = registerSimple("mold_ingot",
            () -> new MoldBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY).strength(1.8F, 3.0F)
                    .sound(net.minecraft.world.level.block.SoundType.STONE).noOcclusion(), MoldBlock.Tipo.LINGOTE));
    public static final RegistryObject<Block> MOLD_PLATE = registerSimple("mold_plate",
            () -> new MoldBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY).strength(1.8F, 3.0F)
                    .sound(net.minecraft.world.level.block.SoundType.STONE).noOcclusion(), MoldBlock.Tipo.LAMINA));
    public static final RegistryObject<Block> MOLD_BLOCK = registerSimple("mold_block",
            () -> new MoldBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY).strength(2.0F, 3.5F)
                    .sound(net.minecraft.world.level.block.SoundType.STONE).noOcclusion(), MoldBlock.Tipo.BLOQUE));
    public static final RegistryObject<Block> ALUMINUM_BLOCK = registerMetalBlock("aluminum_block");
    public static final RegistryObject<Block> SLAG_BLOCK = registerSimple("slag_block",
            () -> new Block(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY).strength(1.5F, 6.0F)
                    .sound(net.minecraft.world.level.block.SoundType.STONE)
                    .requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> BELLOWS = registerSimple("bellows",
            () -> new BellowsBlock(bellowsProperties()));
    // H18-F1: pila de carbonización y horno de arcilla.
    public static final RegistryObject<Block> CARBONIZATION_PILE = registerSimple("carbonization_pile",
            () -> new CarbonizationPileBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(1.2F, 2.0F)
                    .sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion()));
    public static final RegistryObject<Block> CLAY_KILN = registerSimple("clay_kiln",
            () -> new ClayKilnBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE).strength(2.0F, 4.0F)
                    .sound(net.minecraft.world.level.block.SoundType.STONE)
                    .requiresCorrectToolForDrops()));
    // H18-F2: molde abierto para barras y piedra de afilar.
    public static final RegistryObject<Block> MOLD_BAR = registerSimple("mold_bar",
            () -> new MoldBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY).strength(1.8F, 3.0F)
                    .sound(net.minecraft.world.level.block.SoundType.STONE).noOcclusion(), MoldBlock.Tipo.BARRA));
    public static final RegistryObject<Block> WHETSTONE = registerSimple("whetstone",
            () -> new WhetstoneBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE).strength(1.6F, 3.0F)
                    .sound(net.minecraft.world.level.block.SoundType.STONE)));
    // H18-F4: caliza, menas de cobre con grado, manchas superficiales y roca fracturada.
    public static final RegistryObject<Block> LIMESTONE = registerSimple("limestone",
            () -> new Block(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SAND).strength(1.5F, 3.0F)
                    .sound(net.minecraft.world.level.block.SoundType.STONE)
                    .requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> MALACHITE_ORE = registerSimple("malachite_ore",
            () -> new OreCobreBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SAND).strength(3.0F, 3.0F)
                    .sound(net.minecraft.world.level.block.SoundType.STONE)
                    .requiresCorrectToolForDrops(),
                    com.angel.erosionflow.cobre.MineralesCobre.Tipo.MALAQUITA));
    public static final RegistryObject<Block> NATIVE_COPPER_ORE = registerSimple("native_copper_ore",
            () -> new OreCobreBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK).strength(3.0F, 3.0F)
                    .sound(net.minecraft.world.level.block.SoundType.STONE)
                    .requiresCorrectToolForDrops(),
                    com.angel.erosionflow.cobre.MineralesCobre.Tipo.NATIVO));
    public static final RegistryObject<Block> MALACHITE_STAIN = registerSimple("malachite_stain",
            () -> new Block(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.EMERALD).strength(0.6F)
                    .sound(net.minecraft.world.level.block.SoundType.GRASS)));
    // H1-F6: resto de menas con grado y sus indicadores superficiales (mancha + fragmento).
    public static final RegistryObject<Block> CASSITERITE_ORE = registerOre("cassiterite_ore",
            com.angel.erosionflow.cobre.Rocas.Mineral.CASITERITA, MapColor.METAL);
    public static final RegistryObject<Block> HEMATITE_ORE = registerOre("hematite_ore",
            com.angel.erosionflow.cobre.Rocas.Mineral.HEMATITA, MapColor.COLOR_RED);
    public static final RegistryObject<Block> COAL_ORE = registerOre("coal_ore",
            com.angel.erosionflow.cobre.Rocas.Mineral.CARBON, MapColor.COLOR_BLACK);
    public static final RegistryObject<Block> GOLD_ORE = registerOre("gold_ore",
            com.angel.erosionflow.cobre.Rocas.Mineral.ORO, MapColor.GOLD);
    public static final RegistryObject<Block> GALENA_ORE = registerOre("galena_ore",
            com.angel.erosionflow.cobre.Rocas.Mineral.GALENA, MapColor.COLOR_GRAY);
    public static final RegistryObject<Block> SPHALERITE_ORE = registerOre("sphalerite_ore",
            com.angel.erosionflow.cobre.Rocas.Mineral.ESFALERITA, MapColor.COLOR_BROWN);
    public static final RegistryObject<Block> ARGENTITE_ORE = registerOre("argentite_ore",
            com.angel.erosionflow.cobre.Rocas.Mineral.ARGENTITA, MapColor.QUARTZ);
    public static final RegistryObject<Block> BAUXITE_ORE = registerOre("bauxite_ore",
            com.angel.erosionflow.cobre.Rocas.Mineral.BAUXITA, MapColor.TERRACOTTA_WHITE);
    public static final RegistryObject<Block> MALACHITE_FRAGMENT = registerIndicator("malachite_fragment", MapColor.EMERALD);
    public static final RegistryObject<Block> NATIVE_COPPER_STAIN = registerIndicator("native_copper_stain", MapColor.COLOR_ORANGE);
    public static final RegistryObject<Block> NATIVE_COPPER_FRAGMENT = registerIndicator("native_copper_fragment", MapColor.COLOR_ORANGE);
    public static final RegistryObject<Block> CASSITERITE_STAIN = registerIndicator("cassiterite_stain", MapColor.QUARTZ);
    public static final RegistryObject<Block> CASSITERITE_FRAGMENT = registerIndicator("cassiterite_fragment", MapColor.QUARTZ);
    public static final RegistryObject<Block> HEMATITE_STAIN = registerIndicator("hematite_stain", MapColor.COLOR_RED);
    public static final RegistryObject<Block> HEMATITE_FRAGMENT = registerIndicator("hematite_fragment", MapColor.COLOR_RED);
    public static final RegistryObject<Block> COAL_STAIN = registerIndicator("coal_stain", MapColor.COLOR_LIGHT_GRAY);
    public static final RegistryObject<Block> COAL_FRAGMENT = registerIndicator("coal_fragment", MapColor.COLOR_LIGHT_GRAY);
    public static final RegistryObject<Block> GOLD_STAIN = registerIndicator("gold_stain", MapColor.GOLD);
    public static final RegistryObject<Block> GOLD_FRAGMENT = registerIndicator("gold_fragment", MapColor.GOLD);
    public static final RegistryObject<Block> GALENA_STAIN = registerIndicator("galena_stain", MapColor.COLOR_LIGHT_GRAY);
    public static final RegistryObject<Block> GALENA_FRAGMENT = registerIndicator("galena_fragment", MapColor.COLOR_LIGHT_GRAY);
    public static final RegistryObject<Block> SPHALERITE_STAIN = registerIndicator("sphalerite_stain", MapColor.SAND);
    public static final RegistryObject<Block> SPHALERITE_FRAGMENT = registerIndicator("sphalerite_fragment", MapColor.SAND);
    public static final RegistryObject<Block> ARGENTITE_STAIN = registerIndicator("argentite_stain", MapColor.QUARTZ);
    public static final RegistryObject<Block> ARGENTITE_FRAGMENT = registerIndicator("argentite_fragment", MapColor.QUARTZ);
    public static final RegistryObject<Block> BAUXITE_STAIN = registerIndicator("bauxite_stain", MapColor.TERRACOTTA_WHITE);
    public static final RegistryObject<Block> BAUXITE_FRAGMENT = registerIndicator("bauxite_fragment", MapColor.TERRACOTTA_WHITE);
    public static final RegistryObject<Block> FRACTURED_ROCK = registerSimple("fractured_rock",
            () -> new Block(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE).strength(1.5F, 3.0F)
                    .sound(net.minecraft.world.level.block.SoundType.STONE)
                    .requiresCorrectToolForDrops()));
    // H3-F17: bloques parciales recuperables (plancha 9-80 pepitas y
    // salpicadura 1-8 pepitas) por metal; sin BlockEntity ni NBT propio.
    public static final java.util.Map<String, RegistryObject<Block>> METAL_PARCIAL =
            new java.util.LinkedHashMap<>();
    static {
        for (String m : com.angel.erosionflow.temperatura.FormasMetal.METALES) {
            METAL_PARCIAL.put(m, BLOCKS.register("metal_parcial_" + m,
                    () -> new MetalParcialBlock(m,
                            net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                                    .mapColor(MapColor.METAL).strength(3.0F, 6.0F)
                                    .sound(net.minecraft.world.level.block.SoundType.METAL)
                                    .noOcclusion())));
        }
    }

    /** Bloque parcial registrado para un material (null si no existe). */
    public static Block parcial(String materialId) {
        RegistryObject<Block> r = materialId == null ? null : METAL_PARCIAL.get(materialId);
        return r == null ? null : r.get();
    }

    // H18-F5: marco de cobre (bloque normal sin BE) y controlador mínimo de estructuras.
    public static final RegistryObject<Block> COPPER_FRAME = registerFrame("copper_frame",
            () -> new CopperFrameBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE).strength(3.0F, 6.0F)
                    .sound(net.minecraft.world.level.block.SoundType.METAL)
                    .requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> FRAME_CONTROLLER = registerSimple("frame_controller",
            () -> new FrameControllerBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE).strength(2.5F, 5.0F)
                    .sound(net.minecraft.world.level.block.SoundType.METAL)));

    // H3-F11: canal de colada abierto revestido con ladrillo de arcilla refractaria (nivel 1).
    public static final RegistryObject<Block> CASTING_CHANNEL = registerSimple("casting_channel",
            () -> new CanalColadaBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.CLAY).strength(2.0F, 6.0F)
                    .sound(net.minecraft.world.level.block.SoundType.STONE)
                    .noOcclusion().requiresCorrectToolForDrops()));

    // H12-F2: convertidor Bessemer fijo (placas de acero remachadas + revestimiento de sílice).
    public static final RegistryObject<Block> RIVETED_STEEL_PLATE = registerSimple("riveted_steel_plate",
            () -> new Block(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(4.0F, 8.0F)
                    .sound(net.minecraft.world.level.block.SoundType.METAL)
                    .requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> BESSEMER_AIR_BOX = registerSimple("bessemer_air_box",
            () -> new Block(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.0F, 7.0F)
                    .sound(net.minecraft.world.level.block.SoundType.METAL)
                    .requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> BESSEMER_TUYERE = registerSimple("bessemer_tuyere",
            () -> new Block(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY).strength(3.0F, 7.0F)
                    .sound(net.minecraft.world.level.block.SoundType.METAL)
                    .requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> BESSEMER_SLAG_OUTLET = registerSimple("bessemer_slag_outlet",
            () -> new Block(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY).strength(3.0F, 7.0F)
                    .sound(net.minecraft.world.level.block.SoundType.METAL)
                    .requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> BESSEMER_CONTROLLER = registerSimple("bessemer_controller",
            () -> new BessemerControllerBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.5F, 8.0F)
                    .sound(net.minecraft.world.level.block.SoundType.METAL)
                    .lightLevel(st -> st.hasProperty(BessemerControllerBlock.LLAMA)
                            && st.getValue(BessemerControllerBlock.LLAMA) > 0 ? 9 : 0)
                    .requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> BESSEMER_MOUTH = registerSimple("bessemer_mouth",
            () -> new BessemerMouthBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(2.5F, 6.0F)
                    .sound(net.minecraft.world.level.block.SoundType.METAL)
                    .noOcclusion().requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> BESSEMER_VALVE = registerSimple("bessemer_valve",
            () -> new BessemerValveBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(2.5F, 6.0F)
                    .sound(net.minecraft.world.level.block.SoundType.METAL)
                    .requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> STEAM_BLOWER = registerSimple("steam_blower",
            () -> new SteamBlowerBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(2.5F, 6.0F)
                    .sound(net.minecraft.world.level.block.SoundType.METAL)
                    .requiresCorrectToolForDrops()));

    private static RegistryObject<Block> registerFrame(String name, java.util.function.Supplier<Block> sup) {
        RegistryObject<Block> block = BLOCKS.register(name, sup);
        ITEMS.register(name, () -> new com.angel.erosionflow.items.ItemMarcoCobre(block.get(), new Item.Properties()));
        return block;
    }

    // H6-F3: chimeneas apilables (4 variantes por era) y filtros (2 eras).
    public static final RegistryObject<Block> CHIMNEY_BRICK = registerSimple("chimney_brick",
            () -> new ChimeneaBlock(com.angel.erosionflow.atmos.EraContaminacion.CHIMENEA_LADRILLO,
                    chimeneaProps(MapColor.COLOR_RED)));
    public static final RegistryObject<Block> CHIMNEY_FIRE_CLAY = registerSimple("chimney_fire_clay",
            () -> new ChimeneaBlock(com.angel.erosionflow.atmos.EraContaminacion.CHIMENEA_ARCILLA,
                    chimeneaProps(MapColor.COLOR_ORANGE)));
    public static final RegistryObject<Block> CHIMNEY_SILICA = registerSimple("chimney_silica",
            () -> new ChimeneaBlock(com.angel.erosionflow.atmos.EraContaminacion.CHIMENEA_SILICE,
                    chimeneaProps(MapColor.QUARTZ)));
    public static final RegistryObject<Block> CHIMNEY_MAGNESIA = registerSimple("chimney_magnesia",
            () -> new ChimeneaBlock(com.angel.erosionflow.atmos.EraContaminacion.CHIMENEA_MAGNESITA,
                    chimeneaProps(MapColor.COLOR_GRAY)));
    public static final RegistryObject<Block> FILTER_ASH = registerSimple("filter_ash",
            () -> new FiltroBlock(com.angel.erosionflow.atmos.Filtros.TipoFiltro.CENIZA,
                    filtroProps(MapColor.METAL)));
    public static final RegistryObject<Block> FILTER_SULFUR = registerSimple("filter_sulfur",
            () -> new FiltroBlock(com.angel.erosionflow.atmos.Filtros.TipoFiltro.AZUFRE,
                    filtroProps(MapColor.COLOR_LIGHT_BLUE)));

    private static net.minecraft.world.level.block.state.BlockBehaviour.Properties chimeneaProps(MapColor color) {
        return net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                .mapColor(color).strength(2.0F, 6.0F)
                .sound(net.minecraft.world.level.block.SoundType.STONE)
                .requiresCorrectToolForDrops();
    }

    private static net.minecraft.world.level.block.state.BlockBehaviour.Properties filtroProps(MapColor color) {
        return net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                .mapColor(color).strength(3.0F, 7.0F)
                .sound(net.minecraft.world.level.block.SoundType.METAL)
                .requiresCorrectToolForDrops();
    }

    /** Propiedades del fuelle (H6-F0): sin oclusión para que no deje ver un parche de cielo debajo. */
    public static net.minecraft.world.level.block.state.BlockBehaviour.Properties bellowsProperties() {
        return net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD).strength(1.6F, 3.0F)
                .sound(net.minecraft.world.level.block.SoundType.WOOD)
                .noOcclusion();
    }

    private static RegistryObject<Block> registerMetalBlock(String name) {
        RegistryObject<Block> block = BLOCKS.register(name, () -> new Block(
                net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                        .mapColor(MapColor.METAL)
                        .strength(5.0F, 6.0F)
                        .sound(net.minecraft.world.level.block.SoundType.METAL)
                        .requiresCorrectToolForDrops()));
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    private static RegistryObject<Block> registerOre(String name,
            com.angel.erosionflow.cobre.Rocas.Mineral mineral, MapColor color) {
        return registerSimple(name, () -> new OreMineralBlock(
                net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                        .mapColor(color).strength(3.0F, 3.0F)
                        .sound(net.minecraft.world.level.block.SoundType.STONE)
                        .requiresCorrectToolForDrops(), mineral));
    }

    private static RegistryObject<Block> registerIndicator(String name, MapColor color) {
        return registerSimple(name, () -> new Block(
                net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                        .mapColor(color).strength(0.6F)
                        .sound(net.minecraft.world.level.block.SoundType.GRASS)));
    }

    private static RegistryObject<Block> registerSimple(String name, java.util.function.Supplier<Block> sup) {
        RegistryObject<Block> block = BLOCKS.register(name, sup);
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    private static RegistryObject<Block> registerConc(String name, MapColor color, AtmosGas gas) {
        RegistryObject<Block> block = BLOCKS.register(name,
                () -> new GasConcentrationBlock(GasConcentrationBlock.props(color), gas));
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    private static RegistryObject<Block> registerLayer(String name, MapColor color, AtmosGas gas) {
        RegistryObject<Block> block = BLOCKS.register(name,
                () -> new SmogLayerBlock(SmogLayerBlock.props(color), gas));
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }
}
