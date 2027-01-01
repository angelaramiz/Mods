package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.Material;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Formato común de las líneas de temperatura (tooltip de ítem y Jade, H3-F2):
 * «Temperatura: 1,120 °C · al rojo», con palabra y color por estado.
 */
public final class FormatoTemperatura {

    private FormatoTemperatura() {}

    public static MutableComponent estadoConColor(EstadoTermico estado) {
        return Component.translatable(estado.translationKey())
                .withStyle(Style.EMPTY.withColor(estado.color() & 0xFFFFFF));
    }

    /** «Temperatura: 1,120 °C · al rojo». */
    public static Component linea(double tempC, Material material) {
        EstadoTermico estado = ModeloTemperatura.estado(tempC, material);
        return Component.translatable("tooltip.erosionflow.temperatura",
                        ModeloTemperatura.formatearCelsius(tempC), estadoConColor(estado))
                .withStyle(ChatFormatting.GRAY);
    }

    public static Component lineaFluido(double tempC, Material material) {
        EstadoTermico estado = ModeloTemperatura.estado(tempC, material);
        return Component.translatable("jade.erosionflow.fluido",
                        ModeloTemperatura.formatearCelsius(tempC), estadoConColor(estado))
                .withStyle(ChatFormatting.GRAY);
    }

    /** Línea de máquina: máxima y objetivo (°C), cuando existen. */
    public static Component lineaMaquina(double maxC, double objetivoC) {
        return Component.translatable("jade.erosionflow.maquina",
                        ModeloTemperatura.formatearCelsius(maxC),
                        ModeloTemperatura.formatearCelsius(objetivoC))
                .withStyle(ChatFormatting.GRAY);
    }
}
