package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.ErosionFlow;

/**
 * H3-F15 «Metal líquido finito en pepitas»: unidades únicas de masa.
 *
 * <p>Por dentro todo el metal se cuenta en un entero de pepitas; el jugador
 * sigue viendo mB equivalentes (1 pepita = 16 mB). 1 lingote = 9 pepitas,
 * 1 bloque = 81 pepitas = 1,296 mB, crisol = 162 pepitas = 2,592 mB.</p>
 *
 * <p>La conversión desde datos antiguos en mB trunca hacia abajo a pepita
 * entera (nunca crea metal de la nada) y deja constancia en el log cuando
 * había fracción perdida.</p>
 */
public final class MetalPepitas {
    private MetalPepitas() {}

    public static final int PEPITAS_LINGOTE = 9;
    public static final int PEPITAS_BLOQUE = 81;
    public static final int PEPITAS_CANAL = 81;
    public static final int PEPITAS_CUCHARON = 81;
    public static final int PEPITAS_BESSEMER = 81;
    public static final int PEPITAS_CRISOL = 162;
    public static final int PEPITAS_MOLDE_LINGOTE = 9;
    public static final int PEPITAS_MOLDE_BLOQUE = 81;
    /** Capas de voxels del bloque (una por lingote) y ancho de cada capa. */
    public static final int CAPAS_VOXEL = 9;
    public static final int ANCHO_VOXEL = 3;

    public static final double MB_POR_PEPITA = 16.0;
    public static final double MB_LINGOTE = PEPITAS_LINGOTE * MB_POR_PEPITA;   // 144
    public static final double MB_BLOQUE = PEPITAS_BLOQUE * MB_POR_PEPITA;     // 1,296
    public static final double MB_CRISOL = PEPITAS_CRISOL * MB_POR_PEPITA;     // 2,592

    /** mB a pepitas (redondeo al entero más cercano). */
    public static int redondearPepitas(double mb) {
        if (!Double.isFinite(mb) || mb <= 0) return 0;
        return (int) Math.round(mb / MB_POR_PEPITA);
    }

    /**
     * Convierte una cantidad antigua en mB a pepitas enteras truncando hacia
     * abajo (igual que {@link #mbFloorAPepitas(double)}): nunca crea metal de
     * la nada. Si no era múltiplo exacto de 16 mB registra el truncamiento en
     * el log (contexto indica el contenedor/partida migrada).
     */
    public static int pepitasDesdeMb(double mb, String contexto) {
        if (!Double.isFinite(mb) || mb <= 0) return 0;
        int pepitas = mbFloorAPepitas(mb);
        double equivalente = pepitas * MB_POR_PEPITA;
        if (Math.abs(equivalente - mb) > 1e-6) {
            try {
                ErosionFlow.LOGGER.warn(
                        "ErosionFlow migración a pepitas [{}]: {} mB no es múltiplo de 16; "
                                + "truncado a {} pepitas ({} mB, se descartan {} mB).",
                        contexto == null ? "metal" : contexto, mb, pepitas, equivalente,
                        mb - equivalente);
            } catch (RuntimeException | LinkageError sinLog) {
                // pruebas aisladas sin logger inicializado
            }
        }
        return pepitas;
    }

    /** Conversión de entrada de fluido nueva: nunca acepta más de lo ofrecido. */
    public static int mbFloorAPepitas(double mb) {
        if (!Double.isFinite(mb) || mb <= 0) return 0;
        return (int) Math.floor(mb / MB_POR_PEPITA + 1e-9);
    }

    /** mB equivalentes mostrables al jugador para un entero de pepitas. */
    public static double mb(int pepitas) {
        return Math.max(0, pepitas) * MB_POR_PEPITA;
    }

    public static int pepitasBloque() { return PEPITAS_BLOQUE; }
    public static int pepitasLingote() { return PEPITAS_LINGOTE; }

    /** Descomposición exacta de una cuenta de pepitas en bloque/lingotes/pepitas. */
    public record Desglose(int bloques, int lingotes, int pepitas) {
        public int totalPepitas() {
            return bloques * PEPITAS_BLOQUE + lingotes * PEPITAS_LINGOTE + pepitas;
        }
    }

    public static Desglose desglose(int pepitas) {
        int p = Math.max(0, pepitas);
        int bloques = p / PEPITAS_BLOQUE;
        int resto = p % PEPITAS_BLOQUE;
        int lingotes = resto / PEPITAS_LINGOTE;
        int sueltas = resto % PEPITAS_LINGOTE;
        return new Desglose(bloques, lingotes, sueltas);
    }

    /** Forma sólida que produce una celda al solidificar (adenda H3-F15). */
    public enum FormaSolida {
        NADA, SALPICADURA, PLANCHA, BLOQUE
    }

    public static FormaSolida formaAlSolidificar(int pepitas) {
        if (pepitas <= 0) return FormaSolida.NADA;
        if (pepitas >= PEPITAS_BLOQUE) return FormaSolida.BLOQUE;
        if (pepitas >= PEPITAS_LINGOTE) return FormaSolida.PLANCHA;
        return FormaSolida.SALPICADURA;
    }

    /** Altura visual/física del bloque parcial: pepitas / 81 del bloque. */
    public static float alturaParcial(int pepitas) {
        return Math.max(0, Math.min(PEPITAS_BLOQUE, pepitas)) / (float) PEPITAS_BLOQUE;
    }

    /** ¿La cantidad cabe en una celda activa (0..81)? */
    public static boolean cantidadValida(int pepitas) {
        return pepitas >= 0 && pepitas <= PEPITAS_BLOQUE;
    }

    /**
     * Nivel legado (LiquidBlock.LEVEL 0..15) a pepitas. Nivel 0 (fuente)
     * vale 81 pepitas; los niveles de flujo 1..15 conservan la equivalencia
     * de H3-F13 (1..8 pepitas).
     */
    public static int pepitasDesdeNivelLegado(int nivel) {
        if (nivel <= 0) return PEPITAS_BLOQUE;
        return Math.max(1, Math.min(8, PepitasFlujo.pepitasParaNivel(nivel)));
    }

    /**
     * Nivel legado que representa mejor una cuenta de pepitas (para mantener
     * el blockstate compatible con mundos guardados). 81 o >8 usan 0 (fuente);
     * 1..8 usan 8 + (8 - pepitas) = 16 - pepitas.
     */
    public static int nivelLegado(int pepitas) {
        if (pepitas <= 0 || pepitas > 8) return 0;
        return 16 - pepitas;
    }

    /**
     * Orden de llenado de los 9 voxels de una capa 3×3: primero 4 en zigzag
     * compacto (como el render de referencia) y luego el resto.
     */
    private static final int[][] ORDEN_CAPA = {
            {0, 0}, {1, 0}, {1, 1}, {2, 1}, {0, 1}, {2, 0}, {0, 2}, {1, 2}, {2, 2}
    };

    /**
     * Posición del voxel {@code indice} (0..80) dentro del bloque 3×3×9:
     * devuelve {x, y, z} con x,z en 0..2 e y en 0..8 (0 = capa inferior).
     */
    public static int[] posicionVoxel(int indice) {
        int i = Math.max(0, Math.min(PEPITAS_BLOQUE - 1, indice));
        int capa = i / 9;
        int dentro = i % 9;
        int[] xz = ORDEN_CAPA[dentro];
        return new int[]{xz[0], capa, xz[1]};
    }

    /** Cuenta de voxels en la capa superior parcial (0..8). */
    public static int pepitasCapaSuperior(int pepitas) {
        return Math.max(0, pepitas) % 9;
    }
}
