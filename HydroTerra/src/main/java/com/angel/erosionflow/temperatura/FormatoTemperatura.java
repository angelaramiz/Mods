package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.Material;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Formato común de las líneas de temperatura (H3-F2 / H3-F12):
 * «Temperatura: 1,120 °C · naranja», con nombre y color según la tabla
 * continua de {@link EscalaBrilloTermico}. Siempre construye componentes
 * traducibles anidados para que el cliente los resuelva en su idioma.
 */
public final class FormatoTemperatura {

    private FormatoTemperatura() {}

    /** Componente traducible del nombre de color (con estilo legible). */
    public static MutableComponent colorConColor(EscalaBrilloTermico.Tramo tramo) {
        return Component.translatable(tramo.translationKey())
                .withStyle(Style.EMPTY.withColor(EscalaBrilloTermico.colorTexto(tramo)));
    }

    /** Estado en texto para sólidos: metales escalados según su fusión. */
    public static MutableComponent estadoSolido(double tempC, Material material) {
        return colorConColor(EscalaBrilloTermico.tramo(tempC, material));
    }

    /** Estado en texto para lava, fluidos y metales ya líquidos: temperatura absoluta. */
    public static MutableComponent estadoAbsoluto(double tempC) {
        return colorConColor(EscalaBrilloTermico.tramoAbsoluto(tempC));
    }

    /** Estado en texto para metal líquido: «fundido · <color absoluto>». */
    public static MutableComponent estadoFundido(double tempC) {
        EscalaBrilloTermico.Tramo tramo = EscalaBrilloTermico.tramoAbsoluto(tempC);
        int color = EscalaBrilloTermico.colorTexto(tramo);
        return Component.translatable("estado.erosionflow.fundido_color",
                        Component.translatable(tramo.translationKey()))
                .withStyle(Style.EMPTY.withColor(color));
    }

    /** Estado anterior (mecánico) conservado solo por compatibilidad de API. */
    public static MutableComponent estadoConColor(EstadoTermico estado) {
        return Component.translatable(estado.translationKey())
                .withStyle(Style.EMPTY.withColor(estado.color() & 0xFFFFFF));
    }

    /** Estado de una línea de temperatura: sólido o líquido (absoluto). */
    public static MutableComponent estado(double tempC, Material material, boolean liquido) {
        return liquido ? estadoFundido(tempC) : estadoSolido(tempC, material);
    }

    /** «Temperatura: 1,120 °C · naranja» para un sólido (escala por metal). */
    public static Component linea(double tempC, Material material) {
        return lineaConEstado(tempC, estadoSolido(tempC, material));
    }

    /** Igual que {@link #linea} pero para metal ya líquido (color absoluto). */
    public static Component lineaFundida(double tempC, Material material) {
        return lineaConEstado(tempC, estadoFundido(tempC));
    }

    /** Línea de fluido en tanque (metal fundido): color absoluto. */
    public static Component lineaFluido(double tempC, Material material) {
        return Component.translatable("jade.erosionflow.fluido",
                        ModeloTemperatura.formatearCelsius(tempC), estadoFundido(tempC))
                .withStyle(ChatFormatting.GRAY);
    }

    private static Component lineaConEstado(double tempC, Component estado) {
        return Component.translatable("tooltip.erosionflow.temperatura",
                        ModeloTemperatura.formatearCelsius(tempC), estado)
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
