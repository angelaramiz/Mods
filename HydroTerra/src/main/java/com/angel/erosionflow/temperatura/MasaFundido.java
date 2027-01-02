package com.angel.erosionflow.temperatura;

/**
 * H3-F13 adenda H3-F15 (fix ronda 1): contabilidad pura de masa del metal
 * fundido provisional. Un bloque fuente vale exactamente 81 pepitas (1,296 mB,
 * 16 mB/pepita). Cada celda de flujo que Forge coloca cuesta pepitas a la(s)
 * fuente(s) conectada(s); al retirarse o solidificar devuelve exactamente esas
 * pepitas. La fuente que solidifica con 81 pepitas pendientes da un bloque
 * sólido; con 1–80 da esas pepitas sueltas y nunca un bloque completo.
 */
public final class MasaFundido {
    private MasaFundido() {}

    /** Un bloque de metal = 81 pepitas = 1,296 mB. */
    public static final int PEPITAS_POR_BLOQUE = 81;
    /** Equivalencia en mB de una pepita. */
    public static final double MB_POR_PEPITA = 16.0;

    /** Coste en pepitas de una celda de flujo según su nivel legado de bloque. */
    public static int costeFlujo(int nivelBloque) {
        return PepitasFlujo.pepitasParaNivel(nivelBloque);
    }

    /** ¿Las fuentes conectadas tienen masa suficiente para pagar el coste? */
    public static boolean puedeCobrar(int[] restantesFuentes, int coste) {
        if (coste <= 0) return true;
        long total = 0L;
        if (restantesFuentes != null) {
            for (int r : restantesFuentes) total += Math.max(0, r);
        }
        return total >= coste;
    }

    /**
     * Cobra {@code coste} pepitas repartiendo entre las fuentes conectadas
     * (en orden) y devuelve un array NUEVO con las pepitas restantes; devuelve
     * {@code null} sin tocar nada si entre todas no alcanza.
     */
    public static int[] cobrar(int[] restantesFuentes, int coste) {
        if (!puedeCobrar(restantesFuentes, coste)) return null;
        if (restantesFuentes == null || restantesFuentes.length == 0) {
            return new int[0];
        }
        int[] out = restantesFuentes.clone();
        int falta = Math.max(0, coste);
        for (int i = 0; i < out.length && falta > 0; i++) {
            int disponible = Math.max(0, out[i]);
            int toma = Math.min(disponible, falta);
            out[i] -= toma;
            falta -= toma;
        }
        return out;
    }

    /** Pepitas que entrega una fuente al solidificar: 0 si toca bloque de 81. */
    public static int pepitasFuenteAlSolidificar(int pepitasRestantes) {
        if (pepitasRestantes >= PEPITAS_POR_BLOQUE) return 0;
        return Math.max(0, pepitasRestantes);
    }

    /** Pepitas que aporta el bloque sólido de la fuente (81 si quedó completa, si no 0). */
    public static int pepitasBloqueSolido(int pepitasRestantes) {
        return pepitasRestantes >= PEPITAS_POR_BLOQUE ? PEPITAS_POR_BLOQUE : 0;
    }

    /** Masa total recuperada: fuente + flujos + pepitas ya soltadas/recogidas. */
    public static long masaTotalPepitas(int restantesFuente, int[] flujosAsignados, int[] pepitasYaSoltadas) {
        long total = Math.max(0, restantesFuente);
        if (flujosAsignados != null) {
            for (int f : flujosAsignados) total += Math.max(0, f);
        }
        if (pepitasYaSoltadas != null) {
            for (int p : pepitasYaSoltadas) total += Math.max(0, p);
        }
        return total;
    }
}
