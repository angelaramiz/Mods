package com.angel.erosionflow.atmos;

/**
 * Gases atmosféricos reales (sin Mekanism, espejo físico): los GEI
 * principales más los industriales adicionales.
 *
 * <p>CO2 domina la combustión (carbón/petróleo/industria); CH4 viene de la
 * pirolisis (gas de coquería) y la ganadería futura; N2O de fertilizantes
 * futuros; SO2 es el ácido que corroe (carbón con azufre, magma); HFC/SF6
 * son refrigerantes/eléctricos industriales (sin emisor aún, para tiers
 * futuros); el vapor de agua es el feedback natural que condensa rápido.</p>
 */
public enum AtmosGas {
    /** Dióxido de carbono: gris cálido, neutro, litifica con humedad (CO2+agua → ácido carbónico leve). */
    CO2(0x5A564E, Affinity.NEUTRAL),
    /** Metano: verdoso pálido, neutro, decae lento (potente a corto plazo). */
    CH4(0x7E9470, Affinity.NEUTRAL),
    /** Óxido nitroso: azul pálido, neutro (fertilizantes, aún sin emisor). */
    N2O(0x8CA6C8, Affinity.NEUTRAL),
    /** Dióxido de azufre: amarillo, ÁCIDO — es el que corroe piedra. */
    SO2(0xC8B22E, Affinity.ACIDIC),
    /** Gases fluorados (HFC/PFC): cian, refrigerantes (aún sin emisor). */
    HFC(0x54C4C4, Affinity.NEUTRAL),
    /** Hexafluoruro de azufre: púrpura, el GEI más potente (aún sin emisor). */
    SF6(0xA05AC8, Affinity.NEUTRAL),
    /** Vapor de agua (H2O): blanquecino, neutro, condensa rápido (la lluvia lo lava). */
    STEAM(0xCFE0E8, Affinity.NEUTRAL),
    /** Monóxido de carbono (H6-F1): gas incoloro/azulado muy tóxico de combustión incompleta. */
    CO(0x8FA2B8, Affinity.NEUTRAL),
    /** Polvo/partículas (H6-F1): marrón, se deposita antes que los gases. */
    DUST(0x9A7B5A, Affinity.NEUTRAL);

    public enum Affinity { NEUTRAL, ACIDIC }

    /** Índice estable para NBT y paquetes (no usar ordinal en disco). */
    public final int index;
    public final int color;
    public final Affinity affinity;

    AtmosGas(int color, Affinity affinity) {
        this.index = ordinal();
        this.color = color;
        this.affinity = affinity;
    }

    public static AtmosGas byIndex(int index) {
        AtmosGas[] values = values();
        if (index < 0 || index >= values.length) return CO2;
        return values[index];
    }
}
