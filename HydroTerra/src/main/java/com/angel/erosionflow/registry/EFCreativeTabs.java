package com.angel.erosionflow.registry;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.EFBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Pestaña creativa propia del mod (icono = controlador). */
public class EFCreativeTabs {
    private EFCreativeTabs() {}

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ErosionFlow.MODID);

    public static final RegistryObject<CreativeModeTab> EROSIONFLOW = TABS.register("erosionflow",
            () -> CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                    .title(Component.translatable("itemGroup.erosionflow"))
                    .icon(() -> new ItemStack(EFBlocks.SCAFFOLD_CONTROLLER.get()))
                    .displayItems((params, output) -> {
                        output.accept(EFBlocks.SCAFFOLD_CONTROLLER.get());
                        output.accept(EFBlocks.SCAFFOLD_CRUSHER.get());
                        output.accept(EFBlocks.SCAFFOLD_SMELTER.get());
                        output.accept(EFBlocks.SCAFFOLD_WASHER.get());
                        output.accept(EFBlocks.SCAFFOLD_CENTRIFUGE.get());
                        output.accept(EFBlocks.SCAFFOLD_COKE_OVEN.get());
                        output.accept(EFBlocks.SCAFFOLD_COMPACTOR.get());
                        output.accept(EFBlocks.SCAFFOLD_BOILER.get());
                        output.accept(EFBlocks.SCAFFOLD_FUNNEL.get());
                        output.accept(EFBlocks.SCAFFOLD_OUTPUT_FUNNEL.get());
                        output.accept(EFBlocks.PRIMITIVE_SUPPORT.get());
                        output.accept(EFBlocks.SCAFFOLD_FRAME.get());
                        output.accept(EFBlocks.SCAFFOLD_FLUID_INPUT.get());
                        output.accept(EFBlocks.SCAFFOLD_FLUID_OUTPUT.get());
                        output.accept(EFBlocks.BASIC_FLUID_TANK.get());
                        output.accept(EFBlocks.FLUID_PUMP.get());
                        output.accept(EFBlocks.SCAFFOLD_AIR_PUMP.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.STONE_DUST.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.STONE_DUST.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.COPPER_PLATE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.IRON_PLATE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.MINERAL_DUST.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.DEEP_MINERAL_DUST.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.DEEP_GRAVEL.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.COAL_POWDER.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.COKE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.IRON_POWDER.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.COPPER_POWDER.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.TIN_POWDER.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.BAUXITE_POWDER.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.MAGNESIUM_POWDER.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.IMPURE_GOLD_POWDER.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.SILVER_POWDER.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.LEAD_POWDER.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.ZINC_POWDER.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.NICKEL_POWDER.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.COBALT_POWDER.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.SALT.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.MEDIUM_COKE_PILE.get());
                        output.accept(
                                com.angel.erosionflow.registry.EFItems.SMALL_URANIUM_OXIDE_PILE.get());
                        // H1-F2: lingotes y bloques de estaño, plomo, zinc y plata.
                        output.accept(com.angel.erosionflow.registry.EFItems.TIN_INGOT.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.LEAD_INGOT.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.ZINC_INGOT.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.SILVER_INGOT.get());
                        output.accept(EFBlocks.TIN_BLOCK.get());
                        output.accept(EFBlocks.LEAD_BLOCK.get());
                        output.accept(EFBlocks.ZINC_BLOCK.get());
                        output.accept(EFBlocks.SILVER_BLOCK.get());
                        // H1-F3: formas de las aleaciones (bronce, latón y acero).
                        output.accept(com.angel.erosionflow.registry.EFItems.BRONZE_INGOT.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.BRASS_INGOT.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.STEEL_INGOT.get());
                        output.accept(EFBlocks.BRONZE_BLOCK.get());
                        output.accept(EFBlocks.BRASS_BLOCK.get());
                        output.accept(EFBlocks.STEEL_BLOCK.get());
                        // H3-F3: ladrillos refractarios (3 niveles) y fuelle.
                        output.accept(EFBlocks.FIRE_CLAY_BRICKS.get());
                        output.accept(EFBlocks.SILICA_BRICKS.get());
                        output.accept(EFBlocks.MAGNESIA_BRICKS.get());
                        output.accept(EFBlocks.BELLOWS.get());
                        // H3-F6: escoria y gota fundida.
                        output.accept(EFBlocks.SLAG_BLOCK.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.SLAG.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.MOLTEN_DROP.get());
                        // H3-F13 adenda: pepitas que suelta el flujo no-fuente al solidificar.
                        output.accept(com.angel.erosionflow.items.ItemPepitaMetal.crear("iron", 1));
                        output.accept(com.angel.erosionflow.items.ItemPepitaMetal.crear("copper", 1));
                        // H3-F7: crisol, moldes, láminas y aluminio.
                        output.accept(EFBlocks.CRUCIBLE.get());
                        output.accept(EFBlocks.REFRACTORY_CRUCIBLE.get());
                        output.accept(EFBlocks.MOLD_INGOT.get());
                        output.accept(EFBlocks.MOLD_PLATE.get());
                        output.accept(EFBlocks.MOLD_BLOCK.get());
                        output.accept(EFBlocks.ALUMINUM_BLOCK.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.GOLD_PLATE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.ALUMINUM_PLATE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.BRONZE_PLATE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.BRASS_PLATE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.STEEL_PLATE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.TIN_PLATE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.LEAD_PLATE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.ZINC_PLATE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.SILVER_PLATE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.ALUMINUM_INGOT.get());
                        // H3-F8: herramientas de forja, protección y espada.
                        output.accept(com.angel.erosionflow.registry.EFItems.HAMMER.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.TONGS.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.GLOVES.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.STEEL_SWORD.get());
                        // H3-F9: prendas de protección radiante.
                        output.accept(com.angel.erosionflow.registry.EFItems.LEATHER_APRON.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.INSULATED_SUIT.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.THERMAL_SUIT.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.ACID_WATER_BUCKET.get());
                        output.accept(EFBlocks.CO2_LAYER.get());
                        output.accept(EFBlocks.CH4_LAYER.get());
                        output.accept(EFBlocks.N2O_LAYER.get());
                        output.accept(EFBlocks.SO2_LAYER.get());
                        output.accept(EFBlocks.HFC_LAYER.get());
                        output.accept(EFBlocks.SF6_LAYER.get());
                        output.accept(EFBlocks.STEAM_LAYER.get());
                        output.accept(EFBlocks.CO2_CONC.get());
                        output.accept(EFBlocks.CH4_CONC.get());
                        output.accept(EFBlocks.N2O_CONC.get());
                        output.accept(EFBlocks.SO2_CONC.get());
                        output.accept(EFBlocks.HFC_CONC.get());
                        output.accept(EFBlocks.SF6_CONC.get());
                        output.accept(EFBlocks.STEAM_CONC.get());
                        output.accept(EFBlocks.ACID_PUDDLE.get());
                        output.accept(EFBlocks.COARSE_GRAVEL.get());
                        output.accept(EFBlocks.ACID_MUD.get());
                        // H6-F3: chimeneas, filtros y residuo de azufre.
                        output.accept(EFBlocks.CHIMNEY_BRICK.get());
                        output.accept(EFBlocks.CHIMNEY_FIRE_CLAY.get());
                        output.accept(EFBlocks.CHIMNEY_SILICA.get());
                        output.accept(EFBlocks.CHIMNEY_MAGNESIA.get());
                        output.accept(EFBlocks.FILTER_ASH.get());
                        output.accept(EFBlocks.FILTER_SULFUR.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.SULFUR_RESIDUE.get());
                        // H6-F4: máscara antigás.
                        output.accept(com.angel.erosionflow.registry.EFItems.MASK.get());
                        // H18-F1: pila de carbonización, horno de arcilla y minerales con grado.
                        output.accept(EFBlocks.CARBONIZATION_PILE.get());
                        output.accept(EFBlocks.CLAY_KILN.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.NATIVE_COPPER_POBRE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.NATIVE_COPPER_NORMAL.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.NATIVE_COPPER_RICO.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.MALACHITE_POBRE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.MALACHITE_NORMAL.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.MALACHITE_RICO.get());
                        // H18-F2: molde de barra, piedra de afilar, barra, herramientas de cobre y bronce (creativo).
                        output.accept(EFBlocks.MOLD_BAR.get());
                        output.accept(EFBlocks.WHETSTONE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.COPPER_BAR.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.COPPER_PICKAXE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.COPPER_AXE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.COPPER_SHOVEL.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.COPPER_HOE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.COPPER_HAMMER.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.BRONZE_PICKAXE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.BRONZE_AXE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.BRONZE_SHOVEL.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.BRONZE_HOE.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.BRONZE_HAMMER.get());
                        // H18-F4: caliza, menas con grado, manchas, roca fracturada y cuaderno de rocas.
                        output.accept(EFBlocks.LIMESTONE.get());
                        output.accept(EFBlocks.MALACHITE_ORE.get());
                        output.accept(EFBlocks.NATIVE_COPPER_ORE.get());
                        output.accept(EFBlocks.MALACHITE_STAIN.get());
                        output.accept(EFBlocks.FRACTURED_ROCK.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.ROCK_NOTEBOOK.get());
                        // H1-F6: nuevas menas, indicadores y piezas con grado.
                        for (String id : new String[]{"cassiterite", "hematite", "coal", "gold",
                                "galena", "sphalerite", "argentite", "bauxite"}) {
                            output.accept(switch (id) {
                                case "cassiterite" -> EFBlocks.CASSITERITE_ORE.get();
                                case "hematite" -> EFBlocks.HEMATITE_ORE.get();
                                case "coal" -> EFBlocks.COAL_ORE.get();
                                case "gold" -> EFBlocks.GOLD_ORE.get();
                                case "galena" -> EFBlocks.GALENA_ORE.get();
                                case "sphalerite" -> EFBlocks.SPHALERITE_ORE.get();
                                case "argentite" -> EFBlocks.ARGENTITE_ORE.get();
                                default -> EFBlocks.BAUXITE_ORE.get();
                            });
                            output.accept(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                                    new net.minecraft.resources.ResourceLocation("erosionflow", id + "_pobre")));
                            output.accept(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                                    new net.minecraft.resources.ResourceLocation("erosionflow", id + "_normal")));
                            output.accept(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                                    new net.minecraft.resources.ResourceLocation("erosionflow", id + "_rico")));
                        }
                        output.accept(EFBlocks.MALACHITE_FRAGMENT.get());
                        output.accept(EFBlocks.NATIVE_COPPER_STAIN.get());
                        output.accept(EFBlocks.NATIVE_COPPER_FRAGMENT.get());
                        output.accept(EFBlocks.CASSITERITE_STAIN.get());
                        output.accept(EFBlocks.CASSITERITE_FRAGMENT.get());
                        output.accept(EFBlocks.HEMATITE_STAIN.get());
                        output.accept(EFBlocks.HEMATITE_FRAGMENT.get());
                        output.accept(EFBlocks.COAL_STAIN.get());
                        output.accept(EFBlocks.COAL_FRAGMENT.get());
                        output.accept(EFBlocks.GOLD_STAIN.get());
                        output.accept(EFBlocks.GOLD_FRAGMENT.get());
                        output.accept(EFBlocks.GALENA_STAIN.get());
                        output.accept(EFBlocks.GALENA_FRAGMENT.get());
                        output.accept(EFBlocks.SPHALERITE_STAIN.get());
                        output.accept(EFBlocks.SPHALERITE_FRAGMENT.get());
                        output.accept(EFBlocks.ARGENTITE_STAIN.get());
                        output.accept(EFBlocks.ARGENTITE_FRAGMENT.get());
                        output.accept(EFBlocks.BAUXITE_STAIN.get());
                        output.accept(EFBlocks.BAUXITE_FRAGMENT.get());
                        // H3-F11: canal de colada y cucharón (con metal de muestra en creativo).
                        output.accept(EFBlocks.CASTING_CHANNEL.get());
                        output.accept(com.angel.erosionflow.registry.EFItems.CASTING_LADLE.get());
                        ItemStack cucharonCobre = new ItemStack(com.angel.erosionflow.registry.EFItems.CASTING_LADLE.get());
                        com.angel.erosionflow.items.CucharonColada.setContenidoPepitas(cucharonCobre, "copper", 81, 1300, "");
                        output.accept(cucharonCobre);
                        ItemStack cucharonAcero = new ItemStack(com.angel.erosionflow.registry.EFItems.CASTING_LADLE.get());
                        com.angel.erosionflow.items.CucharonColada.setContenidoPepitas(cucharonAcero, "steel", 81, 1500, "");
                        output.accept(cucharonAcero);
                        // H12-F2: convertidor Bessemer, revestimiento, boca, válvula, soplador y arrabio de muestra.
                        output.accept(EFBlocks.RIVETED_STEEL_PLATE.get());
                        output.accept(EFBlocks.BESSEMER_CONTROLLER.get());
                        output.accept(EFBlocks.BESSEMER_AIR_BOX.get());
                        output.accept(EFBlocks.BESSEMER_TUYERE.get());
                        output.accept(EFBlocks.BESSEMER_MOUTH.get());
                        output.accept(EFBlocks.BESSEMER_VALVE.get());
                        output.accept(EFBlocks.BESSEMER_SLAG_OUTLET.get());
                        output.accept(EFBlocks.STEAM_BLOWER.get());
                        ItemStack cucharonArrabio = new ItemStack(com.angel.erosionflow.registry.EFItems.CASTING_LADLE.get());
                        com.angel.erosionflow.items.CucharonColada.setContenido(cucharonArrabio,
                                com.angel.erosionflow.bessemer.Arrabio.ID, 1296,
                                com.angel.erosionflow.bessemer.Arrabio.TEMP_ENTREGA_C, "");
                        output.accept(cucharonArrabio);
                        ItemStack cucharonAceroListo = new ItemStack(com.angel.erosionflow.registry.EFItems.CASTING_LADLE.get());
                        com.angel.erosionflow.items.CucharonColada.setContenido(cucharonAceroListo,
                                "steel", 1296, 1500,
                                com.angel.erosionflow.cobre.EstadoAcero.EN_SU_PUNTO);
                        output.accept(cucharonAceroListo);
                        // H18-F5: marco de cobre, remaches y controlador de marcos.
                        output.accept(com.angel.erosionflow.registry.EFItems.COPPER_RIVET.get());
                        output.accept(EFBlocks.COPPER_FRAME.get());
                        output.accept(EFBlocks.FRAME_CONTROLLER.get());
                    })
                    .build());
}
