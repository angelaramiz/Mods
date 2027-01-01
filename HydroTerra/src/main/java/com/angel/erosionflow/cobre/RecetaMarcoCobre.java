package com.angel.erosionflow.cobre;

import com.angel.erosionflow.edad.Era;

/**
 * Reglas puras de la fabricación manual del marco de cobre (H18-F5):
 * 3 barras de cobre ajustadas a mano + 4 remaches de cobre (que salen de
 * 1 barra) = 4 barras = 4 lingotes equivalentes, sin pérdida. Solo desde la
 * Edad del Cobre; no acepta mena ni cobre en bruto.
 */
public final class RecetaMarcoCobre {
    private RecetaMarcoCobre() {}

    public static final String ITEM_MARCO = "erosionflow:copper_frame";
    public static final String ITEM_BARRA = "erosionflow:copper_bar";
    public static final String ITEM_REMACHES = "erosionflow:copper_rivet";
    public static final int BARRAS_RECETA = 3;
    public static final int REMACHES_RECETA = 4;
    public static final double LINGOTES_EQUIVALENTES = 4.0;

    public static boolean eraSuficiente(Era era) {
        return era != null && era.esAlMenos(Era.COBRE);
    }

    public static boolean esMarco(String itemId) {
        return ITEM_MARCO.equals(itemId);
    }

    /** ¿Se debe bloquear y devolver ingredientes al intentar fabricar este ítem? */
    public static boolean debeBloquear(String itemId, Era era) {
        return esMarco(itemId) && !eraSuficiente(era);
    }

    /** Barras equivalentes (una barra = un lingote de 144 mB) que consume la receta. */
    public static int barrasEquivalentes() {
        return BARRAS_RECETA + REMACHES_RECETA / MarcoCobreLogica.REMACHES_POR_BARRA;
    }
}
