package com.angel.erosionflow.lith;

/**
 * Compuerta pura del gating de litificación por chunk.
 *
 * <p>Extrae la decisión {@code tickCount % interval} de {@link LithificationTicker}
 * para hacerla verificable sin servidor ni config cargada.</p>
 */
public final class TickGate {
    /** Debe coincidir con el default de {@code erosionflow.lithificationTickInterval}. */
    public static final int DEFAULT_INTERVAL = 20;
    /** Espacio de muestreo: 256 celdas por chunk repartidas dx/dz en 16x16. */
    public static final int SAMPLE_SPACE = 256;

    private TickGate() {}

    /**
     * Normaliza el intervalo de config: valores no positivos (config ausente o
     * corrupta) colapsan al default.
     */
    public static int normalizeInterval(int rawInterval) {
        return rawInterval <= 0 ? DEFAULT_INTERVAL : rawInterval;
    }

    /** {@code true} cuando este tick debe procesar el chunk. */
    public static boolean shouldTick(int tickCount, int interval) {
        return tickCount % normalizeInterval(interval) == 0;
    }

    /**
     * Desfase determinista por chunk para repartir el trabajo entre ticks.
     * Puro en enteros (sin dependencias Minecraft) para seguir testeable.
     *
     * @return valor en {@code [0, intervalo normalizado)}
     */
    public static int staggerOffset(int chunkX, int chunkZ, int interval) {
        return Math.floorMod(31 * chunkX + chunkZ, normalizeInterval(interval));
    }

    /**
     * {@code true} cuando este tick debe procesar el chunk indicado.
     * Equivale a {@link #shouldTick} desplazado por {@link #staggerOffset},
     * así no todos los chunks litifican el mismo tick.
     */
    public static boolean shouldTickForChunk(int tickCount, int chunkX, int chunkZ, int interval) {
        int normalized = normalizeInterval(interval);
        return Math.floorMod(tickCount + staggerOffset(chunkX, chunkZ, normalized), normalized) == 0;
    }

    /**
     * Índices de muestreo deterministas para un chunk y tick: el desplazamiento
     * {@code base + i*53} (53 coprimo con 256) reparte las columnas sin repetir
     * celda dentro del mismo tick, y cada tick/chunk cambia el tendido.
     *
     * <p>Mismo cálculo que usaba {@link LithificationTicker}, extraído aquí para
     * verificarlo pura en enteros (sin dependencias Minecraft). Los pesos
     * (tick*31, x*17, z) son heredados: cambiarlos re-reparte qué columnas
     * toca cada tick pero no rompe nada guardado.</p>
     *
     * @return fresno {@code samples} índices en {@code [0, SAMPLE_SPACE)}; con
     *         {@code samples <= 0} devuelve un array vacío
     */
    public static int[] sampleIndices(int tickCount, int chunkX, int chunkZ, int samples) {
        int n = Math.max(0, samples);
        int[] out = new int[n];
        int base = Math.floorMod(tickCount * 31 + chunkX * 17 + chunkZ, SAMPLE_SPACE);
        for (int i = 0; i < n; i++) {
            out[i] = Math.floorMod(base + i * 53, SAMPLE_SPACE);
        }
        return out;
    }
}
