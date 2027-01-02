package com.angel.erosionflow;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import net.minecraftforge.fml.config.ModConfig;
import com.angel.erosionflow.config.EFConfig;

@Mod(ErosionFlow.MODID)
public class ErosionFlow {
    public static final String MODID = "erosionflow";
    public static final Logger LOGGER = LogManager.getLogger();

    public ErosionFlow() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::commonSetup);
        com.angel.erosionflow.blocks.EFBlocks.BLOCKS.register(modBus);
        com.angel.erosionflow.blocks.EFBlocks.ITEMS.register(modBus);
        com.angel.erosionflow.registry.EFItems.ITEMS.register(modBus);
        com.angel.erosionflow.registry.EFBlockEntities.BLOCK_ENTITIES.register(modBus);
        com.angel.erosionflow.registry.EFFluids.TYPES.register(modBus);
        com.angel.erosionflow.registry.EFFluids.FLUIDS.register(modBus);
        com.angel.erosionflow.registry.EFFluids.MOLTEN_BLOCKS.register(modBus);
        com.angel.erosionflow.registry.EFCreativeTabs.TABS.register(modBus);
        com.angel.erosionflow.recipe.EFRecipes.TYPES.register(modBus);
        com.angel.erosionflow.recipe.EFRecipes.SERIALIZERS.register(modBus);
        com.angel.erosionflow.registry.EFMenus.MENUS.register(modBus);
        com.angel.erosionflow.cobre.ModificadorMenasVanilla.SERIALIZADORES.register(modBus);
        net.minecraftforge.fml.ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, EFConfig.SPEC);
        com.angel.erosionflow.net.Net.init();
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("ErosionFlow: common setup");
    }
}
