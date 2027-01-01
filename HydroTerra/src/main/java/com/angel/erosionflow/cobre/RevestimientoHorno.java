package com.angel.erosionflow.cobre;

/**
 * Vida de campaña del revestimiento del horno de arcilla (H18-F1-C7).
 * El revestimiento se desgasta solo con ciclos de calor reales (una subida
 * de temperatura ambiente a más de 700 °C cuenta como un ciclo, no cada
 * tick). Se avisa con grietas (nivel 0/1/2) y humo, y se repara con arcilla.
 */
public final class RevestimientoHorno {
    private RevestimientoHorno() {}

    public static final int CICLOS_MAX = 16;
    public static final int REPARACION_POR_ARCILLA = 4;
    public static final double UMBRAL_CICLO_C = 700.0;
    public static final double UMBRAL_ENFRIADO_C = 300.0;

    public static int normalizarCiclos(int usados, int max) {
        int m = Math.max(1, max);
        return Math.max(0, Math.min(m, usados));
    }

    /** Nivel de grietas 0 (entero), 1 (agrietado) o 2 (muy agrietado). */
    public static int grietas(int usados, int max) {
        int m = Math.max(1, max);
        double ratio = normalizarCiclos(usados, m) / (double) m;
        if (ratio >= 0.80) return 2;
        if (ratio >= 0.50) return 1;
        return 0;
    }

    /** {@code true} si este tick térmico inicia un ciclo de calor nuevo. */
    public static boolean iniciaCiclo(boolean yaEnCiclo, double tempC) {
        return !yaEnCiclo && tempC >= UMBRAL_CICLO_C;
    }

    /** {@code true} si el horno se ha enfriado lo bastante para rearmar el ciclo. */
    public static boolean cicloTerminado(double tempC) {
        return tempC < UMBRAL_ENFRIADO_C;
    }

    public static int trasCiclo(int usados, int max) {
        return normalizarCiclos(usados + 1, max);
    }

    public static int reparar(int usados, int arcillaUsada, int max) {
        if (arcillaUsada <= 0) return normalizarCiclos(usados, max);
        return normalizarCiclos(usados - arcillaUsada * REPARACION_POR_ARCILLA, max);
    }
}
