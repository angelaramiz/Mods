package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.atmos.Efectos;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.FoliageColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Hojas pardas con contaminación baja (H6-F4): tinte visual por chunk en el
 * cliente. No reemplaza ni destruye hojas del mundo; al limpiarse el aire el
 * color vuelve automáticamente al original.
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ColoresHojas {
    @SubscribeEvent
    public static void onRegisterBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> {
            if (tintIndex != 0) return -1;
            int base;
            if (state.is(Blocks.BIRCH_LEAVES)) {
                base = FoliageColor.getBirchColor();
            } else if (state.is(Blocks.SPRUCE_LEAVES)) {
                base = FoliageColor.getEvergreenColor();
            } else if (state.is(Blocks.MANGROVE_LEAVES)) {
                base = level != null && pos != null
                        ? BiomeColors.getAverageFoliageColor(level, pos)
                        : FoliageColor.getMangroveColor();
            } else {
                base = level != null && pos != null
                        ? BiomeColors.getAverageFoliageColor(level, pos)
                        : FoliageColor.getDefaultColor();
            }
            if (level == null || pos == null) return base;
            Efectos.Config cfg = EfectosCliente.config();
            if (!Efectos.hayHojasPardas(ClientAirCache.levels(new ChunkPos(pos)), cfg)) return base;
            return Efectos.colorHoja(base, ClientAirCache.levels(new ChunkPos(pos)), cfg);
        },
                Blocks.OAK_LEAVES, Blocks.SPRUCE_LEAVES, Blocks.BIRCH_LEAVES,
                Blocks.JUNGLE_LEAVES, Blocks.ACACIA_LEAVES, Blocks.DARK_OAK_LEAVES,
                Blocks.MANGROVE_LEAVES, Blocks.CHERRY_LEAVES,
                Blocks.AZALEA_LEAVES, Blocks.FLOWERING_AZALEA_LEAVES);
    }
}
