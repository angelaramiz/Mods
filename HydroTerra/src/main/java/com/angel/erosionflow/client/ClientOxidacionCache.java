package com.angel.erosionflow.client;

import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * H3-F20: copia cliente de la oxidación de bloques cercanos para el render
 * de la costra y tooltips. Solo contiene bloques con oxidación &gt; 0.
 */
public final class ClientOxidacionCache {

    private static final Map<Long, Double> OXIDACION = new HashMap<>();

    private ClientOxidacionCache() {}

    public static double oxidacion(BlockPos pos) {
        if (pos == null) return 0.0;
        Double v = OXIDACION.get(pos.asLong());
        return v == null ? 0.0 : v;
    }

    public static void set(BlockPos pos, double pct) {
        if (pos == null) return;
        if (pct <= 0.0) OXIDACION.remove(pos.asLong());
        else OXIDACION.put(pos.asLong(), Math.min(100.0, pct));
    }

    /** Sustituye la instantánea completa recibida del servidor. */
    public static void reemplazar(Map<Long, Double> nuevas) {
        OXIDACION.clear();
        if (nuevas == null) return;
        for (Map.Entry<Long, Double> e : nuevas.entrySet()) {
            double v = e.getValue() == null ? 0.0 : e.getValue();
            if (v > 0.0) OXIDACION.put(e.getKey(), Math.min(100.0, v));
        }
    }

    public static void clear() {
        OXIDACION.clear();
    }

    public static int tamano() {
        return OXIDACION.size();
    }

    public static Map<Long, Double> entradas() {
        return OXIDACION;
    }

    public static void quitarChunk(int chunkX, int chunkZ) {
        if (OXIDACION.isEmpty()) return;
        Iterator<Long> it = OXIDACION.keySet().iterator();
        while (it.hasNext()) {
            BlockPos p = BlockPos.of(it.next());
            if ((p.getX() >> 4) == chunkX && (p.getZ() >> 4) == chunkZ) it.remove();
        }
    }
}
