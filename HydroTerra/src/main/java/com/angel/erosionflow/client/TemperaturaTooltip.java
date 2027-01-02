package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.temperatura.FormatoTemperatura;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import com.angel.erosionflow.temperatura.Termica;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Tooltip de temperatura en ítems (H3-F2), sin depender de Jade. Solo
 * muestra la línea si el ítem supera la temperatura ambiente; la temperatura
 * actual se calcula al vuelo con la tabla sincronizada del cliente.
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TemperaturaTooltip {

    private TemperaturaTooltip() {}

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;
        long ahora;
        var level = Minecraft.getInstance().level;
        if (level != null) {
            ahora = level.getGameTime();
        } else {
            ahora = stack.getTag() != null ? stack.getTag().getLong(Termica.TAG_TICK) : 0L;
        }
        if (Termica.tieneTemperatura(stack)) {
            double temp = Termica.leerTemperaturaItem(stack, ahora, EFConfig.velocidadTermica());
            if (!ModeloTemperatura.esAmbiente(temp)) {
                Material material = ModeloTemperatura.materialDeObjeto(Termica.idItem(stack),
                        ClientMaterialCache.tabla());
                event.getToolTip().add(FormatoTemperatura.linea(temp, material));
            }
        }
        double oxItem = com.angel.erosionflow.oxidacion.OxidacionNbt.oxidacion(stack);
        if (oxItem > 0.0) {
            event.getToolTip().add(com.angel.erosionflow.temperatura.FormatoOxidacion.linea(oxItem));
        }
        var tratamiento = com.angel.erosionflow.temperatura.TratamientoAcero.leer(stack);
        if (tratamiento != com.angel.erosionflow.temperatura.TratamientoAcero.Tratamiento.NINGUNO) {
            event.getToolTip().add(net.minecraft.network.chat.Component.translatable(
                    "tooltip.erosionflow.tratamiento",
                    net.minecraft.network.chat.Component.translatable(tratamiento.translationKey())));
        }
    }
}
