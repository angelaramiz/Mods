package com.angel.erosionflow.blocks;

import com.angel.erosionflow.atmos.AtmosGas;

/**
 * Regla pura de concentración/fusión (estilo 2048) para los bloques de
 * concentración. Sin dependencias Minecraft: testeable sin juego.
 */
public final class ConcentrationRule {
    /** Nivel máximo: a partir de aquí ya no fusiona. */
    public static final int MAX_LEVEL = 4;
    /** Capas de nieve que colapsan en concentración 1. */
    public static final int LAYERS_TO_COMPACT = 8;

    private ConcentrationRule() {}

    /** Dos bloques se fusionan si son del mismo gas, mismo nivel y no tope. */
    public static boolean shouldMerge(AtmosGas a, int levelA, AtmosGas b, int levelB) {
        return a == b && levelA == levelB && levelA >= 1 && levelA < MAX_LEVEL;
    }

    public static int mergedLevel(int level) {
        return Math.min(MAX_LEVEL, level + 1);
    }

    /** 8 capas con presión (tier ≥2) colapsan a concentración 1. */
    public static boolean shouldCompact(int layers, int tier) {
        return layers >= LAYERS_TO_COMPACT && tier >= 2;
    }
}
