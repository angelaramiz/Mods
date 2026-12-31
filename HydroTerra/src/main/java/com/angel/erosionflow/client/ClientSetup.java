package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.EFBlocks;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Setup solo-cliente (esta clase jamás se carga en servidor dedicado).
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            net.minecraft.client.gui.screens.MenuScreens.register(
                    com.angel.erosionflow.registry.EFMenus.CONTROLLER.get(), ControllerScreen::new);
            net.minecraft.client.gui.screens.MenuScreens.register(
                    com.angel.erosionflow.registry.EFMenus.HATCH.get(), HatchScreen::new);            for (var block : new net.minecraft.world.level.block.Block[]{
                    EFBlocks.CO2_LAYER.get(), EFBlocks.CH4_LAYER.get(), EFBlocks.N2O_LAYER.get(),
                    EFBlocks.SO2_LAYER.get(), EFBlocks.HFC_LAYER.get(), EFBlocks.SF6_LAYER.get(),
                    EFBlocks.STEAM_LAYER.get()}) {
                ItemBlockRenderTypes.setRenderLayer(block, RenderType.translucent());
            }
            for (var block : new net.minecraft.world.level.block.Block[]{
                    EFBlocks.CO2_CONC.get(), EFBlocks.CH4_CONC.get(), EFBlocks.N2O_CONC.get(),
                    EFBlocks.SO2_CONC.get(), EFBlocks.HFC_CONC.get(), EFBlocks.SF6_CONC.get(),
                    EFBlocks.STEAM_CONC.get()}) {
                ItemBlockRenderTypes.setRenderLayer(block, RenderType.cutout());
            }
        });
    }
}
