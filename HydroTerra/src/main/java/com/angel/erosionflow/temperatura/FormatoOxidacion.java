package com.angel.erosionflow.temperatura;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * H3-F20: línea común de tooltip/Jade «Oxidación: X % · cascarilla».
 * Localizada en en_us/es_es/es_mx (es_mx = es_es).
 */
public final class FormatoOxidacion {

    private FormatoOxidacion() {}

    public static int porcentajeVisible(double oxidacionPct) {
        if (!(oxidacionPct > 0.0) || !Double.isFinite(oxidacionPct)) return 0;
        long v = Math.round(oxidacionPct);
        if (v <= 0) v = 1;
        return (int) Math.min(100, v);
    }

    public static Component linea(double oxidacionPct) {
        return Component.translatable("tooltip.erosionflow.oxidacion",
                        porcentajeVisible(oxidacionPct))
                .withStyle(ChatFormatting.GRAY);
    }
}
