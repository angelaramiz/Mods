package com.angel.erosionflow.cobre;

import com.angel.erosionflow.ErosionFlow;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Desgaste de filo por uso real (H18-F2-C4): cada bloque roto con una
 * herramienta de cobre o bronce en la mano principal resta filo. No hay
 * desgaste por tiempo: las herramientas no pierden filo si no se usan.
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HerramientasCobreEventos {
    private HerramientasCobreEventos() {}

    @SubscribeEvent
    public static void alRomperBloque(BlockEvent.BreakEvent event) {
        var player = event.getPlayer();
        if (player == null) return;
        ItemStack herramienta = player.getMainHandItem();
        if (herramienta.isEmpty()) return;
        String id = com.angel.erosionflow.temperatura.Termica.idItem(herramienta);
        if (!FiloHerramienta.esHerramientaAfilable(id)) return;
        FiloHerramienta.usar(herramienta);
    }
}
