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
    public static void onRegisterRenderers(net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(
                com.angel.erosionflow.registry.EFBlockEntities.MOLD.get(), MoldRenderer::new);
        event.registerBlockEntityRenderer(
                com.angel.erosionflow.registry.EFBlockEntities.CASTING_CHANNEL.get(), CanalColadaRenderer::new);
        event.registerBlockEntityRenderer(
                com.angel.erosionflow.registry.EFBlockEntities.BESSEMER_CONTROLLER.get(), BessemerRenderer::new);
    }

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
            // H3: blocks con textura de fondo transparente (fuelle, crisoles, moldes)
            for (var block : new net.minecraft.world.level.block.Block[]{
                    EFBlocks.BELLOWS.get(), EFBlocks.CRUCIBLE.get(), EFBlocks.REFRACTORY_CRUCIBLE.get(),
                    EFBlocks.MOLD_INGOT.get(), EFBlocks.MOLD_PLATE.get(), EFBlocks.MOLD_BLOCK.get(),
                    EFBlocks.CASTING_CHANNEL.get(), EFBlocks.BESSEMER_MOUTH.get()}) {
                ItemBlockRenderTypes.setRenderLayer(block, RenderType.cutout());
            }
        });
    }
}
