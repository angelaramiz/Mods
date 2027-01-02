package com.angel.erosionflow.temperatura;

/**
 * H3-F13 (adenda H3-F15): una celda de flujo no-fuente de metal fundido que
 * solidifica no se pierde; suelta pepitas equivalentes a su nivel de llenado
 * (1–8 pepitas). El nivel de llenado es la cantidad de fluido de Forge
 * ({@code getAmount()}: 1–8); el {@code LiquidBlock.LEVEL} legado de
 * Minecraft es inverso (0 fuente, 1 casi lleno … 7 casi vacío, 8–15 cayendo),
 * así que se convierte antes de contar. La fuente (nivel 0) sigue dando el
 * bloque sólido completo. Cada pepita vale 16 mB (1/81 de bloque), igual que
 * la unidad de metal de H3-F15.
 */
public final class PepitasFlujo {
    private PepitasFlujo() {}

    /** Máximo de pepitas que puede soltar una sola celda de flujo (1–8). */
    public static final int MAX_PEPITAS_POR_CELDA = 8;
    /** Equivalencia de masa de una pepita: 16 mB (81 pepitas = 1,296 mB). */
    public static final double MB_POR_PEPITA = 16.0;

    /**
     * Nivel de llenado (1–8) a partir del {@code LiquidBlock.LEVEL} legado.
     * Nivel 0 es fuente (devuelve 0: no suelta pepitas, solidifica como bloque).
     * Normal 1..7 → 7..1 (8 − level); cayendo 8..15 → 8..1 (16 − level).
     */
    public static int nivelLlenado(int nivelBloque) {
        if (nivelBloque <= 0) return 0;
        if (nivelBloque <= 7) return 8 - nivelBloque;
        if (nivelBloque <= 15) return 16 - nivelBloque;
        return 1;
    }

    /**
     * Pepitas que suelta una celda de flujo según su nivel de llenado (1–8):
     * una celda casi llena (level legado 1, llenado 7) suelta 7 pepitas y una
     * casi vacía (level legado 7, llenado 1) suelta 1; una cayendo llena
     * (level 8) suelta 8. La fuente (level 0) devuelve 0.
     */
    public static int pepitasParaNivel(int nivelBloque) {
        return nivelLlenado(nivelBloque);
    }

    /** Masa en mB de una cantidad de pepitas (16 mB por pepita). */
    public static double masaMb(int pepitas) {
        return Math.max(0, pepitas) * MB_POR_PEPITA;
    }
}
