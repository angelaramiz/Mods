package com.angel.erosionflow.corrode;

/**
 * Decisión pura del ácido líquido: la concentración (1-8) manda.
 * Antes eran capas de charco; ahora es nivel de fluido (misma escala).
 */
public final class PuddleRule {
    private PuddleRule() {}

    /**
     * Concentración desde el LEVEL de bloque del fluido (0-15 vainilla):
     * fuente (0) = 8; fluyendo 1-7 = 7-1; cayendo (8+) = 8 (caudal pleno).
     */
    public static int concForLevel(int legacyLevel) {
        if (legacyLevel <= 0) return 8;
        if (legacyLevel <= 7) return 8 - legacyLevel;
        return 8;
    }

    /** % de corroer lo de abajo por randomTick (capas x 8: 8->64%). */
    public static int corrodePercent(int layers) {
        return Math.max(0, Math.min(8, layers)) * 8;
    }

    /** % de evaporar una capa por randomTick (la lluvia lo conserva). */
    public static int evaporatePercent(int layers, boolean raining) {
        if (layers <= 0) return 0;
        return raining ? 4 : 60;
    }
}
