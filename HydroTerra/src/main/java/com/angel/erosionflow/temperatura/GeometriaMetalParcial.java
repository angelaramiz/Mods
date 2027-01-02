package com.angel.erosionflow.temperatura;

/**
 * H3-F15..F20 fix v0.2.2: geometría pura y precomputable del metal sólido
 * parcial ({@code MetalParcialBlock}, 1..80 pepitas). Reproduce EXACTAMENTE
 * el mismo apilado de vóxeles 3×3×9 que el líquido ({@link #ocupa} coincide
 * con la máscara de {@code GeometriaMetalFundido}): capas completas 3×3
 * apiladas desde el fondo (un prisma 1×1 con altura capas/9) más los vóxeles
 * sueltos de la capa superior incompleta en el orden zigzag de
 * {@link MetalPepitas#posicionVoxel(int)}. Sin dependencias de Minecraft:
 * se usa para las formas de colisión/selección, para los modelos de bloque
 * y para las capas emisivas de render, de modo que al solidificar no cambia
 * ni la silueta ni la altura.
 */
public final class GeometriaMetalParcial {
    private GeometriaMetalParcial() {}

    public static final int CAPAS = MetalPepitas.CAPAS_VOXEL;        // 9
    public static final int ANCHO = MetalPepitas.ANCHO_VOXEL;        // 3
    public static final int MAX_PEPITAS = MetalPepitas.PEPITAS_BLOQUE - 1; // 80
    /** 1 prisma base + hasta 8 vóxeles sueltos en la capa superior. */
    public static final int MAX_CAJAS = 1 + 8;
    /** Floats por caja: x0,y0,z0,x1,y1,z1 en fracción de bloque (0..1). */
    public static final int FLOATS_POR_CAJA = 6;

    /** Mismo orden de llenado que MetalPepitas.ORDEN_CAPA (x, z). */
    private static final int[] ORDEN_X = {0, 1, 1, 2, 0, 2, 0, 1, 2};
    private static final int[] ORDEN_Z = {0, 0, 1, 1, 1, 0, 2, 2, 2};

    public static int normalizar(int pepitas) {
        return Math.max(0, Math.min(MAX_PEPITAS, pepitas));
    }

    /** Capas 3×3 completas apiladas desde el fondo (0..8). */
    public static int capasLlenas(int pepitas) {
        return normalizar(pepitas) / (ANCHO * ANCHO);
    }

    /** Vóxeles sueltos de la capa superior incompleta (0..8). */
    public static int restoSuperior(int pepitas) {
        return normalizar(pepitas) % (ANCHO * ANCHO);
    }

    public static int voxelX(int dentroCapa) {
        return ORDEN_X[Math.max(0, Math.min(8, dentroCapa))];
    }

    public static int voxelZ(int dentroCapa) {
        return ORDEN_Z[Math.max(0, Math.min(8, dentroCapa))];
    }

    /** ¿El vóxel (x, capa, z) está ocupado por el sólido de {@code pepitas}? */
    public static boolean ocupa(int pepitas, int capa, int x, int z) {
        if (capa < 0 || capa >= CAPAS || x < 0 || x >= ANCHO || z < 0 || z >= ANCHO) return false;
        int n = normalizar(pepitas);
        int llenas = capasLlenas(n);
        if (capa < llenas) return true;
        if (capa != llenas) return false;
        int resto = restoSuperior(n);
        for (int d = 0; d < resto; d++) {
            if (voxelX(d) == x && voxelZ(d) == z) return true;
        }
        return false;
    }

    /** Altura máxima en fracción de bloque (idéntica a la del líquido). */
    public static float alturaMaxima(int pepitas) {
        int n = normalizar(pepitas);
        if (n <= 0) return 0.0f;
        int llenas = capasLlenas(n);
        int resto = restoSuperior(n);
        return (llenas + (resto > 0 ? 1 : 0)) / (float) CAPAS;
    }

    /**
     * Escribe las cajas del sólido parcial en {@code out} (longitud mínima
     * {@link #MAX_CAJAS}×{@link #FLOATS_POR_CAJA}) y devuelve cuántas cajas
     * escribió. La primera caja (si hay capas completas) es el prisma base
     * 1×1 lleno; después una caja por vóxel de la capa superior incompleta.
     */
    public static int cajas(int pepitas, float[] out) {
        if (out == null || out.length < MAX_CAJAS * FLOATS_POR_CAJA) {
            throw new IllegalArgumentException("buffer de cajas demasiado pequeño");
        }
        int n = normalizar(pepitas);
        if (n <= 0) return 0;
        int llenas = capasLlenas(n);
        int resto = restoSuperior(n);
        int k = 0;
        if (llenas > 0) {
            float alto = llenas / (float) CAPAS;
            out[0] = 0f; out[1] = 0f; out[2] = 0f;
            out[3] = 1f; out[4] = alto; out[5] = 1f;
            k = 1;
        }
        float y0 = llenas / (float) CAPAS;
        float y1 = (llenas + 1) / (float) CAPAS;
        float ancho = 1.0f / ANCHO;
        for (int d = 0; d < resto; d++) {
            int vx = voxelX(d);
            int vz = voxelZ(d);
            int o = k * FLOATS_POR_CAJA;
            out[o] = vx * ancho;
            out[o + 1] = y0;
            out[o + 2] = vz * ancho;
            out[o + 3] = (vx + 1) * ancho;
            out[o + 4] = y1;
            out[o + 5] = (vz + 1) * ancho;
            k++;
        }
        return k;
    }
}
