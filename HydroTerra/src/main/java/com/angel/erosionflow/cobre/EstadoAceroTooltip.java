package com.angel.erosionflow.cobre;

import com.angel.erosionflow.ErosionFlow;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Muestra en el tooltip del producto de acero su estado (H12-F2 / H3-F11). */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class EstadoAceroTooltip {
    private EstadoAceroTooltip() {}

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        String estado = EstadoAcero.leer(stack);
        if (estado == null || estado.isEmpty()) return;
        event.getToolTip().add(Component.translatable(EstadoAcero.claveTraduccion(estado))
                .withStyle(EstadoAcero.EN_SU_PUNTO.equals(estado) ? ChatFormatting.GREEN : ChatFormatting.RED));
    }
}
